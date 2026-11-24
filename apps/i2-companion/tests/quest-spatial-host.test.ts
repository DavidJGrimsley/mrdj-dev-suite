import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import test from 'node:test';

import {
  CHAT_MESSAGE_MAX_COUNT,
  CHAT_TEXT_MAX_CHARS,
  parseHostSnapshot,
  parsePanelMessage,
} from '../../i2-ide-prototype/src/spatial/contracts.ts';

const withQuestHomeProof = (await import('../tools/quest/with-quest-home-proof.cjs')).default;
const withQuestSpatialHost = (await import('../tools/quest/with-quest-spatial-host.cjs')).default;

const sampleGradle = [
  'android {',
  '    defaultConfig {',
  '        buildConfigField "String", "REACT_NATIVE_RELEASE_LEVEL", "\\"stable\\""',
  '    }',
  '    buildTypes {',
  '        debug {',
  '            signingConfig signingConfigs.debug',
  '        }',
  '    }',
  '    packagingOptions {',
  '        jniLibs {',
  '            useLegacyPackaging enableLegacyPackaging.toBoolean()',
  '        }',
  '    }',
  '    androidResources {',
  '    }',
  '}',
  'dependencies {',
  '    implementation("com.facebook.react:react-android")',
  '}',
].join('\n');

function spatialHostBlock(contents: string): string {
  const start = contents.indexOf('spatialhost {');
  const end = contents.indexOf('homeproof {', start);
  assert.ok(start > 0);
  assert.ok(end > start);
  return contents.slice(start, end);
}

