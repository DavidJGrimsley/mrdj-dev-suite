const fs = require('node:fs');
const path = require('node:path');
const { withAppBuildGradle, withFinalizedMod } = require('expo/config-plugins');

const META_SPATIAL_SDK_DEP = 'implementation("com.meta.spatial:meta-spatial-sdk-vr:0.15.0")';
const HOME_PROOF_PANEL_ID_ITEM = '<item name="home_proof_webview_panel" type="id" />';

const SYNC_HOME_PROOF_ASSETS_TASK = `
android.sourceSets.homeproof.assets.srcDirs += ["$buildDir/generated/homeProofAssets/homeproof"]
tasks.register('syncHomeProofAssets') {
    def infieDir = file("$projectRoot/assets/infie")
    def fontsDir = file("$projectRoot/assets/fonts")
    def proofDir = file("$projectRoot/tools/quest/homeproof")
    def homeProofAssetsOut = file("$buildDir/generated/homeProofAssets/homeproof")
    def legacyMainAssets = file("$projectDir/src/main/assets")
    def legacyHomeProofAssets = file("$projectDir/src/homeproof/assets/homeproof")
    def spatialAarFiles = configurations.spatialSdkAar
    def spatialJniOut = file("$buildDir/generated/spatialJniLibs/homeproof")
    inputs.dir(infieDir).optional()
    inputs.dir(fontsDir).optional()
    inputs.dir(proofDir).optional()
    inputs.files(spatialAarFiles)
    outputs.dir(homeProofAssetsOut)
    outputs.dir(spatialJniOut)
    doLast {
        delete(new File(legacyMainAssets, "homeproof"))
        delete(new File(legacyMainAssets, "infie"))
        delete(new File(legacyMainAssets, "fonts"))
        delete(legacyHomeProofAssets)
        delete(homeProofAssetsOut)
        copy {
            from(infieDir)
            into(new File(homeProofAssetsOut, "infie"))
            include("infie-mist.glb")
        }
        copy {
            from(fontsDir)
            into(new File(homeProofAssetsOut, "fonts"))
            include("*.ttf")
        }
        copy {
            from(proofDir)
            into(new File(homeProofAssetsOut, "homeproof"))
            include("index.html")
        }
        copy {
            from(zipTree(spatialAarFiles.singleFile)) {
                include("jni/arm64-v8a/libopenxr_loader.so")
                eachFile { fcd ->
                    fcd.relativePath = new org.gradle.api.file.RelativePath(true, "arm64-v8a", "libopenxr_loader.so")
                }
                includeEmptyDirs = false
            }
            into(spatialJniOut)
        }
    }
}
tasks.configureEach { task ->
    if (task.name == 'preHomeproofBuild' || task.name == 'mergeHomeproofAssets' || task.name == 'mergeHomeproofJniLibFolders') {
        task.dependsOn(tasks.named('syncHomeProofAssets'))
    }
}
`.trimStart();

