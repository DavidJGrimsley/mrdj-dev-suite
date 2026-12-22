// Quest-specific assembly of the four Blender exports. Only the spatialhost build runs this.
// Keep the original Idle and append detail tracks, never a second copy of Infie's body.
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const { addEffects } = require('./infie-effects.cjs');

function readGlb(file) {
  const data = fs.readFileSync(path.join(__dirname, '../../assets/infie', file));
  const end = 20 + data.readUInt32LE(12);
  const gltf = JSON.parse(data.toString('utf8', 20, end));
  const bin = data.subarray(end + 8);
  const view = (index) => {
    const { byteOffset = 0, byteLength, byteStride } = gltf.bufferViews[index];
    assert(!byteStride);
    return bin.subarray(byteOffset, byteOffset + byteLength);
  };
  const floats = (index) => {
    const a = gltf.accessors[index];
    assert.equal(a.componentType, 5126);
    const bytes = view(a.bufferView);
    return new Float32Array(
      bytes.buffer,
      bytes.byteOffset + (a.byteOffset || 0),
      a.count * { SCALAR: 1, VEC2: 2, VEC3: 3, VEC4: 4 }[a.type]
    );
  };
  return { gltf, bin, view, floats };
}

function bounds(a, values) {
  a.min = [Infinity, Infinity, Infinity];
  a.max = [-Infinity, -Infinity, -Infinity];
  values.forEach((v, i) => {
    a.min[i % 3] = Math.min(v, a.min[i % 3]);
    a.max[i % 3] = Math.max(v, a.max[i % 3]);
  });
}

const smooth = (x) => (x <= 0 ? 0 : x >= 1 ? 1 : x * x * (3 - 2 * x));

function shapeWisps({ gltf, floats }) {
  // Blender's V is 1 at the root. Pull the wide, cut ends into the crossing,
  // attenuating the same vertices in every shape key. Keep the twisting middle.
  for (const node of gltf.nodes.filter((n) => n.name.startsWith('Tail_Wisp_'))) {
    const p = gltf.meshes[node.mesh].primitives[0];
    const uv = floats(p.attributes.TEXCOORD_0);
    const layers = [p.attributes, ...p.targets];
    layers.forEach(({ POSITION }, layer) => {
      const xyz = floats(POSITION);
      for (let i = 0; i < xyz.length / 3; i++) {
        const t = 1 - uv[2 * i + 1];
        const width = 0.14 + 0.86 * smooth(t / 0.41);
        xyz[3 * i] *= width;
        xyz[3 * i + 2] *= width;
        if (layer === 0) {
          xyz[3 * i + 1] = Math.min(0, xyz[3 * i + 1]) - 0.1 * (1 - width) - 0.32 * t ** 3;
        } else {
          xyz[3 * i + 1] *= width;
          // Flow and Drift are phase-shifted in Idle. Add a travelling curl at the tips.
          if (layer >= 2) xyz[3 * i] += 0.19 * t * t * Math.sin(5 * t + layer * 1.57);
        }
      }
      bounds(gltf.accessors[POSITION], xyz);
    });
    // Spend more of the tip and root in the soft ends of Infie_MistOpacity.
    for (let i = 1; i < uv.length; i += 2) uv[i] = smooth(uv[i]);
  }
}

// A separate, smooth opacity field prevents stretched streaks at the attachment.
// RGBA8 with unfiltered scanlines; no external image tools in the Android build.
function opacityTexture(g, addView, name, size, opacity) {
  const { crc32, deflateSync } = require('node:zlib');
  const stride = 1 + 4 * size;
  const pixels = Buffer.alloc(stride * size);
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      const alpha = opacity(x / (size - 1), y / (size - 1));
      pixels.set([255, 255, 255, Math.round(255 * alpha)], y * stride + 1 + x * 4);
    }
  }
  function chunk(type, data) {
    const result = Buffer.alloc(data.length + 12);
    result.writeUInt32BE(data.length);
    result.write(type, 4);
    data.copy(result, 8);
    result.writeUInt32BE(crc32(result.subarray(4, -4)), data.length + 8);
    return result;
  }
  const header = Buffer.alloc(13);
  header.writeUInt32BE(size);
  header.writeUInt32BE(size, 4);
  header.set([8, 6], 8);
  const png = Buffer.concat([
    Buffer.from('89504e470d0a1a0a', 'hex'),
    chunk('IHDR', header),
    chunk('IDAT', deflateSync(pixels)),
    chunk('IEND', Buffer.alloc(0)),
  ]);
  const source = g.images.push({ name, mimeType: 'image/png', bufferView: addView(png) }) - 1;
  return g.textures.push({ source }) - 1;
}

function rimMaterial(g, addView) {
  const material = structuredClone(g.materials.find((m) => m.name === 'GLB_Tail'));
  material.name = 'GLB_Rim';
  material.pbrMetallicRoughness.baseColorTexture.index = opacityTexture(
    g,
    addView,
    'RimOpacity',
    128,
    (x, v) => {
      const u = 2 * x - 1;
      const center = Math.exp(-8 * u * u);
      const falloff = smooth(v * 1.65) * smooth((1 - v) * 5);
      const flow = 1 + 0.12 * Math.sin(19 * u + 6 * v) + 0.1 * Math.cos(33 * u - 9 * v);
      return (0.09 + 0.11 * center) * smooth((1 - Math.abs(u)) * 3) * falloff * flow;
    }
  );
  return g.materials.push(material) - 1;
}

