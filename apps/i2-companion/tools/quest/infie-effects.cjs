// Build-time detail geometry. One skinned trail per form, with separate morphing auras.
// The existing six-second Idle supplies the loop's shape keys and all its timing.
const assert = require('node:assert/strict');
const { sin, cos, PI, exp, hypot } = Math;
const TAU = 2 * PI;
const segments = 16;
const binary = '010100110101001';
const length = 2.8;
const palette = {
  Mist: [[0.16, 0.83, 0.76], [0.12, 0.69, 0.66], 0.77],
  Glyph: [[0.34, 0.94, 0.82], [0.28, 0.88, 0.76], 0.48],
  Surge: [[0.47, 0.93, 1], [0.46, 0.94, 1], 0.56],
  Compile: [[0.13, 0.92, 0.85], [0.12, 0.84, 0.8], 0.51],
};

// Four horizontal bands: diffuse light, a fine thread, a spark and a soft star.
function light(u, v) {
  const band = Math.min(3, Math.floor(v * 4));
  const y = v * 8 - 2 * band - 1;
  const x = 2 * u - 1;
  const r = x * x + y * y;
  if (band === 0) {
    const eddy = 0.76 + 0.12 * cos(TAU * 9 * u + 8 * y) + 0.08 * sin(TAU * 17 * u - 5 * y);
    return 0.65 * eddy * exp(-5 * y * y) * (1 - y * y);
  }
  if (band === 1) return (0.62 * exp(-34 * y * y) + 0.16 * exp(-5 * y * y)) * (1 - y * y);
  const rays = exp(-80 * Math.min(x * x, y * y) - 4 * r);
  return Math.min(1, 0.88 * exp(-36 * r) + 0.32 * exp(-5 * r) + (band === 3 ? 0.7 * rays : 0));
}

// Fine folds within the pearl veils. The texture supplies density only.
// The moving surface and its changing silhouette come from the 3D poses.
function vapour(u, v) {
  if (v >= 0.25) return light(u, v);
  const y = 8 * v - 1;
  const x = TAU * u;
  const curl =
    0.22 * sin(x * 2 + 2.6 * y) + 0.12 * sin(5 * x - 4 * y) + 0.045 * cos(13 * x + 7 * y);
  const fold = y + curl;
  const fringe = exp(-110 * (fold - 0.22 * sin(x - y)) ** 2);
  const density =
    0.3 +
    0.09 * cos(7 * x + 12 * fold) +
    0.08 * sin(14 * x - 9 * fold) +
    0.05 * cos(29 * x + 8 * y);
  return (1 - y * y) * (density * exp(-4 * fold * fold) + 0.36 * fringe);
}

// The animation exports ten unique vertices around each of the 193 UV rings.
// Average them in each shape key so the halo hugs the moving tube in 3D.
function centerline({ gltf: g, floats }) {
  const core = g.nodes.findIndex((n) => n.name === 'Infinity_Core');
  const mesh = g.meshes[g.nodes[core].mesh];
  const p = mesh.primitives[0];
  const uv = floats(p.attributes.TEXCOORD_0);
  const rings = Array.from({ length: 193 }, () => []);
  for (let i = 0; i < uv.length; i += 2)
    if (uv[i + 1] < 1) rings[Math.round(uv[i] * 192)].push(i / 2);
  assert(rings.every((r) => r.length === 10));
  const frames = [p.attributes, ...p.targets].map((a) => {
    const data = floats(a.POSITION);
    return rings.map((r) =>
      [0, 1, 2].map((axis) => r.reduce((sum, i) => sum + data[i * 3 + axis], 0) / r.length)
    );
  });
  const channel = g.animations[0].channels.find(
    (c) => c.target.node === core && c.target.path === 'weights'
  );
  return { frames, sampler: channel.sampler, weights: mesh.weights };
}

