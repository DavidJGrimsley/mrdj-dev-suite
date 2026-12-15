import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';

import {
  CHAT_MESSAGE_MAX_COUNT,
  CHAT_TEXT_MAX_CHARS,
  parseHostInput,
  parseHostReveal,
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
  assert.match(patched, /tasks.register\('buildSpatialInfie', Exec\)/);
  assert.match(syncTask, /inputs.files\(forms\)/);
  assert.match(syncTask, /def infieOut = new File\(spatialPanelOutRoot, "infie"\)/);
  assert.match(syncTask, /from\(forms\)/);
  assert.match(syncTask, /include\("infie-forms\.glb"\)/);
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

    for (const name of ['SpatialHostActivity.kt', 'SpatialHostLogic.kt', 'SpatialHostSystems.kt']) {
      assert.equal(
        fs.readFileSync(
          path.join(androidRoot, 'app/src/spatialhost/java/com/mrdj/i2companion', name),
          'utf8'
        ),
        fs.readFileSync(path.join(projectRoot, 'tools/quest/spatialhost', name), 'utf8')
      );
    }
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
    // Floating messages, Home projects, centered controls (plus debug flat ref), and Project depth landing card.
    assert.equal(idsXml.split('name="spatial_host_messages"').length, 2);
    assert.equal(idsXml.split('name="spatial_host_projects"').length, 2);
    assert.equal(idsXml.split('name="spatial_host_controls"').length, 2);
    assert.equal(idsXml.split('name="spatial_host_controls_flat_ref"').length, 2);
    assert.equal(idsXml.split('name="spatial_host_project"').length, 2);
    assert.equal(idsXml.split('name="home_proof_webview_panel"').length, 2);

    const mainApp = fs.readFileSync(path.join(mainJava, 'MainApplication.kt'), 'utf8');
    assert.match(mainApp, /if \(BuildConfig\.IS_HOME_PROOF \|\| BuildConfig\.IS_SPATIAL_HOST\)/);
  } finally {
    fs.rmSync(tempRoot, { recursive: true, force: true });
  }
});

test('mist secondary motion preserves supplied assets, authored Idle and phone/legacy model paths', () => {
  const originalHashes: Record<string, string> = {
    'infie-mist.glb': 'a1448ea483302fc32a9a58f6d6a8863b05483d5c103bb5c67556b79d9f8273b4',
    'infie-controller.glb': 'b1c688bf77a098f93320fa596e82af5ed652dc2e85dccfb123a8b1b761a48799',
    'infie_compile_realtime.glb':
      '36f8518951aa47820a97803f2637afa77a736677988f9a923b22312e7283979a',
    'infie_glyph_realtime.glb': 'bc8ffaa0107bbb78d674247803652a2955c1c63639e931f0b9e38b10ead10f54',
    'infie_surge_realtime.glb': 'a441997d58318b04d6ea3a48ed2c553995387c9a8b54d8d12941d67583b7ace6',
  };
  for (const [name, hash] of Object.entries(originalHashes)) {
    const binary = fs.readFileSync(path.join(process.cwd(), 'assets/infie', name));
    assert.equal(createHash('sha256').update(binary).digest('hex'), hash, name);
  }
  const binary = fs.readFileSync(path.join(process.cwd(), 'assets/infie/infie-mist.glb'));
  const gltf = JSON.parse(binary.subarray(20, 20 + binary.readUInt32LE(12)).toString());
  assert.equal(gltf.nodes.length, 16);
  assert.equal(gltf.meshes.length, 11);
  assert.equal(gltf.skins?.length ?? 0, 0);
  assert.equal(gltf.animations[0].name, 'Idle');
  assert.equal(gltf.materials.length, 4);
  assert.equal(
    gltf.materials.find((m: { name: string }) => m.name === 'GLB_Tail').alphaMode,
    'BLEND'
  );
  assert.equal(gltf.images[0].name, 'Infie_MistOpacity');
  assert.equal(gltf.images[0].mimeType, 'image/png');
  const parent = gltf.nodes.find((n: { name: string }) => n.name === 'Tail_Control');
  for (let i = 1; i <= 5; i++) {
    const index = gltf.nodes.findIndex((n: { name: string }) => n.name === `Tail_Wisp_${i}`);
    const node = gltf.nodes[index];
    assert.ok(parent.children.includes(index));
    assert.deepEqual(node.rotation ?? [0, 0, 0, 1], [0, 0, 0, 1]);
    assert.deepEqual(node.scale ?? [1, 1, 1], [1, 1, 1]);
    assert.deepEqual(node.translation ?? [0, 0, 0], [0, 0, 0]);
    const channels = gltf.animations[0].channels.filter(
      (c: { target: { node: number } }) => c.target.node === index
    );
    assert.deepEqual(
      channels.map((c: { target: { path: string } }) => c.target.path),
      ['weights']
    );
    assert.ok(
      gltf.meshes[node.mesh].primitives.every((p: { targets: unknown[] }) => p.targets.length > 0)
    );
  }
  const phoneAssets = fs.readFileSync(
    path.join(process.cwd(), 'src/features/infie/infie-assets.ts'),
    'utf8'
  );
  assert.match(phoneAssets, /assets\/infie\/infie-mist\.glb/);
});