// The lower envelope of the actual core, with its three morph deltas and timing.
// Two curved, intersecting veils hug the underside and feed the moving plumes.
function addRim({ gltf: g, floats }, addView, accessor) {
  const core = g.nodes.findIndex((n) => n.name === 'Infinity_Core');
  const mesh = g.meshes[g.nodes[core].mesh];
  const p = mesh.primitives[0];
  const [base, ...deltas] = [p.attributes, ...p.targets].map((a) => floats(a.POSITION));
  const positions = [],
    uv = [],
    indices = [],
    normals = [];
  const keys = deltas.map(() => []);
  const columns = 72,
    rows = 10;
  for (const side of [-1, 1]) {
    for (let col = 0; col <= columns; col++) {
      const x = 3.86 * (col / columns - 0.5);
      let bottom = -1;
      for (let i = 0; i < base.length; i += 3) {
        if (Math.abs(base[i] - x) < 0.045 && (bottom < 0 || base[i + 1] < base[bottom + 1]))
          bottom = i;
      }
      assert(bottom >= 0);
      const center = Math.exp(-2.6 * x * x);
      for (let row = 0; row <= rows; row++) {
        const v = row / rows;
        const k = positions.length / 3;
        const depth = 0.1 + 0.21 * (1 - Math.abs(x) / 2) + 0.86 * center;
        positions.push(
          x * (1 - 0.24 * v * v),
          base[bottom + 1] + 0.125 - depth * v,
          base[bottom + 2] * (1 - v) + side * 0.11 * Math.sin(Math.PI * v)
        );
        normals.push(0, 0, side);
        uv.push(col / columns, 1 - v);
        deltas.forEach((d, j) =>
          keys[j].push(d[bottom] + v * 0.08 * Math.sin(4 * x + j), d[bottom + 1], d[bottom + 2])
        );
        if (row && col) indices.push(k - rows - 2, k - 1, k, k, k - rows - 1, k - rows - 2);
      }
    }
  }
  // Low-pass the sampled polygon edges, including all animated offsets.
  for (const coords of [positions, ...keys]) {
    const step = (rows + 1) * 3;
    for (let pass = 0; pass < 3; pass++) {
      const prev = coords.slice();
      for (let i = step; i < coords.length - step; i++) {
        const col = Math.floor(i / step) % (columns + 1);
        if (col && col < columns) coords[i] = (prev[i - step] + 2 * prev[i] + prev[i + step]) / 4;
      }
    }
  }
  const rimMesh =
    g.meshes.push({
      name: 'LowerMist',
      weights: mesh.weights,
      primitives: [
        {
          attributes: {
            POSITION: accessor(positions, 'VEC3'),
            NORMAL: accessor(normals, 'VEC3'),
            TEXCOORD_0: accessor(uv, 'VEC2'),
          },
          targets: keys.map((key) => ({ POSITION: accessor(key, 'VEC3') })),
          indices: accessor(indices, 'SCALAR'),
          material: rimMaterial(g, addView),
        },
      ],
    }) - 1;
  const rim = g.nodes.push({ name: 'LowerMist', mesh: rimMesh }) - 1;
  g.nodes.find((n) => n.name === 'Core_Control').children.push(rim);
  const channels = g.animations[0].channels;
  const weights = channels.find((c) => c.target.node === core && c.target.path === 'weights');
  channels.push({ sampler: weights.sampler, target: { node: rim, path: 'weights' } });
}