test('spatial host gradle patch is idempotent and keeps the home proof variant', () => {
  const questGradle = withQuestHomeProof.patchAppBuildGradle(sampleGradle);
  const patched = withQuestSpatialHost.patchGradle(questGradle);
  assert.equal(withQuestSpatialHost.patchGradle(patched), patched);

  const debugIndex = patched.indexOf('debug {');
  const spatialIndex = patched.indexOf('spatialhost {');
  const homeIndex = patched.indexOf('homeproof {');
  assert.ok(debugIndex > 0 && debugIndex < spatialIndex && spatialIndex < homeIndex);

  const block = spatialHostBlock(patched);
  assert.match(block, /initWith debug/);
  assert.match(block, /applicationIdSuffix "\.spatial"/);
  assert.match(block, /IS_SPATIAL_HOST", "true"/);
  assert.doesNotMatch(block, /IS_HOME_PROOF/);
  assert.match(patched, /IS_HOME_PROOF", "false"/);
  assert.match(patched, /IS_HOME_PROOF", "true"/);
  assert.match(patched, /IS_SPATIAL_HOST", "false"/);
  assert.match(patched, /generated\/spatialJniLibs\/spatialhost/);
  assert.match(patched, /generated\/spatialJniLibs\/homeproof/);
  assert.match(patched, /tasks\.register\('syncSpatialHostAssets'\)/);
  assert.match(patched, /preSpatialhostBuild/);
  assert.equal(
    patched.split('spatialhostImplementation("androidx.webkit:webkit:1.14.0")').length,
    2
  );
  assert.equal(
    patched.split('implementation("com.meta.spatial:meta-spatial-sdk-vr:0.15.0")').length,
    2
  );
});

test('spatial host gradle patch repairs an early build type and a borrowed JNI path', () => {
  const broken = [
    'android {',
    '    defaultConfig {',
    '        buildConfigField "String", "REACT_NATIVE_RELEASE_LEVEL", "\\"stable\\""',
    '    }',
    '    buildTypes {',
    '        spatialhost {',
    '            initWith debug',
    '            applicationIdSuffix ".spatial"',
    '            buildConfigField "boolean", "IS_HOME_PROOF", "true"',
    '            signingConfig signingConfigs.debug',
    '        }',
    '        debug {',
    '            signingConfig signingConfigs.debug',
    '        }',
    '    }',
    '}',
    'dependencies {',
    '}',
    'android.sourceSets.spatialhost.jniLibs.srcDirs += ["$buildDir/generated/spatialJniLibs/homeproof"]',
    "tasks.register('i2SpatialPanelAssets', Sync) {",
    '}',
    "tasks.matching { it.name == 'mergeSpatialhostAssets' }.configureEach {",
    "    dependsOn(tasks.named('i2SpatialPanelAssets'))",
    '}',
  ].join('\n');

  const patched = withQuestSpatialHost.patchGradle(broken);
  assert.equal(withQuestSpatialHost.patchGradle(patched), patched);
  assert.ok(patched.indexOf('debug {') < patched.indexOf('spatialhost {'));
  assert.equal(patched.split('spatialhost {').length, 2);
  assert.match(patched, /IS_SPATIAL_HOST", "true"/);
  assert.doesNotMatch(patched, /IS_HOME_PROOF", "true"/);
  assert.doesNotMatch(patched, /i2SpatialPanelAssets/);
  assert.doesNotMatch(patched, /spatialJniLibs\/homeproof/);
  assert.match(patched, /spatialJniLibs\/spatialhost/);
});

test('home proof merges a spatial guard when Expo runs that plugin action first', () => {
  const sampleMainApp = [
    'class MainApplication : Application(), ReactApplication {',
    '  override fun onCreate() {',
    '    super.onCreate()',
    '    loadReactNative(this)',
    '  }',
    '  override fun onConfigurationChanged(newConfig: Configuration) {',
    '    super.onConfigurationChanged(newConfig)',
    '    ApplicationLifecycleDispatcher.onConfigurationChanged(this, newConfig)',
    '  }',
    '}',
  ].join('\n');
  const spatialFirst = withQuestSpatialHost.patchMainApplicationSource(sampleMainApp);
  const patched = withQuestHomeProof.patchMainApplicationSource(spatialFirst);
  assert.equal(withQuestHomeProof.patchMainApplicationSource(patched), patched);
  assert.equal(withQuestSpatialHost.patchMainApplicationSource(patched), patched);
  assert.match(patched, /if \(BuildConfig\.IS_HOME_PROOF \|\| BuildConfig\.IS_SPATIAL_HOST\)/);
  assert.match(patched, /if \(!BuildConfig\.IS_HOME_PROOF && !BuildConfig\.IS_SPATIAL_HOST\)/);
  assert.equal(patched.split('loadReactNative(this)').length, 2);
});

test('spatial host skips React Native without dropping the home proof guard', () => {
  const sampleMainApp = [
    'class MainApplication : Application(), ReactApplication {',
    '  override fun onCreate() {',
    '    super.onCreate()',
    '    loadReactNative(this)',
    '  }',
    '  override fun onConfigurationChanged(newConfig: Configuration) {',
    '    super.onConfigurationChanged(newConfig)',
    '    ApplicationLifecycleDispatcher.onConfigurationChanged(this, newConfig)',
    '  }',
    '}',
  ].join('\n');
  const homePatched = withQuestHomeProof.patchMainApplicationSource(sampleMainApp);
  const patched = withQuestSpatialHost.patchMainApplicationSource(homePatched);
  assert.equal(withQuestSpatialHost.patchMainApplicationSource(patched), patched);
  assert.match(patched, /if \(BuildConfig\.IS_HOME_PROOF \|\| BuildConfig\.IS_SPATIAL_HOST\)/);
  assert.match(patched, /if \(!BuildConfig\.IS_HOME_PROOF && !BuildConfig\.IS_SPATIAL_HOST\)/);
  assert.doesNotMatch(patched, /if \(BuildConfig\.IS_HOME_PROOF\) \{/);
});

test('spatial host message contract accepts only the three panel messages and home snapshots', () => {
  assert.deepEqual(parsePanelMessage(JSON.stringify({ version: 1, type: 'panel.ready' })), {
    version: 1,
    type: 'panel.ready',
  });
  assert.deepEqual(parsePanelMessage(JSON.stringify({ version: 1, type: 'layout.recenter' })), {
    version: 1,
    type: 'layout.recenter',
  });
  assert.deepEqual(
    parsePanelMessage(JSON.stringify({ version: 1, type: 'chat.submit', text: 'Hello' })),
    {
      version: 1,
      type: 'chat.submit',
      text: 'Hello',
    }
  );
  assert.equal(
    parsePanelMessage(JSON.stringify({ version: 1, type: 'panel.ready', extra: true })),
    null
  );
  assert.equal(parsePanelMessage(JSON.stringify({ version: 2, type: 'panel.ready' })), null);
  assert.equal(
    parsePanelMessage(JSON.stringify({ version: 1, type: 'chat.submit', text: '   ' })),
    null
  );
  assert.equal(
    parsePanelMessage(
      JSON.stringify({ version: 1, type: 'chat.submit', text: 'x'.repeat(CHAT_TEXT_MAX_CHARS + 1) })
    ),
    null
  );
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'window.create' })), null);
  assert.equal(parsePanelMessage(''), null);
  assert.equal(parsePanelMessage('{'), null);

  const snapshot = {
    version: 1,
    type: 'state.snapshot',
    context: { depth: 'home' },
    messages: [{ id: 1, role: 'user', text: 'Hello' }],
  };
  assert.deepEqual(parseHostSnapshot(JSON.stringify(snapshot)), snapshot);
  assert.equal(
    parseHostSnapshot(
      JSON.stringify({ ...snapshot, context: { depth: 'project', projectId: 'pet' } })
    ),
    null
  );
  assert.equal(
    parseHostSnapshot(
      JSON.stringify({
        ...snapshot,
        messages: Array.from({ length: CHAT_MESSAGE_MAX_COUNT + 1 }, (_, id) => ({
          id,
          role: 'user',
          text: 'n',
        })),
      })
    ),
    null
  );
  assert.equal(
    parseHostSnapshot(
      JSON.stringify({ ...snapshot, messages: [{ id: 1, role: 'assistant', text: 'no' }] })
    ),
    null
  );
});

test('spatial host activity stays off the proof bridge and private input field', () => {
  const activity = fs.readFileSync(
    path.join(process.cwd(), 'tools/quest/spatialhost/SpatialHostActivity.kt'),
    'utf8'
  );
  assert.match(activity, /class SpatialHostActivity : AppSystemActivity\(\)/);
  assert.match(activity, /WebViewFeature\.WEB_MESSAGE_LISTENER/);
  assert.match(activity, /addWebMessageListener/);
  assert.match(activity, /https:\/\/appassets\.androidplatform\.net/);
  assert.match(activity, /isMainFrame/);
  assert.match(activity, /allowFileAccess = false/);
  assert.match(activity, /allowContentAccess = false/);
  assert.match(
    activity,
    /Quaternion\.fromDirection\(toViewerX \/ toLength, 0f, toViewerZ \/ toLength\)/
  );
  assert.match(activity, /Quaternion\.fromDirection\(steppedX, 0f, steppedZ\)/);
  assert.match(activity, /YAW_DEAD_ZONE_RAD/);
  assert.match(activity, /replyProxy = null/);
  assert.match(activity, /override fun onResume\(\)/);
  assert.match(activity, /override fun onPause\(\)/);
  assert.match(activity, /applyPanelLayerZIndex\(sceneObj\)/);
  assert.match(activity, /showUnavailable\(view\)/);
  assert.doesNotMatch(activity, /JavascriptInterface/);
  assert.doesNotMatch(activity, /addJavascriptInterface/);
  assert.doesNotMatch(activity, /PanelDisplayBase/);
  assert.doesNotMatch(activity, /setViewOrigin/);
  assert.doesNotMatch(activity, /IsdkGrabbable/);
  assert.doesNotMatch(activity, /file:\/\/\/android_asset/);

  const manifest = fs.readFileSync(
    path.join(process.cwd(), 'tools/quest/spatialhost/AndroidManifest.xml'),
    'utf8'
  );
  assert.match(manifest, /android:name="\.SpatialHostActivity"/);
  assert.match(manifest, /com\.oculus\.intent\.category\.VR/);
  assert.match(manifest, /android.intent.action.VIEW/);
  assert.match(manifest, /android:name="\.VRActivity"/);

  const panelTsx = fs.readFileSync(
    path.join(process.cwd(), '../i2-ide-prototype/src/spatial/panel.tsx'),
    'utf8'
  );
  const panelCss = fs.readFileSync(
    path.join(process.cwd(), '../i2-ide-prototype/src/spatial/panel.css'),
    'utf8'
  );
  for (const forbidden of [
    'Spatial Home Proof',
    'Meta Spatial SDK',
    'Test DOM Button',
    'Submitted:',
    'OpenXR',
    'Viro',
    'layer slots',
  ]) {
    assert.equal(panelTsx.includes(forbidden), false);
    assert.equal(panelCss.includes(forbidden), false);
  }
  assert.match(panelCss, /font-family:\s*"Space Grotesk"/);
  assert.match(panelCss, /font-family:\s*"Rounded Mplus 1c"/);
  assert.match(panelTsx, /data-focused=\{focused \? "true" : "false"\}/);
  assert.match(panelTsx, /DebugInstrumentPanel/);

  const shortCmake = fs.readFileSync(
    path.join(process.cwd(), 'tools/quest/short-cmake.gradle'),
    'utf8'
  );
  assert.match(shortCmake, /toRealPath\(\)/);
});
