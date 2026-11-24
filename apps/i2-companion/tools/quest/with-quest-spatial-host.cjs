const fs = require('node:fs');
const path = require('node:path');
const { withAppBuildGradle, withFinalizedMod } = require('expo/config-plugins');

const SPATIAL_HOST_PANEL_ID_ITEM = '<item name="spatial_host_panel" type="id" />';
const META_SPATIAL_SDK_DEP = 'implementation("com.meta.spatial:meta-spatial-sdk-vr:0.15.0")';

const SPATIAL_HOST_BLOCK = `        spatialhost {
            initWith debug
            applicationIdSuffix ".spatial"
            resValue "string", "app_name", "i²"
            buildConfigField "boolean", "IS_SPATIAL_HOST", "true"
            signingConfig signingConfigs.debug
            matchingFallbacks = ['debug', 'release']
        }`;

const SYNC_SPATIAL_HOST_TASK = `
android.sourceSets.spatialhost.jniLibs.srcDirs += ["$buildDir/generated/spatialJniLibs/spatialhost"]
tasks.register('syncSpatialHostAssets') {
    def panelBundle = file("$projectRoot/../i2-ide-prototype/dist-spatial-panel")
    def spatialJniOut = file("$buildDir/generated/spatialJniLibs/spatialhost")
    doLast {
        if (!new File(panelBundle, 'index.html').isFile()) {
            throw new GradleException('Build the spatial panel bundle before assembling spatialhost.')
        }
        delete(file("$projectDir/src/spatialhost/assets/spatial-panel"))
        copy {
            from(panelBundle)
            into(file("$projectDir/src/spatialhost/assets/spatial-panel"))
        }
        copy {
            from(zipTree(configurations.spatialSdkAar.singleFile)) {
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
    if (task.name == 'preSpatialhostBuild' || task.name == 'mergeSpatialhostAssets' || task.name == 'mergeSpatialhostJniLibFolders') {
        task.dependsOn(tasks.named('syncSpatialHostAssets'))
    }
}
`.trimStart();

function stripSpatialHostBlock(contents) {
  return contents.replace(/\n[ \t]*spatialhost \{[^}]*\}/g, '');
}