function smokeSkin({ gltf: g, floats }, accessor) {
  const parent = g.nodes.findIndex((n) => n.name === 'Tail_Control');
  const control = g.nodes[parent];
  const roots = g.scenes[0].nodes;
  const joints = Array.from(
    { length: segments + 1 },
    (_, i) => g.nodes.push({ name: 'Smoke_' + i }) - 1
  );
  for (let i = 0; i < binary.length; i++) joints.push(g.nodes.push({ name: 'Bit_' + i }) - 1);
  // Joints are siblings. Their bind transforms are identity in the animated tail frame.
  // Using absolute offsets avoids accumulating rotation and scale down a joint chain.
  const bind = joints.flatMap(() => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]);
  g.skins = [
    { name: 'Smoke', joints, skeleton: parent, inverseBindMatrices: accessor(bind, 'MAT4') },
  ];
  function attach(node, positions, digits = []) {
    const ids = [],
      weights = [];
    for (let i = 1; i < positions.length; i += 3) {
      const t = Math.min(segments, Math.max(0, (-positions[i] * segments) / length));
      const a = Math.min(segments - 1, Math.floor(t));
      const mix = t - a;
      ids.push(mix === 1 ? 0 : a, mix === 0 ? 0 : a + 1, 0, 0);
      weights.push(1 - mix, mix, 0, 0);
    }
    for (const { first, end, joint } of digits) {
      for (let i = first * 4; i < end * 4; i += 4) {
        ids[i] = joint;
        ids[i + 1] = 0;
        weights[i] = 1;
        weights[i + 1] = 0;
      }
    }
    const attrs = g.meshes[g.nodes[node].mesh].primitives[0].attributes;
    attrs.JOINTS_0 = accessor(ids, 'JOINTS');
    attrs.WEIGHTS_0 = accessor(weights, 'VEC4');
    g.nodes[node].skin = 0;
    roots.push(node);
  }
  assert.equal(control.children.length, 5);
  for (const id of control.children) {
    assert(g.nodes[id].name.startsWith('Tail_Wisp_'));
    attach(id, floats(g.meshes[g.nodes[id].mesh].primitives[0].attributes.POSITION));
  }
  control.children = joints.slice();
  return attach;
}

// Batch every stroke and fleck into the same indexed mesh. Each halo vertex
// remembers its source ring; each tail vertex is bound by its height instead.
function geometry() {
  const positions = [],
    uv = [],
    indices = [],
    rings = [],
    colors = [];
  function point([x, y, z], u, v, band, ring, fade = 1) {
    colors.push(1, 1, 1, fade);
    positions.push(x, y, z);
    uv.push(u, (band + v) / 4);
    rings.push(ring);
  }
  function join() {
    const k = rings.length - 1;
    indices.push(k - 3, k, k - 2, k, k - 3, k - 1);
  }
  function strip(points, band, halo = false) {
    for (const half of halo ? [-1, 1] : [0])
      for (const [i, { p, width, ring, fade = 1 }] of points.entries()) {
        const a = points[Math.max(i - 1, 0)].p,
          b = points[Math.min(i + 1, points.length - 1)].p;
        const dx = points[i].axis?.[1] ?? b[0] - a[0],
          dy = points[i].axis ? -points[i].axis[0] : b[1] - a[1],
          d = hypot(dx, dy) || 1;
        for (const sign of halo ? [0, half] : [-1, 1]) {
          // Only extend the halo on the outside of each loop. Blend at the crossing.
          const outside = Math.max(
            0,
            Math.min(1, 0.5 - (sign * (dy * (p[0] - Math.tanh(5 * p[0])) - dx * p[1])) / d)
          );
          const reach = halo ? 0.31 + (width - 0.31) * outside : width;
          point(
            [p[0] - (sign * reach * dy) / d, p[1] + (sign * reach * dx) / d, p[2]],
            band === 1 ? 0.5 : i / (points.length - 1),
            (sign + 1) / 2,
            band,
            ring,
            fade
          );
        }
        if (i) join();
      }
  }
  function mote([x, y, z], size, band, ring) {
    for (const u of [0, 1])
      for (const v of [0, 1])
        point([x + (u - 0.5) * size, y + (v - 0.5) * size, z], u, v, band, ring);
    join();
  }
  function line(a, b, width, ring) {
    strip(
      [
        { p: a, width, ring },
        { p: b, width, ring },
      ],
      1
    );
  }
  function emit(g, accessor, name, material, core) {
    const attributes = {
      POSITION: accessor(positions, 'VEC3'),
      NORMAL: accessor(
        rings.flatMap(() => [0, 0, 1]),
        'VEC3'
      ),
      TEXCOORD_0: accessor(uv, 'VEC2'),
    };

    if (colors.some((c) => c < 1)) attributes.COLOR_0 = accessor(colors, 'VEC4');
    const primitive = { attributes, material, indices: accessor(indices, 'SCALAR') };
    const mesh = { name, primitives: [primitive] };
    if (core) {
      mesh.weights = core.weights;
      primitive.targets = core.frames.slice(1).map((key) => ({
        POSITION: accessor(
          rings.flatMap((r) => key[r]),
          'VEC3'
        ),
      }));
    }
    const id = g.nodes.push({ name, mesh: g.meshes.push(mesh) - 1 }) - 1;
    if (core) {
      g.nodes.find((n) => n.name === 'Core_Control').children.push(id);
      g.animations[0].channels.push({
        sampler: core.sampler,
        target: { node: id, path: 'weights' },
      });
    }
    return id;
  }
  return { positions, strip, mote, line, emit, digits: [] };
}