test('Quest composite retains one live core, synced rim and unanimated detail pivots', async () => {
  const { buildInfie } = await import('../tools/quest/build-infie.cjs');
  const bytes = buildInfie();
  assert.equal(bytes.readUInt32LE(8), bytes.length);
  const end = 20 + bytes.readUInt32LE(12);
  const g = JSON.parse(bytes.toString('utf8', 20, end));
  const names: string[] = g.nodes.map((node: { name: string }) => node.name);
  assert.equal(new Set(names).size, names.length);
  assert.equal(g.animations.length, 1);
  const [clip] = g.animations;
  assert.equal(clip.name, 'Idle');
  const animated = new Map<string, number>();
  for (const { target, sampler } of clip.channels) {
    assert.equal(g.accessors[clip.samplers[sampler].input].max[0], 6);
    const key = names[target.node] + '/' + target.path;
    assert(!animated.has(key));
    animated.set(key, sampler);
    assert(!names[target.node].startsWith('Reveal_'));
  }
  for (const [form, count] of Object.entries({ glyph: 89, compile: 64, surge: 1 })) {
    for (let i = 0; i < count; i++) {
      const gate = g.nodes[names.indexOf('Reveal_' + form + '_' + i)];
      assert.deepEqual(gate.scale, [1e-5, 1e-5, 1e-5]);
    }
  }
  assert(animated.has('Compile_Cube_00/translation'));
  assert(animated.has('RT_Glyph_000/translation'));
  assert(animated.has('Surge_Arc_01/weights'));
  assert(animated.has('Infinity_Core/weights'));
  assert.equal(animated.get('LowerMist/weights'), animated.get('Infinity_Core/weights'));
  for (let i = 1; i <= 5; i++) {
    const name = 'Tail_Wisp_' + i;
    assert(animated.has(name + '/weights'));
    const p = g.meshes[g.nodes[names.indexOf(name)].mesh].primitives[0];
    const positions = g.accessors[p.attributes.POSITION];
    assert(positions.max[1] < 0 && positions.min[1] < -2.6);
    assert.equal(g.materials[p.material].name, 'GLB_Tail');
  }
  assert.equal(g.skins.length, 1);
  const [skin] = g.skins;
  assert.equal(names[skin.skeleton], 'Tail_Control');
  assert.deepEqual(skin.joints, g.nodes[skin.skeleton].children);
  assert.deepEqual(
    skin.joints.map((id: number) => names[id]),
    [
      ...Array.from({ length: 17 }, (_, i) => 'Smoke_' + i),
      ...Array.from({ length: 15 }, (_, i) => 'Bit_' + i),
    ]
  );
  for (const style of ['Mist', 'Glyph', 'Surge', 'Compile']) {
    const aura = style + '_Aura';
    if (style !== 'Mist')
      assert.equal(animated.get(aura + '/weights'), animated.get('Infinity_Core/weights'));
    const material = g.meshes[g.nodes[names.indexOf(aura)].mesh].primitives[0].material;
    assert.equal(g.materials[material].name, 'FX_' + style);
    assert.equal(
      g.materials[material].pbrMetallicRoughness.baseColorFactor[3],
      style === 'Mist' ? 1 : 0
    );
    const trail = g.nodes[names.indexOf(style + '_Trail')];
    // Quest skips the aura and draws broken triangles on the smoke if
    // a morph-only and a skinned primitive share this material.
    const trailMaterial = g.meshes[trail.mesh].primitives[0].material;
    assert.notEqual(trailMaterial, material);
    assert.equal(g.materials[trailMaterial].name, 'FX_' + style + '_Smoke');
    assert.equal(
      g.materials[trailMaterial].pbrMetallicRoughness.baseColorFactor[3],
      style === 'Mist' ? 1 : 0
    );
    assert.equal(trail.skin, 0);
  }
  for (const name of ['Mist_Aura', 'Mist_Pearl']) {
    const sampler = animated.get(name + '/weights');
    assert(sampler !== undefined && sampler !== animated.get('Infinity_Core/weights'));
    const mesh = g.meshes[g.nodes[names.indexOf(name)].mesh];
    const count = mesh.primitives[0].targets.length;
    const output = g.accessors[clip.samplers[sampler].output];
    const offset = end + 8 + g.bufferViews[output.bufferView].byteOffset + (output.byteOffset ?? 0);
    const keys = new Float32Array(bytes.buffer, bytes.byteOffset + offset, output.count);
    assert.deepEqual(keys.slice(0, count), keys.slice(-count));
    assert.notDeepEqual(keys.slice(0, count), keys.slice(90 * count, 91 * count));
    assert(
      mesh.primitives[0].targets.some(
        (t: { POSITION: number }) => g.accessors[t.POSITION].max[2] > 0.12
      )
    );
  }
  const bound = g.nodes.filter((n: { skin?: number }) => n.skin === 0);
  assert.equal(bound.length, 9);
  for (const node of bound) {
    assert(g.scenes[0].nodes.includes(names.indexOf(node.name)));
    const [{ attributes }] = g.meshes[node.mesh].primitives;
    const count = g.accessors[attributes.POSITION].count;
    for (const key of ['JOINTS_0', 'WEIGHTS_0']) {
      assert.equal(g.accessors[attributes[key]].count, count);
      assert.equal(g.accessors[attributes[key]].type, 'VEC4');
    }
    if (node.name === 'Compile_Trail') {
      const ids = g.accessors[attributes.JOINTS_0];
      const offset = end + 8 + g.bufferViews[ids.bufferView].byteOffset + (ids.byteOffset ?? 0);
      const joints = new Uint8Array(bytes.buffer, bytes.byteOffset + offset, count * 4);
      const digits = new Set<number>();
      for (let i = 0; i < joints.length; i += 4) {
        assert(joints[i] >= 17 && joints[i] < 32);
        digits.add(joints[i]);
      }
      assert.equal(digits.size, 15);
    }
    const weights = g.accessors[attributes.WEIGHTS_0];
    const start =
      end + 8 + g.bufferViews[weights.bufferView].byteOffset + (weights.byteOffset ?? 0);
    const values = new Float32Array(bytes.buffer, bytes.byteOffset + start, 4 * count);
    for (let i = 0; i < values.length; i += 4)
      assert(Math.abs(values[i] + values[i + 1] - 1) < 1e-6);
  }
  const logic = fs.readFileSync('tools/quest/spatialhost/SpatialHostLogic.kt', 'utf8');
  for (const m of g.materials) assert(logic.includes('Original("' + m.name + '"'));
});

