const fs = require('node:fs');
const path = require('node:path');
const { withAppBuildGradle, withFinalizedMod, withProjectBuildGradle } = require('expo/config-plugins');

// Sign-in, floating messages, Home projects, centered control panel, and Project depth landing card.
const SPATIAL_HOST_PANEL_IDS = [
  'spatial_host_panel',
  'spatial_host_messages',
  'spatial_host_projects',
  'spatial_host_controls',
  'spatial_host_project',
];
const idItem = (name) => `<item name="${name}" type="id" />`;
const META_SPATIAL_SDK_DEP = 'implementation("com.meta.spatial:meta-spatial-sdk-vr:0.15.0")';
const SPATIAL_HOST_JUNIT_DEP = 'testSpatialhostImplementation("junit:junit:4.13.2")';
const SPATIAL_HOST_JSON_DEP = 'testSpatialhostImplementation("org.json:json:20180813")';

const SPATIAL_HOST_BLOCK = `        spatialhost {
            initWith debug
            applicationIdSuffix ".spatial"
            resValue "string", "app_name", "i²"
            buildConfigField "boolean", "IS_SPATIAL_HOST", "true"
            signingConfig signingConfigs.debug
            matchingFallbacks = ['debug', 'release']
        }`;

const SYNC_SPATIAL_HOST_TASK = `
android.sourceSets.spatialhost.assets.srcDirs += ["$buildDir/generated/spatialPanelAssets/spatialhost"]
android.sourceSets.spatialhost.jniLibs.srcDirs += ["$buildDir/generated/spatialJniLibs/spatialhost"]
tasks.register('buildSpatialInfie', Exec) {
    def script = file("$projectRoot/tools/quest/build-infie.cjs")
    def model = file("$buildDir/generated/infie/infie-forms.glb")
    inputs.file(script)
    inputs.file(file("$projectRoot/tools/quest/infie-effects.cjs"))
    inputs.dir(file("$projectRoot/assets/infie"))
    outputs.file(model)
    doFirst { model.parentFile.mkdirs() }
    commandLine 'node', script, model
}
tasks.register('syncSpatialHostAssets') {
    def forms = tasks.named('buildSpatialInfie')
    inputs.files(forms)
    def panelBundle = file("$projectRoot/../i2-ide-prototype/dist-spatial-panel")
    def spatialPanelOutRoot = file("$buildDir/generated/spatialPanelAssets/spatialhost")
    def spatialPanelOut = new File(spatialPanelOutRoot, "spatial-panel")
    def legacyPanelOut = file("$projectDir/src/spatialhost/assets/spatial-panel")
    def infieOut = new File(spatialPanelOutRoot, "infie")
    def spatialJniOut = file("$buildDir/generated/spatialJniLibs/spatialhost")
    def spatialAarFiles = configurations.spatialSdkAar
    inputs.dir(panelBundle).optional()
    inputs.files(spatialAarFiles)
    outputs.dir(spatialPanelOutRoot)
    outputs.dir(spatialJniOut)
    doLast {
        if (!new File(panelBundle, 'index.html').isFile()) {
            throw new GradleException('Build the spatial panel bundle before assembling spatialhost.')
        }
        delete(legacyPanelOut)
        delete(spatialPanelOut)
        copy {
            from(panelBundle)
            into(spatialPanelOut)
        }
        // Outside spatial-panel/, so the WebView asset loader never serves the model.
        delete(infieOut)
        copy {
            from(forms)
            into(infieOut)
            include("infie-forms.glb")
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

function patchProjectGradle(contents) {
  const dependency = 'classpath("com.meta.spatial:spatial-gradle-plugin-impl:0.15.0")';
  if (contents.includes(dependency)) return contents;
  const eol = contents.includes('\r\n') ? '\r\n' : '\n';
  return contents.replace(/buildscript\s*\{[\s\S]*?dependencies\s*\{/, (match) => `${match}${eol}    ${dependency}`);
}

function patchGradle(contents) {
  const lineEnding = contents.includes('\r\n') ? '\r\n' : '\n';
  let updated = stripSpatialHostBlock(contents.replace(/\r\n/g, '\n'));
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
  if (!updated.includes(SPATIAL_HOST_JUNIT_DEP)) {
    updated = updated.replace(/dependencies\s*\{/, `dependencies {\n    ${SPATIAL_HOST_JUNIT_DEP}\n`);
  }
  if (!updated.includes(SPATIAL_HOST_JSON_DEP)) {
    updated = updated.replace(/dependencies\s*\{/, `dependencies {\n    ${SPATIAL_HOST_JSON_DEP}\n`);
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

  const spatialHostTaskRegex =
    /(?:android\.sourceSets\.spatialhost\.assets\.srcDirs \+= \["\$buildDir\/generated\/spatialPanelAssets\/spatialhost"\]\n)?android\.sourceSets\.spatialhost\.jniLibs\.srcDirs \+= \["\$buildDir\/generated\/spatialJniLibs\/spatialhost"\][\s\S]*?tasks\.configureEach \{ task ->\s*if \(task\.name == 'preSpatialhostBuild' \|\| task\.name == 'mergeSpatialhostAssets' \|\| task\.name == 'mergeSpatialhostJniLibFolders'\) \{\s*task\.dependsOn\(tasks\.named\('syncSpatialHostAssets'\)\)\s*\}\s*\}/;
  if (spatialHostTaskRegex.test(updated)) {
    updated = updated.replace(spatialHostTaskRegex, SYNC_SPATIAL_HOST_TASK.trimEnd());
  } else if (!updated.includes("tasks.register('syncSpatialHostAssets')")) {
    updated = `${updated.trimEnd()}\n\n${SYNC_SPATIAL_HOST_TASK}\n`;
  }
  if (!updated.includes('apply plugin: "com.meta.spatial.plugin"')) {
    updated = `${updated.trimEnd()}

apply plugin: "com.meta.spatial.plugin"
spatial {
    shaders {
        sources.add(project.layout.projectDirectory.dir("../../tools/quest/spatialhost/shaders"))
    }
}
`;
  }
  return lineEnding === '\r\n' ? updated.replace(/\n/g, '\r\n') : updated;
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
    const items = SPATIAL_HOST_PANEL_IDS.map((name) => `    ${idItem(name)}\n`).join('');
    fs.writeFileSync(
      idsXmlPath,
      `<?xml version="1.0" encoding="utf-8"?>\n<resources>\n${items}</resources>\n`,
      'utf8',
    );
    return;
  }
  let current = fs.readFileSync(idsXmlPath, 'utf8');
  let changed = false;
  for (const name of SPATIAL_HOST_PANEL_IDS) {
    if (!current.includes(`name="${name}"`)) {
      current = current.replace(/<\/resources>/, `    ${idItem(name)}\n</resources>`);
      changed = true;
    }
  }
  if (changed) fs.writeFileSync(idsXmlPath, current, 'utf8');
}

function installFiles(projectRoot, androidRoot, packageName) {
  const source = path.join(projectRoot, 'tools/quest/spatialhost');
  const target = path.join(androidRoot, 'app/src/spatialhost');
  const testTarget = path.join(androidRoot, 'app/src/testSpatialhost');
  const packagePath = packageName.split('.');
  const javaDir = path.join(target, 'java', ...packagePath);
  const testJavaDir = path.join(testTarget, 'java', ...packagePath);
  fs.mkdirSync(javaDir, { recursive: true });
  fs.mkdirSync(testJavaDir, { recursive: true });
  for (const fileName of ['SpatialHostActivity.kt', 'SpatialHostLogic.kt', 'SpatialHostSystems.kt']) {
    const kotlin = fs.readFileSync(path.join(source, fileName), 'utf8');
    fs.writeFileSync(path.join(javaDir, fileName), kotlin.replace(/^package .+$/m, `package ${packageName}`));
  }
  const testKotlin = fs.readFileSync(path.join(source, 'SpatialHostLogicTest.kt'), 'utf8');
  fs.writeFileSync(
    path.join(testJavaDir, 'SpatialHostLogicTest.kt'),
    testKotlin.replace(/^package .+$/m, `package ${packageName}`),
  );
  fs.copyFileSync(path.join(source, 'AndroidManifest.xml'), path.join(target, 'AndroidManifest.xml'));
  fs.rmSync(path.join(target, 'assets', 'spatial-panel'), { recursive: true, force: true });
  ensureSpatialHostIdsXml(path.join(androidRoot, 'app/src/main/res/values/ids.xml'));
  const mainApplicationPath = path.join(androidRoot, 'app/src/main/java', ...packagePath, 'MainApplication.kt');
  if (fs.existsSync(mainApplicationPath)) {
    const currentSource = fs.readFileSync(mainApplicationPath, 'utf8');
    const patchedSource = patchMainApplicationSource(currentSource);
    if (patchedSource !== currentSource) fs.writeFileSync(mainApplicationPath, patchedSource, 'utf8');
  }
}

function withQuestSpatialHost(config) {
  const withSpatialPlugin = withProjectBuildGradle(config, (mod) => {
    mod.modResults.contents = patchProjectGradle(mod.modResults.contents);
    return mod;
  });
  const withGradle = withAppBuildGradle(withSpatialPlugin, (mod) => {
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

withQuestSpatialHost.patchProjectGradle = patchProjectGradle;
withQuestSpatialHost.patchGradle = patchGradle;
withQuestSpatialHost.patchMainApplicationSource = patchMainApplicationSource;
withQuestSpatialHost.installFiles = installFiles;
module.exports = withQuestSpatialHost;