// Model the vapour in the local frame of the loop. Each bank rolls out
// across the surface, lifting off in depth before it curls back into the rim.
function mistPose(centers, phase, pearl) {
  const geo = geometry();
  for (const side of [0, 96]) {
    const turn = phase + side * 0.037;
    function drift(r, out, along, lift) {
      const k = side + Math.floor(r),
        f = r % 1;
      const [x, y, z] = centers[k].map((v, i) => v + (centers[k + 1][i] - v) * f);
      const dx = x - Math.sign(x);
      const d = hypot(dx, y) || 1;
      return [x + (out * dx - along * y) / d, y + (out * y + along * dx) / d, z + lift];
    }
    // Use the underlying loop normal for the width. Differentiating the
    // drifting crest would flip the strip at each tight curl.
    function radial(r) {
      const [x, y] = drift(r, 0, 0, 0);
      return [x - Math.sign(x), y];
    }
    // Smooth the arch with cubic B-spline weights so tight turns round off
    // instead of forming points where the loop curves most sharply.
    function soften(path) {
      return path.map(({ p, ...rest }, i) => {
        const span = Math.min(i, path.length - 1 - i, 5);
        if (!span) return path[i];
        const a = path[i - span].p,
          b = path[i + span].p;
        return { ...rest, p: p.map((v, j) => (a[j] + 4 * v + b[j]) / 6) };
      });
    }
    if (!pearl) {
      // A broad translucent foundation follows the swell without filling the eyes.
      geo.strip(
        Array.from({ length: 91 }, (_, i) => {
          const r = 3 + i,
            roll = r * 0.32 - turn;
          return {
            axis: radial(r),
            p: drift(r, 0.135 + 0.048 * sin(roll), 0, -0.075 + 0.066 * cos(roll)),
            width: 0.47 + 0.075 * sin(roll + 0.4),
            fade: 0.7 * sin((PI * i) / 90) ** 0.55,
          };
        }),
        0
      );
    }
    for (let j = 0; j < 7; j++) {
      const start = 5 + j * 11;
      const seed = turn + j * 2.39;
      const arch = soften(
        Array.from({ length: 29 }, (_, i) => {
          const t = i / 28,
            r = start + t * 18;
          const a = PI * t,
            crest = sin(a);
          const roll = turn - r * 0.28 + j * 0.7;
          const cloud = crest * (0.16 + 0.12 * cos(seed) + 0.05 * sin(2 * a + seed));
          const out = 0.13 + cloud + 0.15 * sin(roll) + 0.032 * cos(4 * a - seed);
          const ring = r + 1.8 * cos(roll) + 0.65 * crest * sin(2 * a + seed);
          const lift = 0.06 + 0.18 * cos(roll) + 0.08 * sin(3 * a + seed);
          return {
            axis: radial(ring),
            p: drift(ring, out, 0, lift),
            width: (pearl ? 0.174 : 0.27) * crest * (1 + 0.28 * cos(roll)),
            fade: crest * (pearl ? 0.71 : 0.49),
          };
        })
      );
      geo.strip(arch, 0);
      if (pearl) {
        geo.strip(
          arch.map(({ p, width, fade, axis }) => ({
            p,
            axis,
            width: width * 0.15,
            fade: fade * 0.75,
          })),
          1
        );
      }
    }
    // Plumes shed from the rim. Their spines double back towards the loop,
    // with the return stroke in front of the crest rather than flat against it.
    for (let j = 0; j < 5; j++) {
      const r = 14 + j * 17;
      const spin = turn + j * 2.17;
      const bank = Array.from({ length: 37 }, (_, i) => {
        const t = i / 36,
          pulse = sin(PI * t);
        const angle = TAU * t + spin;
        const lift = (0.235 + 0.115 * cos(spin)) * pulse;
        const out = 0.14 + lift + 0.074 * pulse * sin(angle);
        const ring = r + 18 * (t - 0.5) + 0.55 * pulse * cos(angle) + 3.2 * sin(spin);
        const height = 0.07 + 0.19 * pulse * cos(angle) + 0.14 * t;
        return {
          axis: radial(ring),
          p: drift(ring, out, 0, height),
          width: (pearl ? 0.21 : 0.36) * pulse,
          fade: (pearl ? 0.66 : 0.52) * pulse,
        };
      });
      geo.strip(soften(bank), 0);
    }
    if (pearl)
      for (let i = 0; i < 86; i++) {
        const r = 8 + ((i * 37) % 81),
          spin = turn + 2.39996 * i;
        const size = (i % 11 === 0 ? 0.17 : 0.048 + 0.03 * cos(i * 17)) * (0.75 + 0.69 * sin(spin));
        geo.mote(
          drift(
            r,
            0.302 + 0.23 * sin(spin) + 0.07 * sin(i * 19),
            0.225 * cos(spin),
            0.105 + 0.155 * cos(spin + i)
          ),
          size,
          i % 11 === 0 ? 3 : 2
        );
      }
  }
  return geo;
}