test('native mist writes the smoke joints after animation using synchronized placement and explicit lifecycle rebasing', () => {
  const activity = fs.readFileSync(
    path.join(process.cwd(), 'tools/quest/spatialhost/SpatialHostActivity.kt'),
    'utf8'
  );
  const logic = fs.readFileSync(
    path.join(process.cwd(), 'tools/quest/spatialhost/SpatialHostLogic.kt'),
    'utf8'
  );
  const start = activity.indexOf('private fun updateMistTrail()');
  const end = activity.indexOf('private fun isContinueButtonPressed()', start);
  const mist = activity.slice(start, end);
  const systems = fs.readFileSync(
    path.join(process.cwd(), 'tools/quest/spatialhost/SpatialHostSystems.kt'),
    'utf8'
  );
  // The JVM suite executes this registration with the real SDK graph and tests its failure case.
  assert.match(
    activity,
    /registerSpatialHostSystems\(systemManager, faceUserSystem, mistTrailSystem\)/
  );
  assert.match(activity, /MistTrailSystem\(::updateMistTrail\)/);
  assert.match(mist, /val frame = pendingInfieMotionFrame/);
  assert.doesNotMatch(activity, /renderedInfieMotionFrame/);
  assert.match(
    activity,
    /Pose\(pose\.t\.copy\(\), pose\.q\.copy\(\)\), infieAppliedScale, dtSeconds/
  );
  assert.match(activity, /updateInfie\(viewer, viewerIsTracked\(viewer\), dt\)/);
  assert.match(activity, /placementEpoch\.incrementAndGet\(\)/);
  assert.match(activity, /setStageAnchor\(placement\)/);
  assert.match(activity, /setStageAnchor\(StageLayout\.reaim\(/);
  assert.match(
    activity,
    /synchronized\(anchorMotionLock\) \{\s+stageAnchor = placement\s+placementEpoch\.incrementAndGet\(\)/
  );
  assert.match(
    activity,
    /val \(anchor, epoch\) = synchronized\(anchorMotionLock\) \{ stageAnchor to placementEpoch\.get\(\) \}/
  );
  assert.match(activity, /session\.startReplayEntrance\(\)\s+mistResetSample\.set\(true\)/);
  assert.match(systems, /fun resetTimer\(\) \{\s+lastNanos = 0L\s+onReset\(\)/);
  assert.match(activity, /FaceUserSystem\(::updateFacing\) \{ mistResetSample\.set\(true\) \}/);
  assert.doesNotMatch(activity, /infieClockStart/);
  assert.match(activity, /InfieMistMotion\.NODE_NAMES\.map \{ obj\.getNodeIndex\(it\) \}/);
  assert.match(mist, /getNodeGlobalMatrix\(rig\.parent\)/);
  assert.match(mist, /matrix\.decompose\(\)/);
  assert.match(mist, /frame\.pose\.t \+ frame\.pose\.q \* \(parentPose\.t \* frame\.scale\)/);
  assert.match(mist, /frame\.pose\.q \* parentPose\.q/);
  assert.match(mist, /mistMotion\.step\(/);
  assert.match(mist, /mistMotion\.translations\(parent\.inverse\(\)\)/);
  assert.match(mist, /setLocalNodeTransformsBatch\(rig\.nodes, offsets, mistComponents\)/);
  assert.match(activity, /setLocalNodeTransformsBatch\(rig\.nodes, mistIdentity, mistComponents\)/);
  assert.doesNotMatch(activity, /TRANSFORM_RESET_UNSPECIFIED/);
  assert.doesNotMatch(mist, /\.materials|setAlbedoColor|setScale|setPosition|setRotationQuat/);
  assert.match(mist, /restoreMist\(rig\)/);
  assert.match(mist, /matrix == null\) \{[\s\S]*?mistMotion\.reset\(\)\s+restoreMist\(rig\)/);
  assert.match(mist, /infie_mist_unavailable/);
  assert.match(mist, /tipOffset=/);
  assert.match(logic, /const val TUTORIAL_ENTRANCE_MAX_S = 15f/);
  const css = fs.readFileSync(
    path.join(process.cwd(), '../i2-ide-prototype/src/spatial/panel.css'),
    'utf8'
  );
  assert.match(css, /animation: lesson-reveal 0\.5s ease-out both/);
  assert.match(logic, /const val INFIE_SCALE = 0\.05f/);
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
    gates: { target: false, chat: false },
  };
  const session = { stage: 'ready', rejected: false };
  const transition = { active: false, from: 'home', to: 'home', calm: false };
  const snapshot = {
    version: 1,
    type: 'state.snapshot',
    context: { depth: 'home' },
    transition,
    session,
    experience,
    messages: [
      { id: 1, role: 'assistant', text: "Hey it's nice to see you again, Null." },
      { id: 2, role: 'user', text: 'Hello' },
    ],
  };
  assert.deepEqual(parseHostSnapshot(JSON.stringify(snapshot)), snapshot);
  // Quest Home Depth carries valid project IDs ("pet" | "nothotdog") and transition state.
  const projectSnapshot = {
    ...snapshot,
    context: { depth: 'project', projectId: 'pet' },
    transition: { active: true, from: 'home', to: 'project', calm: false },
  };
  assert.deepEqual(parseHostSnapshot(JSON.stringify(projectSnapshot)), projectSnapshot);
  assert.deepEqual(
    parsePanelMessage(JSON.stringify({ version: 1, type: 'depth.openProject', projectId: 'pet' })),
    { version: 1, type: 'depth.openProject', projectId: 'pet' }
  );
  assert.deepEqual(
    parsePanelMessage(
      JSON.stringify({ version: 1, type: 'depth.openProject', projectId: 'nothotdog' })
    ),
    { version: 1, type: 'depth.openProject', projectId: 'nothotdog' }
  );
  assert.equal(
    parsePanelMessage(JSON.stringify({ version: 1, type: 'depth.openProject', projectId: 'bad' })),
    null
  );
  assert.deepEqual(parsePanelMessage(JSON.stringify({ version: 1, type: 'depth.home' })), {
    version: 1,
    type: 'depth.home',
  });
  // Meet Infie is an experience beside the depth, never a depth itself.
  for (const bad of [
    { ...snapshot, context: { depth: 'onboarding' } },
    { ...snapshot, context: { depth: 'meet-infie' } },
    { ...snapshot, context: { depth: 'project', projectId: 'unknown' } },
    { ...snapshot, context: { depth: 'session', projectId: 'pet', sessionId: 's1' } },
    { ...snapshot, transition: undefined },
    { ...snapshot, transition: { active: true, from: 'home', to: 'session', calm: false } },
    { version: 1, type: 'state.snapshot', context: { depth: 'home' }, messages: [] },
    { ...snapshot, extra: true },
    { ...snapshot, experience: { ...experience, mode: 'project' } },
    { ...snapshot, experience: { ...experience, stepId: 'windows' } },
    { ...snapshot, experience: { ...experience, stepId: 'grab-window' } },
    { ...snapshot, experience: { ...experience, level: 2 } },
    { ...snapshot, experience: { ...experience, status: 'done' } },
    { ...snapshot, experience: { ...experience, extra: 1 } },
    { ...snapshot, experience: { ...experience, gates: { recenter: true, target: true } } },
    // The forced recenter step and gate are gone.
    {
      ...snapshot,
      experience: { ...experience, gates: { recenter: false, target: false, chat: false } },
    },
    { ...snapshot, experience: { ...experience, stepId: 'facing' } },
    { ...snapshot, experience: { ...experience, gates: { ...experience.gates, chat: 'yes' } } },
    { ...snapshot, session: undefined },
    { ...snapshot, session: { stage: 'signed-in', rejected: false } },
    { ...snapshot, session: { ...session, email: 'dev@i2.app' } },
  ]) {
    assert.equal(parseHostSnapshot(JSON.stringify(bad)), null);
  }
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
      JSON.stringify({ ...snapshot, messages: [{ id: 1, role: 'system', text: 'no' }] })
    ),
    null
  );
  // The host forwards controller A and controls-bar taps as exact input, never as a panel command.
  assert.deepEqual(parseHostInput('{"version":1,"type":"input.continue"}'), {
    version: 1,
    type: 'input.continue',
  });
  assert.deepEqual(parseHostInput('{"version":1,"type":"input.continue","source":"tap"}'), {
    version: 1,
    type: 'input.continue',
    source: 'tap',
  });
  assert.equal(parseHostInput('{"version":1,"type":"input.continue","source":"mouse"}'), null);
  assert.equal(parseHostInput('{"version":1,"type":"input.continue","button":"A"}'), null);
  assert.equal(parsePanelMessage('{"version":1,"type":"input.continue"}'), null);
  assert.deepEqual(parsePanelMessage('{"version":1,"type":"onboarding.continue"}'), {
    version: 1,
    type: 'onboarding.continue',
  });
  assert.deepEqual(parsePanelMessage('{"version":1,"type":"onboarding.revealed","messageId":2}'), {
    version: 1,
    type: 'onboarding.revealed',
    messageId: 2,
  });
  assert.equal(parsePanelMessage('{"version":1,"type":"onboarding.revealed","messageId":0}'), null);
  assert.deepEqual(parseHostReveal('{"version":1,"type":"state.reveal","messageId":2}'), {
    version: 1,
    type: 'state.reveal',
    messageId: 2,
  });
  assert.equal(parseHostReveal('{"version":1,"type":"state.reveal","messageId":0}'), null);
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
  // Entrance: sign-in first; Infie starts hidden, fades in, flies, and lands; the panels follow.
  assert.match(
    activity,
    /Transform\(infiePose\(InfieStand\(anchor\.position,[^\n]*\)\)\),\s*Visible\(false\)/
  );
  // Every sign-in runs the tutorial entrance and then the lesson, whatever was stored;
  // nothing chooses a Home-first entrance. Replay flies it again before the lesson, and
  // the landing waits for the messages page's bridge so the first message shows at once.
  assert.match(activity, /if \(session\.signIn\(command\.email, command\.password\)\) \{/);
  assert.doesNotMatch(activity, /lessonFollows/);
  assert.doesNotMatch(logic, /lessonFollows|RETURN\b/);
  assert.match(logic, /beginEntrance\(EntranceKind\.TUTORIAL\)\r?\n\s+return true/);
  // Replay: the stage leaves READY before lessonMode is mirrored (publishSnapshot), so no
  // frame can map READY + lesson to the lesson layout before the replay entrance.
  assert.match(
    activity,
    /if \(meetInfie\.startReplay\(\)\) \{\r?\n\s+revealedMessageId = 0\r?\n\s+chatState\.startTutorialStream\(\)\r?\n\s+session\.startReplayEntrance\(\)/
  );
  assert.doesNotMatch(activity, /lessonMode = true\r?\n\s+session\.startReplayEntrance/);
  // Lesson commands (Skip included) stay refused until Infie has landed.
  assert.match(activity, /if \(!session\.isReady\(\) && command\.needsSignedIn\(\)\)/);
  assert.match(activity, /entrance_lesson_surface_timeout/);
  assert.match(
    activity,
    /val lessonSurfaceReady = surfaces\.getValue\(Surface\.MESSAGES\)\.replyProxy != null/
  );
  assert.match(activity, /session\.tick\(dtSeconds, reducedMotion, lessonSurfaceReady\)/);
  assert.match(activity, /@Volatile var replyProxy: JavaScriptReplyProxy\? = null/);
  assert.match(
    activity,
    /InfieEntrance\.stand\(session\.entranceSeconds, reduced, anchor, live, session\.entranceKind\)/
  );
  assert.match(activity, /HostLayout\.of\(session\.stage, lessonMode, depthNav\.depth\)/);
  assert.doesNotMatch(activity, /enum class Layout\b/);
  assert.match(logic, /fun flies\(reducedMotion: Boolean\): Boolean = !reducedMotion/);
  // Tutorial: one long continuous corkscrew spiral from a tiny distant glint into a full turn
  // around the viewer (no stitched approach/orbit seam). Replay keeps its glide, swirl, and orbit.
  assert.match(
    logic,
    /val SPIRAL_FLIGHT_S: Float = spiralTimes\[SPIRAL_TABLE_STEPS\]\.toFloat\(\)/
  );
  assert.match(logic, /const val SPIRAL_START_DISTANCE_M = 11\.5f/);
  assert.match(logic, /const val ENTRANCE_START_SCALE_FACTOR = 0\.3f/);
  assert.match(
    logic,
    /if \(kind == EntranceKind\.TUTORIAL\) return spiral\(seconds, anchor, nominal, liveViewer\)/
  );
  assert.doesNotMatch(logic, /APPROACH_S|ENTRANCE_START_DISTANCE_M|ENTRANCE_START_LIFT_M/);
  assert.match(logic, /val ORBIT_SWEEP_RAD = -2f \* PI_F \+ SpatialHostConfig\.INFIE_LAND_YAW_RAD/);
  assert.match(logic, /const val ORBIT_S = 5\.8f/);
  assert.match(logic, /const val MIN_HEAD_CLEARANCE_M = /);
  // Her size follows the entrance growth; reduced motion keeps her full size at the landing spot.
  assert.match(
    activity,
    /InfieEntrance\.scaleFactor\(session\.entranceSeconds, reduced, session\.entranceKind\)/
  );
  assert.match(activity, /setInfieScale\(SpatialHostConfig\.INFIE_SCALE \* growth\)/);
  // Every sign-in starts normal flow (replay = false); stored completion is never conflated with replay.
  assert.match(logic, /var mode: ExperienceMode = ExperienceMode\.MEET_INFIE\r?\n/);
  assert.match(logic, /var replay: Boolean = false\r?\n/);
  assert.doesNotMatch(logic, /var replay: Boolean = initial\.status != MeetInfieStatus\.NONE/);
  assert.doesNotMatch(logic, /else ExperienceMode\.HOME/);
  assert.match(
    logic,
    /fun startReplay\(\): Boolean \{\r?\n\s+if \(mode != ExperienceMode\.HOME\) return false/
  );
  assert.doesNotMatch(logic, /StepGate\.RECENTER|"facing"|noteRecentered|"windows"/);
  assert.doesNotMatch(activity, /noteRecentered/);
  // Floating messages panel + independent centered curved control bar: premultiplied blend,
  // no glass/backplate, render order strictly inside Meta SDK -3..+3 and below ISDK cursors (0).
  assert.match(activity, /registrationId = R\.id\.spatial_host_messages/);
  assert.match(activity, /registrationId = R\.id\.spatial_host_projects/);
  assert.match(activity, /registrationId = R\.id\.spatial_host_controls/);
  assert.match(activity, /registrationId = R\.id\.spatial_host_project/);
  assert.match(
    activity,
    /MESSAGES\("surface=messages&blend=\$\{SpatialHostConfig\.MESSAGES_BLEND\}", Color\.TRANSPARENT\)/
  );
  assert.match(
    activity,
    /PROJECTS\("surface=projects&blend=\$\{SpatialHostConfig\.MESSAGES_BLEND\}", Color\.TRANSPARENT\)/
  );
  assert.match(
    activity,
    /CONTROLS\("surface=controls&blend=\$\{SpatialHostConfig\.MESSAGES_BLEND\}", Color\.TRANSPARENT\)/
  );
  assert.match(
    activity,
    /PROJECT\("surface=project&blend=\$\{SpatialHostConfig\.MESSAGES_BLEND\}", Color\.TRANSPARENT\)/
  );
  assert.match(logic, /const val MESSAGES_BLEND = "premultiplied"/);
  assert.match(logic, /const val PANEL_MESH_RENDER_ORDER = -1\b/);
  assert.doesNotMatch(logic, /PANEL_MESH_RENDER_ORDER = -10|INFIE_TRANSLUCENT_RENDER_ORDER = -20/);
  assert.match(activity, /"premultiplied" -> AlphaMode\.PREMULTIPLIED/);
  assert.match(activity, /includeGlass = false/);
  assert.match(activity, /alphaMode = MESSAGES_ALPHA_MODE/);
  // The default control bar is a flat quad on the device-proven panel input path; standard SDK
  // CylinderShapeOptions calibration is strictly gated behind BuildConfig.DEBUG, with no custom
  // cylinder mesh creator, no manual IsdkCurvedPanel override, and no priority override.
  assert.doesNotMatch(activity, /cylinderSurface|PanelShapeType\.CYLINDER|IsdkCurvedPanel\(/);
  assert.match(
    activity,
    /if \(BuildConfig\.DEBUG && curveMode != ControlsCurveCalibrationMode\.FLAT\)/
  );
  assert.match(activity, /if \(!BuildConfig\.DEBUG\) return ControlsCurveCalibrationMode\.FLAT/);
  assert.match(activity, /registerInteractableObserver\(controls\)/);
  assert.match(activity, /unregisterInteractableObserver\(handle\)/);
  assert.match(activity, /PointerEventType\.Select\.id/);
  assert.match(activity, /withPanelRenderOrder\(options\)/);
  assert.match(activity, /setRenderOrder\(/);
  assert.match(activity, /applyPanelRenderOrder\(sceneObject, "messages"\)/);
  assert.match(activity, /applyPanelRenderOrder\(sceneObject, "projects"\)/);
  assert.match(activity, /applyPanelRenderOrder\(sceneObject, "controls"\)/);
  assert.match(activity, /applyPanelRenderOrder\(sceneObject, "project"\)/);
  assert.match(activity, /applyPanelRenderOrder\(sceneObject, "main"\)/);
  assert.match(activity, /HostLayout\.HOME -> listOfNotNull\(/);
  assert.match(
    activity,
    /HostLayout\.PROJECT -> listOfNotNull\(projectEntity\?\.let \{ it to projectYaw \}\)/
  );
  assert.match(activity, /messages_panel_config alphaMode=/);
  assert.match(activity, /controls_panel_config alphaMode=/);
  // Views are touched on the UI thread when a page is shown.
  assert.match(
    activity,
    /private fun invalidateSurface\(surface: Surface\) \{\r?\n\s+runOnUiThread \{/
  );
  assert.match(activity, /clickButtons = PanelConfigOptions\.DEFAULT_CLICK_BUTTONS,/);
  assert.doesNotMatch(activity, /DEFAULT_CLICK_BUTTONS and ButtonBits\.ButtonA\.inv\(\)/);
  assert.match(
    activity,
    /installPanelInputArbiter\(sceneObject, "messages", allowControllerButtonA = false\)/
  );
  assert.match(
    activity,
    /installPanelInputArbiter\(sceneObject, "projects", allowControllerButtonA = false\)/
  );
  assert.match(
    activity,
    /installPanelInputArbiter\(sceneObject, "controls", allowControllerButtonA = false\)/
  );
  assert.match(
    activity,
    /installPanelInputArbiter\(sceneObject, "project", allowControllerButtonA = false\)/
  );
  assert.match(
    activity,
    /installPanelInputArbiter\(sceneObject, "main", allowControllerButtonA = true\)/
  );
  assert.match(activity, /sceneObject\.removeInputListener\(0L\)/);
  assert.match(activity, /sceneObject\.addInputListener\(arbiter\)/);
  assert.match(activity, /private inner class PanelInputArbiter/);
  assert.match(activity, /syncPanelInputVisibility\(\)/);
  assert.match(activity, /pollControllerInputHealth\(\)/);
  assert.match(activity, /flushPendingPointerDispatches\(\)/);
  assert.match(activity, /reconcileIsdkSelectCount\(/);
  assert.match(activity, /scene\.onNoIntersectionInput\(/);
  // The real controller A and controls-bar Continue tap share one thread-safe debounce gate.
  assert.match(activity, /controller\.isPressed\(ButtonBits\.ButtonA\)/);
  assert.match(activity, /controller\.type == ControllerType\.CONTROLLER/);
  assert.match(activity, /val lessonShowing = appliedLayout == HostLayout\.LESSON && lessonMode/);
  assert.match(activity, /continueGate\.accept\(pressed, nowSeconds, lessonShowing\)/);
  assert.match(activity, /continueGate\.acceptTap\(nowSeconds, lessonShowing\)/);
  assert.match(activity, /continueGate\.syncPressed\(isContinueButtonPressed\(\)\)/);
  assert.match(activity, /PanelProtocol\.CONTINUE_TAP_INPUT/);
  assert.match(activity, /PanelProtocol\.CONTINUE_INPUT/);
  // Not in the 0.15.0 jars.
  assert.doesNotMatch(activity, /isButtonJustPressed|getController\(/);
  assert.match(activity, /if \(!session\.isReady\(\) && command\.needsSignedIn\(\)\)/);
  assert.match(activity, /panel\.setComponent\(Visible\(false\)\)/);
  // Infie GLB fade NEVER calls setAlbedoColor (which destroys Infie_MistOpacity.png!).
  assert.doesNotMatch(activity, /setAlbedoColor\(/);
  assert.doesNotMatch(logic, /setAlbedoColor\(/);
  assert.match(activity, /mesh\.getMaterialName\(index\)/);
  assert.match(activity, /InfieMaterials\.specByName\(name\)/);
  assert.match(activity, /getAttributeIndex\("albedoFactor"\)/);
  assert.match(activity, /getAttributeIndex\("emissiveFactor"\)/);
  assert.match(activity, /getAttributeIndex\("alphaParams"\)/);
  assert.match(activity, /getAttributeIndex\("minAlphaAlphaCutoff"\)/);
  assert.match(activity, /InfieMaterials\.planFade\(/);
  assert.match(activity, /InfieMaterials\.fallbackScale\(/);
  assert.doesNotMatch(activity, /\.texture != null/);
  assert.match(activity, /setDepthWrite\(DepthWrite\.ENABLE\)/);
  // Submit dismisses active IME/soft keyboard cleanly (OS still owns its keyboard dictation mic).
  assert.match(activity, /is PanelCommand\.Submit ->[\s\S]*?hideSoftKeyboard\(\)/);
  assert.match(activity, /webView\.endEditing\(\)/);
  assert.match(
    activity,
    /chatState\.snapshotJson\(\s*meetInfie\.experienceJson\(reducedMotion\),\s*session\.json\(\),\s*depthNav\.contextJson\(\),\s*depthNav\.transitionJson\(\),\s*\)/
  );
  // Typed sign-in values are never logged.
  assert.doesNotMatch(activity, /Log\.[a-z]\([^)]*command\.(email|password)/);
  assert.match(logic, /override fun toString\(\): String = "SignIn\(redacted\)"/);
  assert.match(activity, /override fun onVRReady\(\)/);
  assert.match(activity, /WebChromeClient/);
  assert.match(activity, /onConsoleMessage/);
  assert.match(activity, /view\?\.setBackgroundColor\(surface\.background\)/);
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
  // Every panel slot faces the viewer from its spot on the arc.
  assert.match(activity, /panelRotationFacing\(front\.x, front\.z\)/);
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
  assert.match(activity, /showUnavailable\(view, surface\)/);
  assert.doesNotMatch(activity, /JavascriptInterface/);
  assert.doesNotMatch(activity, /addJavascriptInterface/);
  assert.doesNotMatch(activity, /PanelDisplayBase/);
  assert.doesNotMatch(activity, /setViewOrigin/);
  assert.doesNotMatch(activity, /IsdkGrabbable/);
  assert.doesNotMatch(activity, /file:\/\/\/android_asset/);
  // Meet Infie: a separate, never-hittable, animated 3D Infie.
  assert.match(logic, /const val INFIE_MODEL_URI = "infie\/infie-forms\.glb"/);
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
  const homeDataTs = fs.readFileSync(
    path.join(process.cwd(), '../i2-ide-prototype/src/spatial/homeData.ts'),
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
    assert.equal(homeDataTs.includes(forbidden), false);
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
  // Window grabbing lesson is removed; exact new copy is present.
  assert.doesNotMatch(meetInfieTs, /WINDOWS_LINE|"windows"|Grabbing and moving windows/);
  assert.match(
    meetInfieTs,
    /export const INTRO_LINE = "Hey it's nice to see you again, Null\.";\r?\n/
  );
  assert.match(
    meetInfieTs,
    /I'm going to teach you how to use this VR experience and build projects in a whole new way\./
  );
  // The session-only chat notice was removed at the owner's request.
  assert.doesNotMatch(meetInfieTs, /CHAT_SESSION_NOTICE|kept for this session only/);
  assert.doesNotMatch(panelTsx, /CHAT_SESSION_NOTICE|kept for this session only/);
  assert.match(meetInfieTs, /export const HOME_ARRIVED_LINE = "And now we're Home";/);
  assert.match(
    meetInfieTs,
    /export const HOME_PROMPT_LINE = "Ask me anything, or open a project to get started\.";/
  );
  assert.match(meetInfieTs, /case "intro":\r?\n\s+return \[INTRO_LINE\];/);
  assert.doesNotMatch(meetInfieTs, /B07_ORCHESTRATOR_LINE/);
  assert.doesNotMatch(meetInfieTs, /RECENTER_LINE|"facing"/);
  // No on-screen Recenter, Skip tutorial, step counter, static Home greeting, or "Home" chrome.
  assert.doesNotMatch(
    panelTsx,
    /Skip tutorial|Enter Home|Recenter|INFIE_HOME_GREETING|Meet Infie ·/
  );
  assert.match(panelTsx, /role="tooltip"/);
  assert.match(panelTsx, /aria-describedby=\{tooltipId\}/);
  assert.match(panelTsx, /data-dissolving=/);
  assert.match(panelTsx, /data-morph-out=/);
  // Physical controller A never interrupts active typing; a deliberate controls tap blurs cleanly.
  assert.match(panelTsx, /parseHostInput\(event\.data\)/);
  assert.match(panelTsx, /if \(source === "button" && isEditingText\(\)\) return;/);
  assert.match(panelTsx, /if \(source === "tap" && isEditingText\(\)\) blurActiveElement\(\);/);
  assert.match(panelTsx, /className="a-badge"/);
  assert.match(panelCss, /font-family:\s*"Space Grotesk"/);
  // Home never fades in straight after the entrance: sign-in always leads to the lesson.
  assert.doesNotMatch(panelTsx, /previous === "entrance"/);
  // The floating surfaces fade in once per arrival, only when the host says the panel blends.
  assert.match(panelTsx, /SURFACE !== "main" && getQueryParam\("blend"\) === "premultiplied"/);
  assert.match(panelTsx, /FloatingControlsBar/);
  assert.match(panelTsx, /onboarding\.continue/);
  assert.match(panelTsx, /onboarding\.revealed/);
  assert.match(panelTsx, /parseHostReveal\(event\.data\)/);
  assert.doesNotMatch(panelTsx, /className="floating-controls"/);
  assert.match(panelTsx, /event\.animationName === "lesson-reveal"/);
  assert.match(
    panelCss,
    /\.floating-surface\[data-reveal="true"\]\[data-blend="premultiplied"\] \{\r?\n\s+animation: lesson-reveal 0\.5s ease-out both;/
  );
  assert.match(
    panelCss,
    /\.floating-surface\[data-reveal="true"\]\[data-reduced-motion="true"\] \{\r?\n\s+animation: none;/
  );
  assert.match(panelCss, /font-family:\s*"Rounded Mplus 1c"/);
  assert.match(panelTsx, /data-focused=\{focused \? "true" : "false"\}/);
  assert.match(panelTsx, /DebugInstrumentPanel/);
  assert.match(panelTsx, /isDebugModeAllowed/);
  // No RECORD_AUDIO or app-owned mic permission declared (dictation is OS-owned).
  assert.doesNotMatch(manifest, /RECORD_AUDIO/);

  const shortCmake = fs.readFileSync(
    path.join(process.cwd(), 'tools/quest/short-cmake.gradle'),
    'utf8'
  );
  assert.match(shortCmake, /toRealPath\(\)/);
  assert.match(shortCmake, /nrq-cxx-\$\{checkoutKey\}/);
  assert.match(shortCmake, /\.nrq-nm-managed/);
});

test('Home control bar presses route through the proven flat panel input path to the shared bridge', () => {
  const activity = fs.readFileSync(
    path.join(process.cwd(), 'tools/quest/spatialhost/SpatialHostActivity.kt'),
    'utf8'
  );
  const logic = fs.readFileSync(
    path.join(process.cwd(), 'tools/quest/spatialhost/SpatialHostLogic.kt'),
    'utf8'
  );
  const meetInfieTs = fs.readFileSync(
    path.join(process.cwd(), '../i2-ide-prototype/src/spatial/meetInfie.ts'),
    'utf8'
  );
  const classBody = (name: string): string => {
    const start = activity.indexOf(`private inner class ${name}`);
    assert.ok(start >= 0, `${name} must exist`);
    const end = activity.indexOf('\n  }\n', start);
    assert.ok(end > start, `${name} must close`);
    return activity.slice(start, end);
  };
  const controls = classBody('FloatingControlsPanelSettings');
  const messages = classBody('FloatingMessagesPanelSettings');
  const projects = classBody('FloatingProjectsPanelSettings');
  const projectCard = classBody('FloatingProjectCardPanelSettings');

  // 1. Physical input routing: messages, projects, and projectCard are always flat quads;
  // controls defaults to QuadShapeOptions (with debug-only standard SDK CylinderShapeOptions
  // calibration), with zero custom mesh creator or collision priority override.
  for (const body of [messages, projects, projectCard]) {
    assert.match(body, /shape = QuadShapeOptions\(/);
    assert.doesNotMatch(body, /sceneMeshCreator =|panelShapeType|Cylinder|cylinder/);
  }
  assert.match(
    controls,
    /curveMode: ControlsCurveCalibrationMode = ControlsCurveCalibrationMode\.FLAT/
  );
  assert.match(controls, /QuadShapeOptions\(/);
  assert.match(controls, /CylinderShapeOptions\(/);
  assert.doesNotMatch(controls, /sceneMeshCreator =|cylinderSurface/);
  for (const body of [controls, messages, projects, projectCard]) {
    assert.match(body, /renderMode = PanelRenderMode\.Mesh\(\)/);
    assert.match(
      body,
      /input = PanelInputOptions\(\s*clickButtons = PanelConfigOptions\.DEFAULT_CLICK_BUTTONS,\s*\)/
    );
    assert.match(body, /includeGlass = false/);
    assert.match(body, /alphaMode = MESSAGES_ALPHA_MODE/);
  }
  for (const body of [messages, projects, projectCard]) {
    assert.match(body, /return withPanelRenderOrder\(options\)/);
  }
  // The production bar keeps the flat QuadShapeOptions input surface and only bends its drawn
  // mesh; the debug cylinder path and the flat reference keep the SDK's own mesh.
  assert.match(
    controls,
    /return if \(shape is QuadShapeOptions && bendVisual\) \{\s+withBentControlsMesh\(options\)\s+\} else \{\s+withPanelRenderOrder\(options\)\s+\}/
  );
  const bentHelper = activity.slice(
    activity.indexOf('private fun withBentControlsMesh('),
    activity.indexOf('private fun applyPanelRenderOrder(')
  );
  assert.match(bentHelper, /ControlsBentSurface\.build\(\)/);
  assert.match(bentHelper, /SceneMesh\.meshWithMaterials\(/);
  assert.match(bentHelper, /SceneMaterial\(texture, config\.alphaMode, config\.panelShader\)/);
  assert.match(bentHelper, /setRenderOrder\(order\)/);
  assert.match(bentHelper, /controls_bent_mesh_failed fallback=flat/);
  assert.doesNotMatch(bentHelper, /panelShapeType|IsdkCurvedPanel|cylinderSurface|Cylinder/);
  assert.match(
    activity,
    /FloatingControlsPanelSettings\(ControlsCurveCalibrationMode\.FLAT, bendVisual = false\)/
  );
  // Backdrop: navy skybox (display-sRGB baseColor, no linear conversion) plus four soft,
  // additive, non-hittable glow billboards drawn before the panels without writing depth,
  // advanced from the frame loop and held still under reduced motion (see AmbientBackdrop).
  const backdrop = activity.slice(
    activity.indexOf('private fun createAmbientBackdrop()'),
    activity.indexOf('override fun onDestroy()')
  );
  assert.match(
    backdrop,
    /Mesh\(Uri\.parse\("mesh:\/\/skybox"\), hittable = MeshCollision\.NoCollision\)/
  );
  assert.match(backdrop, /AmbientBackdrop\.skyColor\(\)/);
  assert.match(backdrop, /unlit = true/);
  assert.match(backdrop, /Mesh\(Uri\.parse\(uri\), hittable = MeshCollision\.NoCollision\)/);
  assert.match(backdrop, /registerMeshCreator\(uri\)/);
  assert.match(
    backdrop,
    /SceneMaterial\(texture, AlphaMode\.ADDITIVE, SceneMaterial\.TEXTURED_UNLIT_SHADER\)/
  );
  assert.match(backdrop, /setBlendMode\(BlendMode\.ADDITIVE\)/);
  assert.match(backdrop, /setDepthWrite\(DepthWrite\.DISABLE\)/);
  assert.match(backdrop, /setRenderOrder\(AmbientBackdrop\.GLOW_RENDER_ORDER\)/);
  assert.match(backdrop, /Filter\.LINEAR/);
  assert.match(backdrop, /arrayOf\(material\),\s+false,/, 'glow meshes build no BVH');
  assert.doesNotMatch(backdrop, /mesh:\/\/sphere|Sphere\(|srgbToLinear/);
  assert.match(logic, /const val GLOW_RENDER_ORDER = -10/);
  assert.match(logic, /const val PANEL_MESH_RENDER_ORDER = -1/);
  assert.match(backdrop, /AmbientBackdrop\.advance\(ambientSeconds, dt, reducedMotion\)/);
  assert.match(
    activity,
    /createAmbientBackdrop\(\)\r?\n\s+systemManager\.findSystem<AvatarSystem>\(\)/
  );
  assert.match(activity, /updateAmbientBackdrop\(dt\)/);
  assert.match(logic, /const val SKY_SRGB = 0x0D1630/);
  assert.match(
    activity,
    /if \(!BuildConfig\.DEBUG\) return true\r?\n\s+return intent\?\.getBooleanExtra\("controlsBend", true\) != false/
  );
  assert.match(controls, /width = SpatialHostConfig\.CONTROLS_WIDTH_M/);
  assert.match(controls, /height = SpatialHostConfig\.CONTROLS_HEIGHT_M/);
  assert.doesNotMatch(activity, /setPanelCollisionPriority/);
  assert.doesNotMatch(logic, /CONTROLS_RADIUS_M|CurvedPanelPlacement/);
  // Default FLAT bar sits centered on its entity origin (CYLINDER_AXIS only shifts in debug calibration).
  assert.match(activity, /Transform\(controlsEntityPose\(controlsPlacement\)\)/);
  assert.match(
    activity,
    /val origin = StageLayout\.controlsCalibrationOrigin\(placement, controlsCurveMode\(\)\)/
  );
  assert.doesNotMatch(activity, /curvedPanelPose/);

  // 2. Every surface, including the controls page, gets the same bridge and its own reply proxy.
  assert.match(
    activity,
    /registrationId = R\.id\.spatial_host_controls,\n\s+dynamicViewCreator = \{ _, context -> createPanelView\(context, Surface\.CONTROLS\) \}/
  );
  assert.match(activity, /configureHostWebView\(webView, context, surface\)/);
  assert.match(activity, /surfaces\.getValue\(surface\)\.replyProxy = proxy/);
  // 3. Bridge initialization after any transition: a (re)loaded page's panel.ready always gets
  // the current snapshot (and the controls page the latest reveal), whatever the layout.
  assert.match(
    activity,
    /PanelCommand\.Ready -> \{\r?\n\s+publishSnapshot\(\)\r?\n\s+if \(\(surface == Surface\.CONTROLS \|\| surface == Surface\.CONTROLS_FLAT_REF\) && revealedMessageId > 0\) \{/
  );
  assert.match(
    activity,
    /surfaces\.values\.forEach \{ views -> views\.replyProxy\?\.postMessage\(payload\) \}/
  );
  // 4. Home bar commands are handled for any surface (no surface gate) and Motion is never refused.
  assert.match(
    activity,
    /PanelCommand\.OnboardingReplay -> \{\n[^}]*if \(meetInfie\.startReplay\(\)\) \{/
  );
  assert.match(
    activity,
    /is PanelCommand\.ReducedMotion -> \{\r?\n\s+meetInfie\.setMotion\(command\.preference\)\r?\n\s+refreshReducedMotion\(\)\r?\n\s+depthNav\.syncReducedMotion\(reducedMotion\)\r?\n\s+publishSnapshot\(\)/
  );
  assert.match(activity, /is PanelCommand\.ReducedMotion,\n\s+-> false/);
  const replayBlock = activity.slice(
    activity.indexOf('PanelCommand.OnboardingReplay -> {'),
    activity.indexOf('is PanelCommand.ReducedMotion -> {')
  );
  assert.doesNotMatch(replayBlock, /surface ==|surface !=/);

  // 5. Dismissing the keyboard really ends text editing (SDK 0.15.0 drops every panel touch
  // while the IME accepts text): the focused field is blurred, keeping its value as the draft.
  const hide = activity.slice(
    activity.indexOf('private fun hideSoftKeyboard() {'),
    activity.indexOf('/** Sends the same state to all pages.')
  );
  assert.match(hide, /webView\.endEditing\(\)/);
  assert.match(hide, /webView\.evaluateJavascript\(BLUR_FOCUSED_FIELD_JS, null\)/);
  assert.match(hide, /webView\.clearFocus\(\)/);
  assert.match(hide, /hideSoftInputFromWindow/);
  assert.match(
    activity,
    /BLUR_FOCUSED_FIELD_JS =\n\s+"\(function\(\)\{var a=document\.activeElement;" \+\n\s+"if\(a&&\(a\.tagName==='INPUT'\|\|a\.tagName==='TEXTAREA'\|\|a\.isContentEditable\)\)\{a\.blur\(\);\}\}\)\(\)"/
  );
  assert.doesNotMatch(activity, /\.value\s*=\s*['"]{2}/);
  // Select on the bar (never Hover) ends editing so the next press is delivered.
  assert.match(
    activity,
    /if \(event\.type == PointerEventType\.Select\.id\) \{[\s\S]*?runOnUiThread \{ hideSoftKeyboard\(\) \}/
  );

  // 6. Debug-only routing evidence: ISDK hits on the bar and presses the pages actually received.
  assert.match(
    activity,
    /if \(BuildConfig\.DEBUG && event\.type != PointerEventType\.Move\.id\) \{/
  );
  assert.match(activity, /"controls_pointer type=\$\{event\.type\}/);
  assert.match(activity, /logPanelClicks\(view\)/);
  assert.match(activity, /panel_click '\+name\+' target='/);

  // 7. Exact user-requested targeting copy, identical in the host and the page.
  const requested =
    'Point at the glowing button and select it. When using hand tracking, a tap will also work.';
  assert.ok(logic.includes(`const val TARGETING_LINE = "${requested}"`));
  assert.ok(meetInfieTs.includes(`export const TARGET_LINE = "${requested}";`));
  assert.doesNotMatch(`${logic}\n${meetInfieTs}`, /A controller ray, a pinch, or a tap all work/);
});
