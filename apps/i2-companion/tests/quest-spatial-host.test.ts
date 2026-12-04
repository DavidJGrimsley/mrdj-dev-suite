import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';

import {
  CHAT_MESSAGE_MAX_COUNT,
  CHAT_TEXT_MAX_CHARS,
  parseHostSnapshot,
  parsePanelMessage,
} from '../../i2-ide-prototype/src/spatial/contracts.ts';
import {
  DEMO_EMAIL,
  DEMO_PASSWORD,
  SIGN_IN_ERROR,
} from '../../i2-ide-prototype/src/spatial/signIn.ts';
import {
  DEMO_AUTH_EMAIL,
  DEMO_AUTH_ERROR,
  DEMO_AUTH_PASSWORD,
} from '../src/data/seeded-workspace.ts';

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

function spatialHostBlock(contents: string): string {
  const start = contents.indexOf('spatialhost {');
  const end = contents.indexOf('homeproof {', start);
  assert.ok(start > 0);
  assert.ok(end > start);
  return contents.slice(start, end);
}

test('spatial host gradle patch is idempotent across LF and CRLF and keeps the home proof variant', () => {
  const questGradle = withQuestHomeProof.patchAppBuildGradle(sampleGradle);
  const patched = withQuestSpatialHost.patchGradle(questGradle);
  assert.equal(withQuestSpatialHost.patchGradle(patched), patched);
  assert.equal(withQuestHomeProof.patchAppBuildGradle(patched), patched);

  // Windows CRLF round-trip must preserve CRLF without emitting \r\r
  const crlfSource = sampleGradle.replace(/\n/g, '\r\n');
  const crlfHome = withQuestHomeProof.patchAppBuildGradle(crlfSource);
  assert.equal(crlfHome.includes('\r\r'), false);
  const crlfPatched = withQuestSpatialHost.patchGradle(crlfHome);
  assert.equal(crlfPatched.includes('\r\r'), false);
  assert.equal(crlfPatched.includes('\r\n'), true);
  assert.equal(withQuestSpatialHost.patchGradle(crlfPatched), crlfPatched);
  assert.equal(withQuestHomeProof.patchAppBuildGradle(crlfPatched), crlfPatched);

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
  assert.match(patched, /generated\/spatialPanelAssets\/spatialhost/);
  assert.match(patched, /generated\/spatialJniLibs\/spatialhost/);
  assert.match(patched, /generated\/homeProofAssets\/homeproof/);
  assert.match(patched, /generated\/spatialJniLibs\/homeproof/);
  assert.match(patched, /tasks\.register\('syncSpatialHostAssets'\)/);
  assert.match(patched, /preSpatialhostBuild/);
  assert.match(patched, /preHomeproofBuild/);
  assert.doesNotMatch(patched, /preBuild\.dependsOn/);
  assert.equal(
    patched.split('spatialhostImplementation("androidx.webkit:webkit:1.14.0")').length,
    2
  );
  assert.equal(
    patched.split('implementation("com.meta.spatial:meta-spatial-sdk-vr:0.15.0")').length,
    2
  );
  assert.equal(patched.split('testSpatialhostImplementation("junit:junit:4.13.2")').length, 2);

  // Meet Infie's model ships beside, never inside, the WebView-served spatial-panel folder.
  const syncStart = patched.indexOf("tasks.register('syncSpatialHostAssets')");
  const syncTask = patched.slice(syncStart, patched.indexOf('tasks.configureEach', syncStart));
  assert.match(syncTask, /def infieDir = file\("\$projectRoot\/assets\/infie"\)/);
  assert.match(syncTask, /def infieOut = new File\(spatialPanelOutRoot, "infie"\)/);
  assert.match(syncTask, /include\("infie-mist\.glb"\)/);
  assert.match(syncTask, /infie-mist\.glb'\)\.isFile\(\)/);
  assert.doesNotMatch(syncTask, /spatialPanelOut, "infie"/);
  assert.doesNotMatch(syncTask, /homeproof\/index\.html|fontsDir/);
  assert.equal(patched.split("tasks.register('syncSpatialHostAssets')").length, 2);
  // Home Proof keeps its own copy of the model.
  const homeTask = patched.slice(patched.indexOf("tasks.register('syncHomeProofAssets')"));
  assert.match(homeTask, /into\(new File\(homeProofAssetsOut, "infie"\)\)/);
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
  const spatialFirst = withQuestSpatialHost.patchMainApplicationSource(sampleMainApp);
  const patched = withQuestHomeProof.patchMainApplicationSource(spatialFirst);
  assert.equal(withQuestHomeProof.patchMainApplicationSource(patched), patched);
  assert.equal(withQuestSpatialHost.patchMainApplicationSource(patched), patched);
  assert.match(patched, /if \(BuildConfig\.IS_HOME_PROOF \|\| BuildConfig\.IS_SPATIAL_HOST\)/);
  assert.match(patched, /if \(!BuildConfig\.IS_HOME_PROOF && !BuildConfig\.IS_SPATIAL_HOST\)/);
  assert.equal(patched.split('loadReactNative(this)').length, 2);
});

test('spatial host skips React Native without dropping the home proof guard', () => {
  const homePatched = withQuestHomeProof.patchMainApplicationSource(sampleMainApp);
  const patched = withQuestSpatialHost.patchMainApplicationSource(homePatched);
  assert.equal(withQuestSpatialHost.patchMainApplicationSource(patched), patched);
  assert.match(patched, /if \(BuildConfig\.IS_HOME_PROOF \|\| BuildConfig\.IS_SPATIAL_HOST\)/);
  assert.match(patched, /if \(!BuildConfig\.IS_HOME_PROOF && !BuildConfig\.IS_SPATIAL_HOST\)/);
  assert.doesNotMatch(patched, /if \(BuildConfig\.IS_HOME_PROOF\) \{/);
});

test('spatial host and home proof installFiles are idempotent and isolate variant assets', () => {
  const tempRoot = fs.mkdtempSync(path.join(os.tmpdir(), 'i2-quest-plugin-'));
  try {
    const projectRoot = process.cwd();
    const androidRoot = path.join(tempRoot, 'android');
    const mainJava = path.join(androidRoot, 'app/src/main/java/com/mrdj/i2companion');
    const legacyMainHomeproof = path.join(androidRoot, 'app/src/main/assets/homeproof');
    const legacySpatialAssets = path.join(androidRoot, 'app/src/spatialhost/assets/spatial-panel');
    fs.mkdirSync(mainJava, { recursive: true });
    fs.mkdirSync(legacyMainHomeproof, { recursive: true });
    fs.mkdirSync(legacySpatialAssets, { recursive: true });
    fs.writeFileSync(path.join(legacyMainHomeproof, 'index.html'), 'legacy');
    fs.writeFileSync(path.join(legacySpatialAssets, 'index.html'), 'legacy');
    fs.writeFileSync(path.join(mainJava, 'MainApplication.kt'), sampleMainApp);

    withQuestSpatialHost.installFiles(projectRoot, androidRoot, 'com.mrdj.i2companion');
    withQuestHomeProof.applyQuestHomeProofFiles(projectRoot, androidRoot, 'com.mrdj.i2companion');
    // Second run must stay clean and idempotent
    withQuestSpatialHost.installFiles(projectRoot, androidRoot, 'com.mrdj.i2companion');
    withQuestHomeProof.applyQuestHomeProofFiles(projectRoot, androidRoot, 'com.mrdj.i2companion');

    const spatialManifest = fs.readFileSync(
      path.join(androidRoot, 'app/src/spatialhost/AndroidManifest.xml'),
      'utf8'
    );
    assert.match(
      spatialManifest,
      /<uses-permission android:name="com\.oculus\.permission\.RENDER_MODEL"/
    );
    assert.match(
      spatialManifest,
      /<uses-permission android:name="com\.oculus\.permission\.HAND_TRACKING"/
    );
    assert.match(
      spatialManifest,
      /<uses-feature android:name="oculus\.software\.handtracking" android:required="false"/
    );
    assert.match(
      spatialManifest,
      /<uses-feature android:name="com\.oculus\.feature\.RENDER_MODEL"/
    );
    assert.match(
      spatialManifest,
      /<uses-feature android:name="com\.oculus\.feature\.VIRTUAL_KEYBOARD"/
    );
    assert.match(
      spatialManifest,
      /<uses-feature android:name="oculus\.software\.overlay_keyboard"/
    );

    assert.equal(fs.existsSync(legacyMainHomeproof), false);
    assert.equal(fs.existsSync(legacySpatialAssets), false);
    assert.equal(
      fs.existsSync(
        path.join(
          androidRoot,
          'app/src/spatialhost/java/com/mrdj/i2companion/SpatialHostActivity.kt'
        )
      ),
      true
    );
    assert.equal(
      fs.existsSync(
        path.join(androidRoot, 'app/src/spatialhost/java/com/mrdj/i2companion/SpatialHostLogic.kt')
      ),
      true
    );
    assert.equal(
      fs.existsSync(
        path.join(
          androidRoot,
          'app/src/testSpatialhost/java/com/mrdj/i2companion/SpatialHostLogicTest.kt'
        )
      ),
      true
    );
    assert.equal(
      fs.existsSync(path.join(androidRoot, 'app/src/homeproof/assets/homeproof/index.html')),
      false
    );

    const idsXml = fs.readFileSync(
      path.join(androidRoot, 'app/src/main/res/values/ids.xml'),
      'utf8'
    );
    assert.equal(idsXml.split('name="spatial_host_panel"').length, 2);
    assert.equal(idsXml.split('name="home_proof_webview_panel"').length, 2);

    const mainApp = fs.readFileSync(path.join(mainJava, 'MainApplication.kt'), 'utf8');
    assert.match(mainApp, /if \(BuildConfig\.IS_HOME_PROOF \|\| BuildConfig\.IS_SPATIAL_HOST\)/);
  } finally {
    fs.rmSync(tempRoot, { recursive: true, force: true });
  }
});

test('spatial host message contract accepts only allowlisted panel messages and home snapshots with onboarding state', () => {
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
  assert.deepEqual(
    parsePanelMessage(
      JSON.stringify({ version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' })
    ),
    { version: 1, type: 'auth.signIn', email: 'dev@i2.app', password: 'password' }
  );
  assert.equal(
    parsePanelMessage(JSON.stringify({ version: 1, type: 'auth.signIn', email: 'dev@i2.app' })),
    null
  );
  assert.equal(parsePanelMessage(JSON.stringify({ version: 1, type: 'auth.signUp' })), null);
  assert.equal(parsePanelMessage(''), null);
  assert.equal(parsePanelMessage('{'), null);
  for (const type of [
    'onboarding.next',
    'onboarding.back',
    'onboarding.target',
    'onboarding.complete',
    'onboarding.skip',
    'onboarding.replay',
  ]) {
    assert.deepEqual(parsePanelMessage(JSON.stringify({ version: 1, type })), { version: 1, type });
    assert.equal(
      parsePanelMessage(JSON.stringify({ version: 1, type, stepId: 'enter-home' })),
      null
    );
  }
  assert.deepEqual(
    parsePanelMessage(JSON.stringify({ version: 1, type: 'prefs.reducedMotion', value: 'reduce' })),
    { version: 1, type: 'prefs.reducedMotion', value: 'reduce' }
  );
  assert.equal(
    parsePanelMessage(JSON.stringify({ version: 1, type: 'prefs.reducedMotion', value: 'system' })),
    null
  );
  assert.equal(
    parsePanelMessage(
      JSON.stringify({ version: 1, type: 'onboarding.step', stepId: 'enter-home' })
    ),
    null
  );
  assert.equal(
    parsePanelMessage(JSON.stringify({ version: 1, type: 'layout.recenter', depth: 'onboarding' })),
    null
  );

  const experience = {
    mode: 'meet-infie',
    stepId: 'intro',
    status: 'none',
    level: 0,
    replay: false,
    reducedMotion: false,
    gates: { recenter: false, target: false, chat: false },
  };
  const session = { stage: 'ready', rejected: false };
  const snapshot = {
    version: 1,
    type: 'state.snapshot',
    context: { depth: 'home' },
    session,
    experience,
    messages: [{ id: 1, role: 'user', text: 'Hello' }],
  };
  assert.deepEqual(parseHostSnapshot(JSON.stringify(snapshot)), snapshot);
  // Meet Infie is an experience beside the depth, never a depth itself.
  for (const bad of [
    { ...snapshot, context: { depth: 'onboarding' } },
    { ...snapshot, context: { depth: 'meet-infie' } },
    { version: 1, type: 'state.snapshot', context: { depth: 'home' }, messages: [] },
    { ...snapshot, extra: true },
    { ...snapshot, experience: { ...experience, mode: 'project' } },
    { ...snapshot, experience: { ...experience, stepId: 'grab-window' } },
    { ...snapshot, experience: { ...experience, level: 2 } },
    { ...snapshot, experience: { ...experience, status: 'done' } },
    { ...snapshot, experience: { ...experience, extra: 1 } },
    { ...snapshot, experience: { ...experience, gates: { recenter: true, target: true } } },
    { ...snapshot, experience: { ...experience, gates: { ...experience.gates, chat: 'yes' } } },
    { ...snapshot, session: undefined },
    { ...snapshot, session: { stage: 'signed-in', rejected: false } },
    { ...snapshot, session: { ...session, email: 'dev@i2.app' } },
  ]) {
    assert.equal(parseHostSnapshot(JSON.stringify(bad)), null);
  }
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

test('spatial host native configuration enforces origin isolation, lifecycle, recenter, and no private imm reflection', () => {
  const activity = fs.readFileSync(
    path.join(process.cwd(), 'tools/quest/spatialhost/SpatialHostActivity.kt'),
    'utf8'
  );
  const logic = fs.readFileSync(
    path.join(process.cwd(), 'tools/quest/spatialhost/SpatialHostLogic.kt'),
    'utf8'
  );
  assert.match(activity, /class SpatialHostActivity : AppSystemActivity\(\)/);
  assert.match(activity, /PanelRenderMode\.Mesh\(\)/);
  assert.doesNotMatch(activity, /PanelRenderMode\.Layer\(/);
  assert.match(activity, /input = PanelInputOptions\(\)/);
  assert.match(activity, /VRFeature\(this, handMicrogestureLocomotion = false\)/);
  assert.match(activity, /tryFindSystem<IsdkSystem>\(\)/);
  assert.match(activity, /tryFindSystem<IsdkDefaultCursorSystem>\(\)/);
  assert.match(activity, /enableInput\(true\)/);
  assert.match(activity, /setShowControllers\(true\)/);
  assert.match(activity, /setShowHands\(true\)/);
  assert.doesNotMatch(activity, /InputSystem|SIMPLE_CONTROLLER|VrInputSystemType|dispatchKeyEvent/);
  assert.doesNotMatch(activity, /class PanelPointer|dispatchTouchEvent|verifyPanelInput/);
  assert.match(activity, /Visible\(true\)/);
  // Entrance: sign-in first; Infie starts hidden and fades in; the panel follows.
  assert.match(activity, /Transform\(infiePose\(anchor, null, 0f\)\),\s*Visible\(false\)/);
  assert.match(
    activity,
    /session\.signIn\(command\.email, command\.password, System\.nanoTime\(\)\)/
  );
  assert.match(activity, /if \(!session\.isReady\(\) && command\.needsSignedIn\(\)\)/);
  assert.match(activity, /panel\.setComponent\(Visible\(false\)\)/);
  assert.match(activity, /material\.setBlendMode\(BlendMode\.TRANSLUCENT\)/);
  assert.match(
    activity,
    /InfieMaterials\.ORIGINALS\[index\]\.translucent\) BlendMode\.TRANSLUCENT else BlendMode\.OPAQUE/
  );
  assert.match(
    activity,
    /chatState\.snapshotJson\(meetInfie\.experienceJson\(reducedMotion\), session\.json\(\)\)/
  );
  // Typed sign-in values are never logged.
  assert.doesNotMatch(activity, /Log\.[a-z]\([^)]*command\.(email|password)/);
  assert.match(logic, /override fun toString\(\): String = "SignIn\(redacted\)"/);
  assert.match(activity, /override fun onVRReady\(\)/);
  assert.match(activity, /WebChromeClient/);
  assert.match(activity, /onConsoleMessage/);
  assert.match(activity, /view\?\.setBackgroundColor\(PANEL_BACKGROUND\)/);
  assert.match(activity, /WebViewFeature\.WEB_MESSAGE_LISTENER/);
  assert.match(activity, /addWebMessageListener/);
  assert.match(logic, /const val ASSET_HOST = "appassets\.androidplatform\.net"/);
  assert.match(logic, /const val PANEL_PATH_PREFIX = "\/assets\/spatial-panel\/"/);
  assert.match(activity, /SpatialOriginPolicy\.isTrustedOrigin/);
  assert.match(activity, /SpatialOriginPolicy\.isPanelAssetUrl/);
  assert.match(activity, /SpatialOriginPolicy\.isPanelDocumentUrl/);
  assert.match(activity, /isMainFrame/);
  assert.match(activity, /allowFileAccess = false/);
  assert.match(activity, /allowContentAccess = false/);
  // SDK panels face along local -Z, so +Z must point away from the viewer.
  assert.match(activity, /PANEL_FRONT_AXIS = Vector3\(0f, 0f, -1f\)/);
  assert.match(activity, /Quaternion\.fromDirection\(-frontX, 0f, -frontZ\)/);
  // Sign-in faces the viewer from the anchor; afterwards the panel faces them from beside Infie.
  assert.match(activity, /panelRotationFacing\(front\.x, front\.z\)/);
  assert.match(activity, /panelRotationFacing\(slotFront\.x, slotFront\.z\)/);
  assert.match(activity, /panelRotationFacing\(nextDir\.x, nextDir\.z\)/);
  assert.match(activity, /override fun onRecenter\(isUserInitiated: Boolean\)/);
  assert.match(activity, /override fun onReceivedHttpError\(/);
  assert.match(activity, /override fun onRenderProcessGone\(/);
  assert.match(activity, /super\.onDestroy\(\)/);
  assert.ok(activity.indexOf('super.onDestroy()') < activity.indexOf('webView.destroy()'));
  assert.match(activity, /override fun onResume\(\)/);
  assert.match(activity, /override fun onPause\(\)/);
  // The system keyboard takes window focus; a field must keep its connection.
  assert.match(activity, /val webView = PanelWebView\(context\)/);
  assert.match(activity, /focusLossHeld = !hasWindowFocus && editing && !paused/);
  assert.match(activity, /if \(!focusLossHeld\) super\.onWindowFocusChanged\(hasWindowFocus\)/);
  assert.match(activity, /showUnavailable\(view\)/);
  assert.doesNotMatch(activity, /JavascriptInterface/);
  assert.doesNotMatch(activity, /addJavascriptInterface/);
  assert.doesNotMatch(activity, /PanelDisplayBase/);
  assert.doesNotMatch(activity, /setViewOrigin/);
  assert.doesNotMatch(activity, /IsdkGrabbable/);
  assert.doesNotMatch(activity, /file:\/\/\/android_asset/);
  // Meet Infie: a separate, never-hittable, animated 3D Infie.
  assert.match(logic, /const val INFIE_MODEL_URI = "infie\/infie-mist\.glb"/);
  assert.match(activity, /Uri\.parse\(SpatialHostConfig\.INFIE_MODEL_URI\)/);
  assert.match(activity, /hittable = MeshCollision\.NoCollision/);
  assert.match(activity, /Scale\(Vector3\(SpatialHostConfig\.INFIE_SCALE/);
  assert.match(activity, /PlaybackState\.PAUSED else PlaybackState\.PLAYING/);
  assert.match(activity, /playbackType = PlaybackType\.LOOP/);
  assert.match(activity, /track = 0/);
  assert.match(activity, /Quaternion\.fromDirection\(faceX, 0f, faceZ\)/);
  assert.doesNotMatch(activity, /TransformParent|IsdkBoxCollider|IsdkGrabProxy/);
  assert.match(
    activity,
    /getSharedPreferences\(SpatialHostConfig\.PREFS_NAME, Context\.MODE_PRIVATE\)/
  );
  assert.match(activity, /Settings\.Global\.ANIMATOR_DURATION_SCALE/);
  assert.match(activity, /meetInfie\.acceptsChat\(\)/);
  assert.match(activity, /if \(trigger == "recenter"\)/);

  const manifest = fs.readFileSync(
    path.join(process.cwd(), 'tools/quest/spatialhost/AndroidManifest.xml'),
    'utf8'
  );
  assert.match(manifest, /android:name="\.SpatialHostActivity"/);
  assert.match(manifest, /com\.oculus\.intent\.category\.VR/);
  assert.match(manifest, /tools:node="removeAll"/);
  assert.match(manifest, /DevLauncherActivity/);
  assert.match(manifest, /AuthActivity/);
  assert.match(manifest, /android:name="\.VRActivity"/);

  const panelTsx = fs.readFileSync(
    path.join(process.cwd(), '../i2-ide-prototype/src/spatial/panel.tsx'),
    'utf8'
  );
  const meetInfieTs = fs.readFileSync(
    path.join(process.cwd(), '../i2-ide-prototype/src/spatial/meetInfie.ts'),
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
    assert.equal(meetInfieTs.includes(forbidden), false);
  }
  // The sign-in panel reuses the prototype and companion demo account; it is not a real credential.
  assert.equal(DEMO_EMAIL, DEMO_AUTH_EMAIL);
  assert.equal(DEMO_PASSWORD, DEMO_AUTH_PASSWORD);
  assert.equal(SIGN_IN_ERROR, DEMO_AUTH_ERROR);
  assert.match(logic, new RegExp(`const val EMAIL = "${DEMO_AUTH_EMAIL.replace(/\./g, '\.')}"`));
  assert.match(logic, new RegExp(`const val PASSWORD = "${DEMO_AUTH_PASSWORD}"`));
  const signInTs = fs.readFileSync(
    path.join(process.cwd(), '../i2-ide-prototype/src/spatial/signIn.ts'),
    'utf8'
  );
  assert.match(signInTs, /Accounts are created in the i2 desktop app\./);
  assert.match(signInTs, /Sign-in is checked on this headset only\./);
  // The window lesson explains instead of pretending a grab happened.
  assert.match(meetInfieTs, /isn't available yet/);
  assert.match(
    meetInfieTs,
    /\{ id: "windows", gate: "none", activity: "none", interactive: false \}/
  );
  assert.match(meetInfieTs, /B07_ORCHESTRATOR_LINE/);
  assert.match(panelCss, /font-family:\s*"Space Grotesk"/);
  assert.match(panelCss, /font-family:\s*"Rounded Mplus 1c"/);
  assert.match(panelTsx, /data-focused=\{focused \? "true" : "false"\}/);
  assert.match(panelTsx, /DebugInstrumentPanel/);
  assert.match(panelTsx, /isDebugModeAllowed/);

  const shortCmake = fs.readFileSync(
    path.join(process.cwd(), 'tools/quest/short-cmake.gradle'),
    'utf8'
  );
  assert.match(shortCmake, /toRealPath\(\)/);
  assert.match(shortCmake, /nrq-cxx-\$\{checkoutKey\}/);
  assert.match(shortCmake, /\.nrq-nm-managed/);
});