function insertAfterDebugBuildType(contents, block) {
  const buildTypes = contents.search(/buildTypes\s*\{/);
  if (buildTypes < 0) return contents;
  const debugKey = contents.indexOf('debug {', buildTypes);
  if (debugKey < 0) return contents;
  const open = contents.indexOf('{', debugKey);
  if (open < 0) return contents;
  let depth = 0;
  for (let index = open; index < contents.length; index += 1) {
    if (contents[index] === '{') depth += 1;
    else if (contents[index] === '}') {
      depth -= 1;
      if (depth === 0) {
        return `${contents.slice(0, index + 1)}\n${block}${contents.slice(index + 1)}`;
      }
    }
  }
  return contents;
}

function patchGradle(contents) {
  let updated = stripSpatialHostBlock(contents);
  updated = updated.replace(
    /\nandroid\.sourceSets\.spatialhost\.jniLibs\.srcDirs \+= \["\$buildDir\/generated\/spatialJniLibs\/homeproof"\][\s\S]*?tasks\.matching \{ it\.name == 'mergeSpatialhostAssets' \}\.configureEach \{\s*dependsOn\(tasks\.named\('i2SpatialPanelAssets'\)\)\s*\}\s*/g,
    '\n',
  );
  updated = insertAfterDebugBuildType(updated, SPATIAL_HOST_BLOCK);

  if (!updated.includes('IS_SPATIAL_HOST", "false"')) {
    if (updated.includes('buildConfigField "boolean", "IS_HOME_PROOF", "false"')) {
      updated = updated.replace(
        'buildConfigField "boolean", "IS_HOME_PROOF", "false"',
        'buildConfigField "boolean", "IS_HOME_PROOF", "false"\n        buildConfigField "boolean", "IS_SPATIAL_HOST", "false"',
      );
    } else {
      updated = updated.replace(
        /buildConfigField\s+"String",\s+"REACT_NATIVE_RELEASE_LEVEL"[^\r\n]*/,
        (match) => `${match}\n        buildConfigField "boolean", "IS_SPATIAL_HOST", "false"`,
      );
    }
  }

  if (!updated.includes('spatialSdkAar')) {
    updated = updated.replace(
      /dependencies\s*\{/,
      `configurations {\n    spatialSdkAar\n}\n\ndependencies {\n    spatialSdkAar("com.meta.spatial:meta-spatial-sdk:0.15.0@aar")\n    ${META_SPATIAL_SDK_DEP}\n`,
    );
  } else if (!updated.includes(META_SPATIAL_SDK_DEP)) {
    updated = updated.replace(/dependencies\s*\{/, `dependencies {\n    ${META_SPATIAL_SDK_DEP}\n`);
  }

  if (!updated.includes('spatialhostImplementation("androidx.webkit:webkit:1.14.0")')) {
    updated = updated.replace(
      /dependencies\s*\{/,
      'dependencies {\n    spatialhostImplementation("androidx.webkit:webkit:1.14.0")\n',
    );
  }

  if (!updated.includes('libthird-party_zlib_1_3_1_z.so')) {
    updated = updated.replace(
      /useLegacyPackaging\s+enableLegacyPackaging\.toBoolean\(\)/,
      `useLegacyPackaging enableLegacyPackaging.toBoolean()
            pickFirsts += [
                '**/libopenxr_loader.so',
                '**/libthird-party_zlib_1_3_1_z.so',
                '**/libc++_shared.so'
            ]`,
    );
  }

  updated = updated.replace(
    /\nandroid\.sourceSets\.spatialhost\.jniLibs\.srcDirs \+= \["\$buildDir\/generated\/spatialJniLibs\/spatialhost"\][\s\S]*?tasks\.configureEach \{ task ->\s*if \(task\.name == 'preSpatialhostBuild' \|\| task\.name == 'mergeSpatialhostAssets' \|\| task\.name == 'mergeSpatialhostJniLibFolders'\) \{\s*task\.dependsOn\(tasks\.named\('syncSpatialHostAssets'\)\)\s*\}\s*\}\s*/g,
    '\n',
  );
  if (!updated.includes("tasks.register('syncSpatialHostAssets')")) {
    updated = `${updated.trimEnd()}\n\n${SYNC_SPATIAL_HOST_TASK}\n`;
  }
  return updated;
}

function patchMainApplicationSource(source) {
  const lineEnding = source.includes('\r\n') ? '\r\n' : '\n';
  let normalized = source.replace(/\r\n/g, '\n');
  normalized = normalized.replace(
    'if (BuildConfig.IS_HOME_PROOF) {',
    'if (BuildConfig.IS_HOME_PROOF || BuildConfig.IS_SPATIAL_HOST) {',
  );
  normalized = normalized.replace(
    'if (!BuildConfig.IS_HOME_PROOF) {',
    'if (!BuildConfig.IS_HOME_PROOF && !BuildConfig.IS_SPATIAL_HOST) {',
  );
  if (!normalized.includes('BuildConfig.IS_SPATIAL_HOST')) {
    normalized = normalized.replace(
      '  override fun onCreate() {\n    super.onCreate()',
      [
        '  override fun onCreate() {',
        '    super.onCreate()',
        '    if (BuildConfig.IS_SPATIAL_HOST) {',
        '      return',
        '    }',
      ].join('\n'),
    );
    normalized = normalized.replace(
      '  override fun onConfigurationChanged(newConfig: Configuration) {\n    super.onConfigurationChanged(newConfig)\n    ApplicationLifecycleDispatcher.onConfigurationChanged(this, newConfig)\n  }',
      [
        '  override fun onConfigurationChanged(newConfig: Configuration) {',
        '    super.onConfigurationChanged(newConfig)',
        '    if (!BuildConfig.IS_SPATIAL_HOST) {',
        '      ApplicationLifecycleDispatcher.onConfigurationChanged(this, newConfig)',
        '    }',
        '  }',
      ].join('\n'),
    );
  }
  return lineEnding === '\r\n' ? normalized.replace(/\n/g, '\r\n') : normalized;
}

function ensureSpatialHostIdsXml(idsXmlPath) {
  fs.mkdirSync(path.dirname(idsXmlPath), { recursive: true });
  if (!fs.existsSync(idsXmlPath)) {
    fs.writeFileSync(
      idsXmlPath,
      `<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    ${SPATIAL_HOST_PANEL_ID_ITEM}\n</resources>\n`,
      'utf8',
    );
    return;
  }
  const current = fs.readFileSync(idsXmlPath, 'utf8');
  if (!current.includes('name="spatial_host_panel"')) {
    fs.writeFileSync(
      idsXmlPath,
      current.replace(/<\/resources>/, `    ${SPATIAL_HOST_PANEL_ID_ITEM}\n</resources>`),
      'utf8',
    );
  }
}

function installFiles(projectRoot, androidRoot, packageName) {
  const source = path.join(projectRoot, 'tools/quest/spatialhost');
  const target = path.join(androidRoot, 'app/src/spatialhost');
  const packagePath = packageName.split('.');
  const activity = path.join(target, 'java', ...packagePath, 'SpatialHostActivity.kt');
  fs.mkdirSync(path.dirname(activity), { recursive: true });
  const kotlin = fs.readFileSync(path.join(source, 'SpatialHostActivity.kt'), 'utf8');
  fs.writeFileSync(activity, kotlin.replace(/^package .+$/m, `package ${packageName}`));
  fs.copyFileSync(path.join(source, 'AndroidManifest.xml'), path.join(target, 'AndroidManifest.xml'));
  ensureSpatialHostIdsXml(path.join(androidRoot, 'app/src/main/res/values/ids.xml'));
  const mainApplicationPath = path.join(androidRoot, 'app/src/main/java', ...packagePath, 'MainApplication.kt');
  if (fs.existsSync(mainApplicationPath)) {
    const currentSource = fs.readFileSync(mainApplicationPath, 'utf8');
    const patchedSource = patchMainApplicationSource(currentSource);
    if (patchedSource !== currentSource) fs.writeFileSync(mainApplicationPath, patchedSource, 'utf8');
  }
}

function withQuestSpatialHost(config) {
  const withGradle = withAppBuildGradle(config, (mod) => {
    mod.modResults.contents = patchGradle(mod.modResults.contents);
    return mod;
  });
  return withFinalizedMod(withGradle, [
    'android',
    async (mod) => {
      installFiles(
        mod.modRequest.projectRoot,
        mod.modRequest.platformProjectRoot,
        mod.android?.package || 'com.mrdj.i2companion',
      );
      return mod;
    },
  ]);
}

withQuestSpatialHost.patchGradle = patchGradle;
withQuestSpatialHost.patchMainApplicationSource = patchMainApplicationSource;
withQuestSpatialHost.installFiles = installFiles;
module.exports = withQuestSpatialHost;