// Four independently sculpted 3D poses per bank, blended periodically in Idle.
// The sampled motion includes the original loop deformation at each quarter.
function emitMist(mist, accessor, core, material, pearl) {
  const { gltf: g, floats } = mist;
  const clip = g.animations[0];
  const { input, output } = clip.samplers[core.sampler];
  const time = floats(input),
    keys = floats(output);
  const poses = Array.from({ length: 4 }, (_, i) => {
    const row = Math.round((i * (time.length - 1)) / 4) * core.weights.length;
    const centers = core.frames[0].map((p, r) =>
      p.map((v, axis) =>
        core.frames.slice(1).reduce((x, delta, j) => x + delta[r][axis] * keys[row + j], v)
      )
    );
    return mistPose(centers, (TAU * i) / 4 + (pearl ? 0.47 : 0), pearl);
  });
  const weights = Array.from(time).flatMap((t) => {
    const values = poses.map((_, j) => (1 + cos(TAU * (t / 6 - j / 4))) ** 2);
    const sum = values.reduce((a, b) => a + b);
    return values.map((x) => x / sum);
  });
  const node = poses[0].emit(g, accessor, pearl ? 'Mist_Pearl' : 'Mist_Aura', material);
  const mesh = g.meshes[g.nodes[node].mesh];
  // Pose zero is the base, so only the other three deltas need storage.
  const tracks = weights.filter((_, i) => i % 4 !== 0);
  mesh.weights = tracks.slice(0, 3);
  mesh.primitives[0].targets = poses.slice(1).map((p) => ({
    POSITION: accessor(
      p.positions.map((x, i) => x - poses[0].positions[i]),
      'VEC3'
    ),
  }));
  g.nodes.find((n) => n.name === 'Core_Control').children.push(node);
  const sampler =
    clip.samplers.push({ input, output: accessor(tracks, 'WEIGHTS'), interpolation: 'LINEAR' }) - 1;
  clip.channels.push({ sampler, target: { node, path: 'weights' } });
}