function appendDetails(g, addView, form) {
  const { gltf: src, view, floats } = readGlb('infie_' + form + '_realtime.glb');
  const clip = g.animations[0],
    idle = src.animations[0];
  const nodes = new Map(),
    meshes = new Map(),
    materials = new Map(),
    accessors = new Map();
  function copyAccessor(id) {
    if (!accessors.has(id)) {
      const a = src.accessors[id];
      assert(!a.sparse && !a.byteOffset);
      accessors.set(id, g.accessors.push({ ...a, bufferView: addView(view(a.bufferView)) }) - 1);
    }
    return accessors.get(id);
  }
  function copyMesh(id) {
    if (!meshes.has(id)) {
      const mesh = src.meshes[id];
      for (const p of mesh.primitives) {
        for (const attrs of [p.attributes, ...(p.targets || [])]) {
          for (const key of Object.keys(attrs)) attrs[key] = copyAccessor(attrs[key]);
        }
        p.indices = copyAccessor(p.indices);
        if (!materials.has(p.material)) {
          const mat = src.materials[p.material];
          assert(!mat.pbrMetallicRoughness.baseColorTexture);
          materials.set(p.material, g.materials.push(mat) - 1);
        }
        p.material = materials.get(p.material);
      }
      meshes.set(id, g.meshes.push(mesh) - 1);
    }
    return meshes.get(id);
  }

  // Compile and Glyph have baked world-space TRS. A mesh child grows around its own
  // origin without scaling that translation or fighting the animated parent scale.
  const roots = g.scenes[0].nodes;
  const closed = [0.00001, 0.00001, 0.00001];
  if (form === 'surge') {
    // Ribbon space is identity relative to Core_Control. Skip duplicate tail, outer
    // shells and alternate filaments to limit animated geometry and alpha overdraw.
    const children = [];
    const gate = g.nodes.push({ name: 'Reveal_surge_0', scale: closed, children }) - 1;
    g.nodes.find((n) => n.name === 'Core_Control').children.push(gate);
    for (const id of src.nodes.find((n) => n.name === 'Surge_Ribbon_Space').children) {
      const node = src.nodes[id];
      if (!/^Surge_(Arc_|Spark_|Plasma_Vein_|Filament_0[1357])/.test(node.name)) continue;
      const next = g.nodes.push({ ...node, mesh: copyMesh(node.mesh) }) - 1;
      children.push(next);
      nodes.set(id, next);
    }
  } else {
    for (const id of src.scenes[0].nodes) {
      const node = src.nodes[id];
      if (!/^(RT_Glyph_|Compile_Cube_)/.test(node.name)) continue;
      const { mesh, ...parent } = node;
      const child =
        g.nodes.push({
          name: 'Reveal_' + form + '_' + nodes.size,
          mesh: copyMesh(mesh),
          scale: closed,
        }) - 1;
      const next = g.nodes.push({ ...parent, children: [child] }) - 1;
      roots.push(next);
      nodes.set(id, next);
    }
  }
  assert.equal(nodes.size, { compile: 64, glyph: 89, surge: 23 }[form]);
  const timeline = clip.samplers[0].input;
  for (const { target, sampler } of idle.channels) {
    if (!nodes.has(target.node)) continue;
    const s = idle.samplers[sampler];
    const data = floats(s.output);
    const n = g.nodes[nodes.get(target.node)];
    const stride = target.path === 'rotation' ? 4 : 3;
    if (target.path !== 'weights' && data.every((v, i) => Math.abs(v - data[i % stride]) < 1e-6)) {
      n[target.path] = Array.from(data.slice(0, stride));
      continue;
    }
    const time = floats(s.input);
    assert.equal(time.at(-1), 6);
    const input =
      time.length === g.accessors[timeline].count &&
      time.every((v, i) => Math.abs(v - i / 30) < 1e-5)
        ? timeline
        : copyAccessor(s.input);
    clip.channels.push({
      target: { node: nodes.get(target.node), path: target.path },
      sampler: clip.samplers.push({ ...s, input, output: copyAccessor(s.output) }) - 1,
    });
  }
}

function buildInfie() {
  const mist = readGlb('infie-mist.glb');
  const { gltf: g, bin } = mist;
  const parts = [bin];
  let size = bin.length;
  function addView(bytes) {
    const id = g.bufferViews.push({ buffer: 0, byteOffset: size, byteLength: bytes.length }) - 1;
    const pad = Buffer.alloc(-bytes.length & 3);
    parts.push(bytes, pad);
    size += bytes.length + pad.length;
    return id;
  }
  function accessor(data, type) {
    const integer = type === 'SCALAR' || type === 'JOINTS';
    const values =
      type === 'JOINTS'
        ? new Uint8Array(data)
        : integer
          ? new Uint16Array(data)
          : new Float32Array(data);
    const a = {
      bufferView: addView(Buffer.from(values.buffer)),
      componentType: type === 'JOINTS' ? 5121 : integer ? 5123 : 5126,
      type: type === 'JOINTS' ? 'VEC4' : type === 'WEIGHTS' ? 'SCALAR' : type,
      count:
        data.length /
        { SCALAR: 1, WEIGHTS: 1, VEC2: 2, VEC3: 3, VEC4: 4, JOINTS: 4, MAT4: 16 }[type],
    };
    if (type === 'VEC3') bounds(a, values);
    return g.accessors.push(a) - 1;
  }
  shapeWisps(mist);
  addRim(mist, addView, accessor);
  for (const form of ['glyph', 'compile', 'surge']) appendDetails(g, addView, form);
  addEffects(mist, accessor, (name, size, opacity) =>
    opacityTexture(g, addView, name, size, opacity)
  );
  g.buffers[0].byteLength = size;
  const json = Buffer.from(JSON.stringify(g));
  const space = Buffer.alloc(-json.length & 3, 32);
  const header = Buffer.alloc(20);
  header.write('glTF');
  header.writeUInt32LE(2, 4);
  header.writeUInt32LE(28 + json.length + space.length + size, 8);
  header.writeUInt32LE(json.length + space.length, 12);
  header.write('JSON', 16);
  const chunk = Buffer.alloc(8);
  chunk.writeUInt32LE(size);
  chunk.write('BIN', 4);
  return Buffer.concat([header, json, space, chunk, ...parts]);
}

module.exports = { buildInfie };
if (require.main === module) fs.writeFileSync(process.argv[2], buildInfie());