function patchAppBuildGradle(contents) {
  const lineEnding = contents.includes('\r\n') ? '\r\n' : '\n';
  let updated = contents.replace(/\r\n/g, '\n');

  if (!updated.includes('IS_HOME_PROOF')) {
    updated = updated.replace(
      /buildConfigField\s+"String",\s+"REACT_NATIVE_RELEASE_LEVEL"[^\r\n]*/,
      (match) => `${match}\n        buildConfigField "boolean", "IS_HOME_PROOF", "false"`
    );
  }

  if (!updated.includes('applicationIdSuffix ".homeproof"')) {
    updated = updated.replace(
      /buildTypes\s*\{\s*debug\s*\{\s*signingConfig\s+signingConfigs\.debug\s*\}/,
      (match) => `${match}
        homeproof {
            initWith debug
            applicationIdSuffix ".homeproof"
            resValue "string", "app_name", "Archive · i² Home Proof"
            buildConfigField "boolean", "IS_HOME_PROOF", "true"
            signingConfig signingConfigs.debug
            matchingFallbacks = ['debug', 'release']
        }`
    );
  }

  updated = updated.replace(
    /(homeproof\s*\{[^}]*resValue\s+"string",\s*"app_name",\s*)"i² Home Proof"/,
    '$1"Archive · i² Home Proof"'
  );

  if (!updated.includes('libthird-party_zlib_1_3_1_z.so')) {
    updated = updated.replace(
      /useLegacyPackaging\s+enableLegacyPackaging\.toBoolean\(\)/,
      `useLegacyPackaging enableLegacyPackaging.toBoolean()
            pickFirsts += [
                '**/libopenxr_loader.so',
                '**/libthird-party_zlib_1_3_1_z.so',
                '**/libc++_shared.so'
            ]`
    );
  }

  if (!updated.includes('generated/spatialJniLibs/homeproof')) {
    updated = updated.replace(
      /androidResources\s*\{/,
      `sourceSets {
        homeproof {
            jniLibs.srcDirs += ["$buildDir/generated/spatialJniLibs/homeproof"]
        }
    }
    androidResources {`
    );
  }

  if (!updated.includes(META_SPATIAL_SDK_DEP)) {
    updated = updated.replace(
      /dependencies\s*\{/,
      `configurations {
    spatialSdkAar
}

dependencies {
    spatialSdkAar("com.meta.spatial:meta-spatial-sdk:0.15.0@aar")
    // Meta Spatial SDK 0.15.0 (declared first so its OpenXR loader takes precedence in pickFirsts)
    ${META_SPATIAL_SDK_DEP}\n`
    );
  }

  const homeProofBlockRegex =
    /(?:android\.sourceSets\.homeproof\.assets\.srcDirs \+= \["\$buildDir\/generated\/homeProofAssets\/homeproof"\]\n)?tasks\.register\('syncHomeProofAssets'\)[\s\S]*?(?:preBuild\.dependsOn\(tasks\.named\('syncHomeProofAssets'\)\)|tasks\.configureEach \{ task ->\s*if \(task\.name == 'preHomeproofBuild' \|\| task\.name == 'mergeHomeproofAssets' \|\| task\.name == 'mergeHomeproofJniLibFolders'\) \{\s*task\.dependsOn\(tasks\.named\('syncHomeProofAssets'\)\)\s*\}\s*\})/;
  if (homeProofBlockRegex.test(updated)) {
    updated = updated.replace(homeProofBlockRegex, SYNC_HOME_PROOF_ASSETS_TASK.trimEnd());
  } else if (!updated.includes("tasks.register('syncHomeProofAssets')")) {
    updated = `${updated.trimEnd()}\n\n${SYNC_HOME_PROOF_ASSETS_TASK}`;
  }

  return lineEnding === '\r\n' ? updated.replace(/\n/g, '\r\n') : updated;
}

function patchMainApplicationSource(source) {
  const lineEnding = source.includes('\r\n') ? '\r\n' : '\n';
  let normalized = source.replace(/\r\n/g, '\n');

  // Expo invokes the last registered mod action first. Fold a spatial-host
  // guard that already ran into the same React Native skip.
  normalized = normalized.replace(
    'if (BuildConfig.IS_SPATIAL_HOST) {',
    'if (BuildConfig.IS_HOME_PROOF || BuildConfig.IS_SPATIAL_HOST) {'
  );
  normalized = normalized.replace(
    'if (!BuildConfig.IS_SPATIAL_HOST) {',
    'if (!BuildConfig.IS_HOME_PROOF && !BuildConfig.IS_SPATIAL_HOST) {'
  );

  if (!normalized.includes('if (BuildConfig.IS_HOME_PROOF')) {
    normalized = normalized.replace(
      '  override fun onCreate() {\n    super.onCreate()',
      [
        '  override fun onCreate() {',
        '    super.onCreate()',
        '    if (BuildConfig.IS_HOME_PROOF) {',
        '      // Home Proof runs an exclusive Meta Spatial SDK 0.15.0 runtime/session without Viro or React Native boot.',
        '      return',
        '    }',
      ].join('\n')
    );
  }

  if (!normalized.includes('if (!BuildConfig.IS_HOME_PROOF')) {
    normalized = normalized.replace(
      '  override fun onConfigurationChanged(newConfig: Configuration) {\n    super.onConfigurationChanged(newConfig)\n    ApplicationLifecycleDispatcher.onConfigurationChanged(this, newConfig)\n  }',
      [
        '  override fun onConfigurationChanged(newConfig: Configuration) {',
        '    super.onConfigurationChanged(newConfig)',
        '    if (!BuildConfig.IS_HOME_PROOF) {',
        '      ApplicationLifecycleDispatcher.onConfigurationChanged(this, newConfig)',
        '    }',
        '  }',
      ].join('\n')
    );
  }

  return lineEnding === '\r\n' ? normalized.replace(/\n/g, '\r\n') : normalized;
}

function ensureHomeProofIdsXml(idsXmlPath) {
  fs.mkdirSync(path.dirname(idsXmlPath), { recursive: true });
  if (!fs.existsSync(idsXmlPath)) {
    fs.writeFileSync(
      idsXmlPath,
      `<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    ${HOME_PROOF_PANEL_ID_ITEM}\n</resources>\n`,
      'utf8'
    );
    return;
  }
  const current = fs.readFileSync(idsXmlPath, 'utf8');
  if (!current.includes('name="home_proof_webview_panel"')) {
    const updated = current.replace(
      /<\/resources>/,
      `    ${HOME_PROOF_PANEL_ID_ITEM}\n</resources>`
    );
    fs.writeFileSync(idsXmlPath, updated, 'utf8');
  }
}

function applyQuestHomeProofFiles(
  projectRoot,
  platformProjectRoot,
  packageName = 'com.mrdj.i2companion'
) {
  const templateDir = path.join(projectRoot, 'tools', 'quest', 'homeproof');
  const packagePath = packageName.split('.');

  const activityTemplate = path.join(templateDir, 'HomeProofSpatialActivity.kt');
  const activityDest = path.join(
    platformProjectRoot,
    'app',
    'src',
    'main',
    'java',
    ...packagePath,
    'HomeProofSpatialActivity.kt'
  );
  if (fs.existsSync(activityTemplate)) {
    fs.mkdirSync(path.dirname(activityDest), { recursive: true });
    fs.copyFileSync(activityTemplate, activityDest);
  }

  const manifestTemplate = path.join(templateDir, 'AndroidManifest.xml');
  const manifestDest = path.join(
    platformProjectRoot,
    'app',
    'src',
    'homeproof',
    'AndroidManifest.xml'
  );
  if (fs.existsSync(manifestTemplate)) {
    fs.mkdirSync(path.dirname(manifestDest), { recursive: true });
    fs.copyFileSync(manifestTemplate, manifestDest);
  }

  const legacyMainAssets = path.join(platformProjectRoot, 'app', 'src', 'main', 'assets');
  for (const dir of ['homeproof', 'infie', 'fonts']) {
    fs.rmSync(path.join(legacyMainAssets, dir), { recursive: true, force: true });
  }
  fs.rmSync(
    path.join(platformProjectRoot, 'app', 'src', 'homeproof', 'assets', 'homeproof'),
    { recursive: true, force: true }
  );

  const idsXmlPath = path.join(
    platformProjectRoot,
    'app',
    'src',
    'main',
    'res',
    'values',
    'ids.xml'
  );
  ensureHomeProofIdsXml(idsXmlPath);

  const mainApplicationPath = path.join(
    platformProjectRoot,
    'app',
    'src',
    'main',
    'java',
    ...packagePath,
    'MainApplication.kt'
  );
  if (fs.existsSync(mainApplicationPath)) {
    const currentSource = fs.readFileSync(mainApplicationPath, 'utf8');
    const patchedSource = patchMainApplicationSource(currentSource);
    if (patchedSource !== currentSource) {
      fs.writeFileSync(mainApplicationPath, patchedSource, 'utf8');
    }
  }
}

/**
 * Reconciles Meta Spatial SDK 0.15.0 and the explicit `homeproof` buildType
 * (`com.mrdj.i2companion.homeproof` / `i² Home Proof`) so `expo prebuild`
 * deterministically generates the Spatial SDK dependency, OpenXR loader precedence
 * over `:viro_renderer`, asset sync task, `HomeProofSpatialActivity.kt`,
 * `src/homeproof/AndroidManifest.xml`, `ids.xml`, and `MainApplication.kt` guard
 * alongside existing Viro dev targets.
 */
function withQuestHomeProof(config) {
  const withGradle = withAppBuildGradle(config, (mod) => {
    mod.modResults.contents = patchAppBuildGradle(mod.modResults.contents);
    return mod;
  });

  return withFinalizedMod(withGradle, [
    'android',
    async (modConfig) => {
      applyQuestHomeProofFiles(
        modConfig.modRequest.projectRoot,
        modConfig.modRequest.platformProjectRoot,
        modConfig.android?.package || 'com.mrdj.i2companion'
      );
      return modConfig;
    },
  ]);
}

withQuestHomeProof.patchAppBuildGradle = patchAppBuildGradle;
withQuestHomeProof.patchMainApplicationSource = patchMainApplicationSource;
withQuestHomeProof.ensureHomeProofIdsXml = ensureHomeProofIdsXml;
withQuestHomeProof.applyQuestHomeProofFiles = applyQuestHomeProofFiles;

module.exports = withQuestHomeProof;