function halo(style, core, width) {
  const geo = geometry();
  const centers = core.frames[0];
  // Offset outward from each lobe, keeping the openings and both eyes clear.
  function around(ring, distance, z) {
    const [x, y, depth] = centers[ring];
    const dx = x - Math.sign(x),
      size = hypot(dx, y) || 1;
    return [x + (distance * dx) / size, y + (distance * y) / size, depth + z];
  }
  geo.strip(
    centers.map(([x, y, z], ring) => ({
      p: [x, y, z - 0.07],
      ring,
      width: width * (1 + 0.09 * sin((TAU * ring) / 16) + 0.06 * cos((TAU * ring) / 24)),
    })),
    0,
    true
  );
  for (const side of [0, 96]) {
    // Broken contours: fog curling over the upper rim, etched arcs or light trails.
    for (const start of [12, 35, 60]) {
      const count = style === 'Glyph' ? 14 : 21;
      const path = Array.from({ length: count }, (_, i) => {
        const ring = side + start + i;
        const a = i / (count - 1);
        const crest = sin(PI * a);
        const offset = 0.26 + 0.04 * sin(a * TAU);
        return {
          ring,
          p: around(ring, offset, 0.05),
          width: crest * 0.043,
        };
      });
      if (style !== 'Compile') geo.strip(path, 1);
      if (style === 'Surge') geo.mote(path[10].p, 0.19, 3, path[10].ring);
    }
    for (let i = 0; i < 18; i++) {
      const ring = side + 10 + ((i * 17) % 76);
      const p = around(ring, 0.18 + 0.17 * (0.5 + 0.5 * cos(19 * ring)), 0.06);
      if (style === 'Compile') {
        const [x, y, z] = p;
        const sign = Math.sign(x);
        geo.line(
          p,
          [x + sign * (0.05 + 0.085 * (1 + sin(i * 23))), y, z],
          i % 4 === 0 ? 0.038 : 0.014,
          ring
        );
      } else {
        geo.mote(
          p,
          i % 5 === 0 ? 0.195 : 0.065 + 0.05 * (1 + sin(i * 7)) * 0.5,
          i % 5 === 0 ? 3 : 2,
          ring
        );
      }
    }
  }
  return geo;
}

function trail(style) {
  const geo = geometry();
  function at(t, phase = 0) {
    const radius = (0.14 + 0.24 * sin(t * PI)) * (1 - 0.62 * t);
    return [radius * sin(9 * t + phase), -0.17 - 2.48 * t, 0.15 + radius * cos(9 * t + phase)];
  }
  // The light dissipates well before the last joint. Avoid a hard terminal cap.
  if (style !== 'Compile')
    for (const phase of [0, PI]) {
      geo.strip(
        Array.from({ length: 49 }, (_, i) => {
          const t = i / 48;
          const p = at(t, phase);
          p[0] *= 0.6;
          const fade = Math.min(1, t * 6, (1 - t) * 3.3);
          return {
            p,
            fade,
            width: (style === 'Mist' ? 0.64 : 0.4) * Math.pow(sin(PI * t), 0.62) * (1 - 0.5 * t),
          };
        }),
        0
      );
    }
  if (style === 'Mist') {
    for (const phase of [1, 4, 6]) {
      geo.strip(
        Array.from({ length: 41 }, (_, i) => {
          const t = i / 40;
          return {
            p: at(t, phase),
            fade: Math.min(1, (1 - t) * 4),
            width: 0.058 * sin(PI * t) ** 2,
          };
        }),
        1
      );
    }
    for (let i = 0; i < 26; i++)
      geo.mote(at(0.08 + 0.031 * i, i * 7.3), i % 6 ? 0.065 : 0.15, i % 6 ? 2 : 3);
  } else if (style === 'Surge') {
    for (const phase of [0, PI]) {
      const points = Array.from({ length: 11 }, (_, i) => {
        const t = i / 10;
        const p = at(t, phase);
        p[0] += 0.11 * sin(51 * t + phase) * sin(t * PI);
        if (i > 0 && i < 10) geo.mote(p, i % 3 ? 0.14 : 0.26, i % 3 ? 2 : 3);
        return { p, fade: Math.min(1, (1 - t) * 5), width: 0.039 * sin(PI * t) };
      });
      geo.strip(points, 1);
    }
  } else if (style === 'Glyph') {
    for (let i = 0; i < 10; i++) {
      const [x, y, z] = at(0.14 + i * 0.074, (i % 2) * PI);
      const r = 0.04 + 0.018 * cos(i * 13);
      const sides = i % 2 ? 4 : 6;
      geo.strip(
        Array.from({ length: sides + 1 }, (_, j) => ({
          p: [x + r * sin((TAU * j) / sides), y + r * cos((TAU * j) / sides), z + 0.12],
          width: 0.018,
        })),
        1
      );
      if (i % 3 === 0) geo.mote([x, y, z + 0.12], 0.064, 2);
    }
  } else {
    // Keep the loop of each zero and the flag and foot of each one rigid.
    // The host moves each digit's joint along the live smoke centerline.
    for (const [i, bit] of Array.from(binary).entries()) {
      const first = geo.positions.length / 3;
      if (bit === '0') {
        geo.strip(
          Array.from({ length: 21 }, (_, k) => {
            const angle = (TAU * k) / 20;
            return { p: [0.052 * sin(angle), 0.083 * cos(angle), 0], width: 0.054 };
          }),
          1
        );
      } else {
        geo.line([-0.039, 0.049, 0], [0.006, 0.084, 0], 0.041);
        geo.line([0.006, 0.084, 0], [0.006, -0.082, 0], 0.041);
        geo.line([-0.033, -0.082, 0], [0.044, -0.082, 0], 0.038);
      }
      geo.digits.push({ first, end: geo.positions.length / 3, joint: segments + 1 + i });
    }
  }
  return geo;
}

function addEffects(mist, accessor, texture) {
  const g = mist.gltf;
  const attach = smokeSkin(mist, accessor);
  const index = texture('InfieLight', 256, light);
  // Avoid averaging neighbouring atlas bands or bringing opacity back into
  // the narrow tip of a wisp when it becomes smaller than a pixel.
  const sampler =
    g.samplers.push({ magFilter: 9729, minFilter: 9729, wrapS: 33071, wrapT: 33071 }) - 1;
  g.textures[index].sampler = sampler;
  const tail = g.materials.find((m) => m.name === 'GLB_Tail').pbrMetallicRoughness.baseColorTexture;
  g.textures[tail.index].sampler = sampler;
  const core = centerline(mist);
  for (const [style, [rgb, emissiveFactor, width]] of Object.entries(palette)) {
    // Default to Mist before shader uniforms are available; the host then blends
    // the four detail opacities using the same weights as the original reveals.
    const material =
      g.materials.push({
        name: 'FX_' + style,
        doubleSided: true,
        alphaMode: 'BLEND',
        emissiveFactor,
        pbrMetallicRoughness: {
          baseColorFactor: [...rgb, style === 'Mist' ? 1 : 0],
          baseColorTexture: { index },
          metallicFactor: 0,
          roughnessFactor: 1,
        },
      }) - 1;
    if (style === 'Mist') {
      const pearl = structuredClone(g.materials[material]);
      pearl.name = 'FX_Mist_Pearl';
      const haze = texture('InfieVapour', 512, vapour);
      g.textures[haze].sampler = sampler;
      pearl.pbrMetallicRoughness.baseColorTexture.index = haze;
      pearl.emissiveFactor = [0.3, 0.86, 1];
      pearl.pbrMetallicRoughness.baseColorFactor = [0.34, 0.95, 1, 1];
      emitMist(mist, accessor, core, material, false);
      emitMist(mist, accessor, core, g.materials.push(pearl) - 1, true);
    } else halo(style, core, width).emit(g, accessor, style + '_Aura', material, core);
    // Quest selects storage buffers by material. A skinned trail and a
    // morphing halo must never share a renderer pipeline.
    const smoke = structuredClone(g.materials[material]);
    smoke.name += '_Smoke';
    if (style === 'Compile') {
      smoke.pbrMetallicRoughness.baseColorFactor = [0.27, 0.96, 1, 0];
      smoke.emissiveFactor = [0.22, 0.91, 1];
    }
    const tailMaterial = g.materials.push(smoke) - 1;
    const plume = trail(style);
    attach(plume.emit(g, accessor, style + '_Trail', tailMaterial), plume.positions, plume.digits);
  }
}
module.exports = { addEffects };
