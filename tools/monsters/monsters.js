// Pip and his four hunters, sculpted. Sizes are blocks; every shape is ours. index.html draws what scene() returns.
import {Clay, V, mat, rand, spline} from './sculpt.js';
export const S2 = [1, -1];
const M = {
  hide: mat('#2c2829', {fur: .16, bump: .46, rough: .62}), dark: mat('#1b1818', {fur: .3, bump: .44, rough: .6}), pelt: mat('#221e1f', {fur: .8, bump: .1, rough: .8}), scar: mat('#8b7468', {bump: .4, rough: .6}),
  bone: mat('#8f8068', {bump: .3, rough: .55}), stain: mat('#4b372a', {bump: .3, rough: .5}), oldbone: mat('#8e8269', {bump: .35, rough: .6}), flesh: mat('#661512', {rough: .3, bump: .2}), deep: mat('#2a0608', {rough: .3}), gum: mat('#5a1518', {rough: .25}),
  tooth: mat('#dccca4', {rough: .3}), claw: mat('#15121a', {rough: .25}), quill: mat('#16131a', {rough: .45}), quillTip: mat('#6d5f52', {rough: .4}),
  iron: mat('#6a4630', {metal: .85, rough: .55, bump: .3}), dullIron: mat('#4a3a33', {metal: .8, rough: .6, bump: .25}), brass: mat('#c79a45', {metal: .9, rough: .3}),
  stone: mat('#5b574f', {bump: .85, rough: .9}), moss: mat('#2b351a', {fur: .5, bump: .3, rough: .95}), teal: mat('#1fd8c8', {glow: .42, rough: .4}), dimTeal: mat('#167f78', {glow: .14, rough: .4}), violet: mat('#b455ff', {glow: .55}), red: mat('#ff3a22', {glow: .3, rough: .3})};

/** A paw with claws: at the wrist's end, pointing along dir. */
function paw(b, at, dir, s, r, m, {toes = 4, claw = .55, spread = 26, cm = M.claw, k = .1} = {}) {
  const a = Math.atan2(dir[2], dir[0]) * 180 / Math.PI; b.at(at, {yaw: a}, () => {
    b.lump([-r * .2, r * .75, 0], [r * .9, r * .6, 0], r, r * .85, m, {k: .15});
    for (let i = 0; i < toes; i++) { const q = (i - (toes - 1) / 2) * spread * Math.PI / 180, c = [Math.cos(q), 0, Math.sin(q)], p0 = [r * .7 * c[0], r * .55, r * 1.1 * c[2]], p1 = V.add(p0, [c[0] * r * .95, r * .16, c[2] * r * .8]), p2 = V.add(p1, [c[0] * r * .55, -r * .2, c[2] * r * .5]);
      b.tube([p0, p1, p2], [r * .5, r * .43, r * .36], m, {k, n: 3}); b.spike(V.add(p2, [c[0] * r * .1, r * .02, c[2] * r * .1]), [c[0], .22, c[2]], claw, r * .27, cm, {curl: .55, n: 4, k: .02}); }
    b.spike([-r * .5, r * .8, -s * r * .7], [-.2, -.6, -s * .5], claw * .6, r * .2, cm, {curl: .3});
  });
}
const quills = (b, pts, from, to, rows, rnd, {len = [.5, .9], r = .06, back = .9, up = .6, wide = 60, off = .8, m = M.quill} = {}) => { for (let i = 0; i < rows; i++) { const t = from + (to - from) * (i + rnd()) / rows, p = spline(pts, t), q = spline(pts, Math.min(t + .02, 1)), f = V.norm(V.sub(q, p)), a = (rnd() * 2 - 1) * wide * Math.PI / 180, u = [0, Math.cos(a), Math.sin(a)], w = off instanceof Function ? off(t) : off;
  const L = len[0] + (len[1] - len[0]) * rnd() * (1 - Math.abs(a) * .3); b.spike(V.add(p, V.mul(u, w * .82)), V.add(V.mul(f, -back), V.mul(u, up)), L, r * (.7 + .6 * rnd()), m, {bend: V.norm([-.7, -.5, u[2] * .4]), curl: .3, n: 3, k: .05}); } };

/** Pip: the first of them, with every sense. */
export function pip(b, o = {}) {
  const {jaw = 34, yaw = 0, pitch = -6, eye = 0, horn = 1, nose = 1, step = .35, sit = false, breath = 0} = o, rnd = rand(7), H = M.hide, spine = [[-3.6, 2.95, 0], [-2.5, 3.5, 0], [-1.2, 3.7, 0], [.2, 4.35, 0], [1.35, 5.0, 0], [2.4, 4.55, 0]];
  const body = () => {
  // the body: deep chest, high shoulders, a low back
  b.tube([[-3, 2.95, 0], [-2, 3, 0], [-.8, 3, 0], [.5, 3.1, 0], [1.7, 3.3, 0]], [.6, .72, .84, 1.22, 1.16], H, {flat: .82, n: 12, k: .25});
  b.lump([.35, 4.05, 0], [1.5, 4.25, 0], .62, .8, H, {k: .4, flat: .82});
  b.tube([[1.4, 3.8, 0], [2.45, 3.75, 0], [3.5, 3.35, 0]], [1.12, .92, .74], H, {k: .4, flat: .86});
  for (const s of S2) {
    const f = s > 0 ? step : -step;
    b.lump([1.35, 4.05, .7 * s], [1.75, 2.85, 1.02 * s],   .6, .56, H, {k: .1}); b.lump([2.35, 3.1, .42 * s], [1.6, 2.35, .7 * s], .55, .4, H, {k: .25});
    b.lump([-2.35, 3.15, .55 * s], [-1.75, 2.3, .84 * s], .74, .55, H, {k: .1}); b.lump([-1.5, 3.0, .6 * s], [-.4, 2.6, .75 * s], .5, .35, H, {k: .3});
    for (let i = 0; i < 6; i++) { const x = .75 - i * .42; b.tube([[x + .12, 3.95 - i * .06, .55 * s], [x, 3.25, (1.12 - i * .035) * s], [x - .25, 2.45 + i * .06, (.82 - i * .03) * s]], [.1, .12, .07], H, {k: .07, n: 6}); }
    if (!sit) {
    // front leg
    const e = [1.0 + f * .7, 2.05, 1.18 * s], w = [1.75 + f, .85, 1.24 * s], p = [1.9 + f, 0, 1.26 * s];
    b.tube([[1.75, 2.95, 1.0 * s], e, w, V.add(p, [0, .3, 0])], [.6, .47, .3, .36], H, {k: .16, n: 12}); b.lump(V.add(e, [.05, .05, 0]), V.mix(e, w, .55), .42, .3, H, {k: .06}); b.lump(V.add(e, [-.32, .12, 0]), V.add(e, [-.1, -.1, 0]), .16, .24, H, {k: .12});
    paw(b, p, [1, 0, .06 * s], s, .42, M.dark, {claw: .72}); for (let i = 0; i < 7; i++) b.spike(V.add(V.mix(e, w, i / 8), [-.3, .05, (rnd() - .5) * .3]), [-.8, -.35, (rnd() - .5) * .5], .3 + rnd() * .3, .06, M.quill, {curl: .4});
    // hind leg
    const g = -f, k = [-1.45 + g * .6, 1.95, 1.0 * s], h = [-2.65 + g, 1.1, 1.0 * s], q = [-2.45 + g, 0, 1.02 * s];
    b.tube([[-2.3, 3, .72 * s], k, h, V.add(q, [0, .28, 0])], [.8, .5, .24, .3], H, {k: .18, n: 12}); b.lump(V.mix(k, h, .15), V.mix(k, h, .6), .38, .24, H, {k: .12}); paw(b, q, [1, 0, .1 * s], s, .36, M.dark, {claw: .55});
    }
  }
  const tail = sit ? [[-3.0, 2.9, 0], [-3.9, 2.2, .3], [-4.2, 1.6, 1.1], [-3.9, 1.3, 2.2], [-3.2, 1.4, 3.0]] : [[-3.2, 3.1, 0], [-4.4, 2.7, .15], [-5.6, 1.75, .5], [-6.7, 1.45, 1.1], [-7.6, 1.8, 1.7]]; b.tube(tail, [.62, .42, .3, .2, .1], M.dark, {k: .3, n: 14}); quills(b, [...tail].reverse(), .05, .95, 34, rnd, {len: [.3, .6], off: .28, wide: 75});
  // the back of the movement hunter: old plates, gone green
  for (let i = 0; i < 11; i++) { const t = .06 + i * .083, p = spline(spine, t), w = .52 + .3 * Math.sin(t * 3.1); for (const s of S2) for (let j = 0; j < 2; j++) { const a = (.28 + j * .62) * s, r = (t > .6 ? 1.06 : .86) + j * .1, c = [p[0] + (rnd() - .5) * .12, p[1] - .72 + Math.cos(a) * r, Math.sin(a) * r * 1.02], out = [-.15, Math.cos(a), Math.sin(a)];
    b.tube([V.add(c, [.22, -.06, 0]), V.add(c, [-.1, .06, 0]), V.add(V.add(c, [-.52, .1, 0]), V.mul(out, .2))], [.3 * w + .13, .27 * w + .1, .04], rnd() < .36 ? M.moss : M.stone, {flat: .36, w: out, k: .03, n: 4}); } }
  quills(b, spine, .02, .98, 46, rnd, {len: [.4, .8], off: .12, wide: 34, up: .9, back: .7, r: .07});
  // the mane, and the iron that was put on him when he was small
  const nk = [[1.2, 3.95, 0], [2.4, 3.8, 0], [3.5, 3.35, 0]]; quills(b, nk, .0, .46, 130, rnd, {len: [.9, 1.7], off: 1.08, wide: 165, r: .11, up: .3}); quills(b, nk, .1, .5, 30, rnd, {len: [1.0, 1.6], off: 1.1, wide: 120, r: .07, up: .45, m: M.quillTip}); quills(b, nk, .68, 1, 64, rnd, {len: [.5, .95], off: .84, wide: 150, r: .07, up: .4});
  const cx = V.norm([1, -.3, 0]), cc = [2.7, 3.68, 0]; b.ring(cc, cx, .98, .11, M.iron, {tall: 2.1, k: .02}); for (let i = 0; i < 10; i++) { const a = i * .628 + .2; b.ball([cc[0] + Math.cos(a) * .3, cc[1] + Math.cos(a) * 1.05, Math.sin(a) * 1.09], .085, M.dullIron, {k: .02}); }
  for (let i = 0; i < 5; i++) b.ring([2.45 + i * .03, 2.55 - i * .2, .12 + i * .03], i % 2 ? [1, 0, 0] : [0, .1, 1], .1, .034, M.dullIron, {k: .005});
  b.slab([2.62, 2.46, .34], [.95, .1, -.1], [0, 1, 0], [.028, .17, .26], .02, M.brass, {k: .005}); b.ring([2.58, 2.68, .32], [0, .1, 1], .08, .025, M.dullIron, {k: .005});
  b.at([3.45, 3.3, 0], {yaw, pitch, s: 1.2}, () => pipHead(b, {jaw, eye, horn, nose, rnd}));
  };
  if (!sit) { body(); return; }
  b.at([-2.1, 1.25, 0], {pitch: 33}, () => b.at([2.3, -2.55, 0], {}, body));
  for (const s of S2) { const e = [.75, 2.35, 1.12 * s], w = [1.2, 1.0, 1.02 * s], p = [1.3, 0, 1.0 * s]; b.tube([[.75, 3.75, .95 * s], e, w, V.add(p, [0, .3, 0])], [.62, .46, .31, .36], H, {k: .16, n: 12}); b.lump(V.add(e, [.05, .05, 0]), V.mix(e, w, .55), .42, .3, H, {k: .06}); paw(b, p, [1, 0, .08 * s], s, .42, M.dark, {claw: .6});
    const k = [-.55, 1.75, 1.45 * s], h = [-1.95, .42, 1.4 * s], q = [-.75, 0, 1.5 * s]; b.tube([[-2.2, 1.55, .75 * s], k, h, V.add(q, [-.2, .26, 0])], [.95, .56, .28, .3], H, {k: .16, n: 14}); b.lump([-2.0, 1.5, .8 * s], [-.9, 1.6, 1.25 * s], .85, .6, H, {k: .12}); paw(b, q, [1, 0, .15 * s], s, .36, M.dark, {claw: .5}); }
}
function pipHead(b, {jaw, eye, horn, nose, rnd}) {
  const B = M.bone, H = M.hide;
  b.lump([-.1, .22, 0], [.75, .2, 0], .62, .5, H, {k: .25}); b.lump([.35, .3, 0], [1.0, .22, 0], .5, .43, B, {k: .1});
  b.tube([[.8, .16, 0], [1.4, .12, 0], [2.02, 0, 0]], [.46, .4, .33], B, {k: .12, flat: .88}); b.lump([.5, .62, 0], [1.75, .4, 0], .13, .09, B, {k: .16}); // skull, muzzle, crest
  for (const s of S2) {
    b.tube([[.15, .5, .34 * s], [.7, .57, .42 * s], [1.2, .36, .33 * s]], [.17, .19, .1], B, {k: .07}); b.tube([[-.1, -.12, .52 * s], [.6, -.1, .56 * s], [1.3, -.08, .37 * s]], [.16, .14, .1], B, {k: .09}); b.lump([.05, .02, .42 * s], [.3, -.42, .46 * s], .32, .24, H, {k: .14});
    b.cut([.93, .24, .45 * s], [1.02, .22, .52 * s], .17, .15, M.deep, {k: .07});  // the eyes they put out
    for (let i = 0; i < 3; i++) b.tube([[1.0 + i * .13, .5 - i * .04, .3 * s], [1.02 + i * .16, .2, .5 * s], [1.0 + i * .2, -.02, .5 * s]], [.012, .02, .012], M.scar, {k: .02});
    for (let i = 0; i < 9; i++) b.spike([.62 + i * .125, -.2 + .012 * i, (.4 - i * .012) * s], [.05, -1, .12 * s], .2 + (i % 3) * .05, .055, M.tooth, {curl: .05, n: 2});
    b.spike([1.78, -.14, .27 * s], [.16, -1, .16 * s], .95, .115, M.tooth, {bend: [-1, 0, 0], curl: .24, n: 5}); b.spike([1.95, -.16, .12 * s], [.1, -1, 0], .3, .06, M.tooth, {n: 2});
    b.paint([.6, -.2, .42 * s], [1.7, -.16, .3 * s], .05, .05, M.stain, {k: .16}); b.paint([.9, .2, .5 * s], [1.0, .2, .5 * s], .2, .2, M.stain, {k: .3});
    // the hearing hunter's horns, ribbed inside; the left one broken long ago
    const whole = s > 0, hp = [[-.1, .52, .4 * s], [-.45, 1.0, .82 * s], [-.55, 1.6, 1.12 * s], [-.25, 2.2, 1.25 * s], [.2, 2.65, 1.12 * s]].slice(0, whole ? 5 : 3); b.tube(hp, whole ? [.2, .2, .17, .12, .04] : [.2, .19, .15], M.quill, {k: .07, n: whole ? 16 : 8, flat: .7, w: V.norm([0, .4, s])});
    for (let i = 1; i < (whole ? 11 : 5); i++) { const p = spline(hp, i / (whole ? 11 : 5.5)); b.spike(p, [.75, .25, -.35 * s], .52 - i * .025, .05, horn > .5 ? M.teal : M.dimTeal, {curl: .15, bend: [0, 1, 0], n: 2}); }
    if (!whole) for (let i = 0; i < 4; i++) b.spike(hp[2], [(rnd() - .5) * .8, 1, (rnd() - .5) * .8 - .3], .22, .06, M.oldbone, {n: 2});
  }
  // an iron band riveted across the sockets
  { const N = 18, at = i => { const a = i / N * 6.2832, c = Math.cos(a), q = Math.sin(a); return [[.86 + c * .1, .2 + c * (c > 0 ? .47 : .5), q * .62], V.norm([0, c * .62, q * .5])]; }, strap = []; for (let i = 0; i < N; i++) { const [p, n] = at(i), [q] = at(i + 1); strap.push(b.cone(p, q, .175, .175, M.iron, {flat: .3, w: n})); }
    b.group(eye ? strap.filter((_, i) => i < 2 || i > 6) : strap, {k: .012, kin: .02}); if (eye) { b.ball([.98, .22, .43], .2, mat('#b04cff', {glow: .22 + .2 * eye}), {k: .01}); b.slab([1.0, .22, .615], V.norm([1, 0, .1]), [0, 1, 0], [.03, .16, .03], .02, mat('#050208', {rough: .1}), {k: .003}); b.tube([[.7, .5, .5], [1.0, .5, .55], [1.3, .34, .42]], [.05, .09, .03], M.scar, {k: .05}); b.tube([[.74, -.02, .58], [1.0, -.06, .58], [1.26, .06, .46]], [.04, .07, .03], M.scar, {k: .05}); } for (let i = 0; i < N; i += 2) { if (eye && i > 1 && i < 7) continue; const [p, n] = at(i + .5); b.ball(V.add(p, V.mul(n, .055)), .05, M.dullIron, {k: .008}); } }
  // the blood hunter's nose: the muzzle has split and folds open
  b.cut([1.98, .16, .09], [2.42, .14, .13], .12 + .04 * nose, .15 + .05 * nose, M.flesh, {k: .05}); b.cut([1.98, .16, -.09], [2.42, .14, -.13], .12 + .04 * nose, .15 + .05 * nose, M.flesh, {k: .05});
  b.paint([2.0, .15, 0], [2.4, .1, 0], .16, .2, M.stain, {k: .2});
  for (const s of S2) for (let i = 0; i < 4; i++) { const x = 1.22 + i * .2, w = .035 + .03 * nose; b.cut([x + .05, .3, (.3 - i * .012) * s], [x - .06, .02, (.41 - i * .015) * s], w * .6, w, i % 2 ? M.flesh : mat('#8f1c14', {rough: .22, glow: .14 * nose}), {k: .035}); }
  // mouth and lower jaw
  b.cut([.55, -.26, 0], [1.9, -.24, 0], .2, .17, M.deep, {k: .08, flat: 1.4}); b.lump([-.1, -.35, 0], [.35, -.42, 0], .3, .22, M.gum, {k: .15});
  b.at([.12, -.28, 0], {pitch: -jaw}, () => {
    for (const s of S2) { b.tube([[0, -.02, .44 * s], [.8, -.12, .38 * s], [1.72, .0, .17 * s]], [.2, .17, .13], B, {k: .06}); b.lump([0, 0, .42 * s], [.45, -.06, .44 * s], .24, .18, H, {k: .12});
      for (let i = 0; i < 9; i++) b.spike([.5 + i * .13, .02 + .004 * i, (.37 - i * .018) * s], [.02, 1, .1 * s], .17 + ((i + 1) % 3) * .05, .05, M.tooth, {n: 2});
      b.spike([1.66, .06, .2 * s], [.3, 1, .4 * s], .72, .1, M.tooth, {bend: [-1, .2, 0], curl: .22, n: 5}); b.spike([1.1, -.05, .36 * s], [.35, .75, 1 * s], .6, .085, M.oldbone, {bend: [0, 1, 0], curl: .45, n: 4}); }
    b.lump([.4, -.14, 0], [1.6, -.06, 0], .24, .15, M.gum, {k: .08, flat: 1.3}); b.tube([[.2, .02, 0], [.8, .08, .02], [1.3, .08, .05], [1.75, .2, .1]], [.2, .18, .15, .07], M.flesh, {k: .03, flat: 1.25});
    for (let i = 0; i < 16; i++) b.spike([.3 + rnd() * 1.1, -.24, (rnd() - .5) * .6], [-.6, -1, (rnd() - .5) * .5], .25 + rnd() * .35, .045, M.quill, {curl: .3, bend: [-1, 0, 0], n: 2, k: .03});
  });
}


/** Hark, who hears: a sabre-tooth from before the dinosaurs, with no eyes and the Warden's horns. */
export function hark(b, o = {}) {
  const {jaw = 46, yaw = 0, pitch = 2, lit = 1} = o, rnd = rand(11), H = mat('#17282d', {bump: .42, fur: .12, rough: .5}), D = mat('#0c171a', {bump: .4, rough: .5}), B = mat('#9a9078', {bump: .28, rough: .5}), G = mat('#1fd8c8', {glow: .2 + .3 * lit, rough: .4});
  b.tube([[-2.2, 1.7, 0], [-1.4, 1.72, 0], [-.5, 1.62, 0], [.5, 1.62, 0], [1.15, 1.62, 0]], [.32, .38, .42, .66, .56], H, {flat: .78, n: 12, k: .15}); b.tube([[.9, 1.85, 0], [1.5, 1.8, 0], [2.05, 1.62, 0]], [.52, .42, .36], H, {k: .15, flat: .85});
  for (const s of S2) { const f = .42 * s;
    b.lump([.45, 2.2, .24 * s], [.95, 1.55, .5 * s], .26, .36, H, {k: .07}); b.lump([-1.75, 1.75, .26 * s], [-1.3, 1.25, .42 * s], .42, .32, H, {k: .06});
    for (let i = 0; i < 6; i++) { const x = .72 - i * .235, q = 1 - i * .07; b.tube([[x, 2.05 - i * .03, .3 * s * q], [x - .04, 1.62, .58 * s * q], [x - .12, 1.18 + i * .03, .36 * s * q]], [.05, .062, .04], D, {k: .03, n: 6}); if (i < 5) b.tube([[x - .12, 1.92, .4 * s * q], [x - .15, 1.6, .53 * s * q], [x - .2, 1.3, .4 * s * q]], [.02, .05, .02], G, {k: .02, n: 5}); }
    const e = [.45 + f * .6, 1.05, .62 * s], w = [.95 + f, .42, .66 * s], p = [1.02 + f, 0, .67 * s]; b.tube([[.95, 1.45, .52 * s], e, w, V.add(p, [0, .16, 0])], [.32, .24, .14, .17], H, {k: .06, n: 10}); b.lump(V.add(e, [.04, 0, 0]), V.mix(e, w, .5), .2, .14, H, {k: .05}); b.spike(V.add(e, [-.05, .02, 0]), [-1, .3, 0], .42, .08, D, {n: 3, curl: .2, bend: [0, 1, 0]}); paw(b, p, [1, 0, .05 * s], s, .21, D, {claw: .46, k: .05});
    const g = -f, k = [-1.05 + g * .5, .98, .48 * s], h = [-1.85 + g, .62, .48 * s], q = [-1.7 + g, 0, .5 * s]; b.tube([[-1.7, 1.65, .32 * s], k, h, V.add(q, [0, .15, 0])], [.4, .24, .11, .14], H, {k: .06, n: 10}); paw(b, q, [1, 0, .1 * s], s, .18, D, {claw: .34, k: .05}); }
  b.tube([[-2.1, 1.75, 0], [-3, 1.75, .1], [-3.9, 1.35, .35], [-4.7, 1.5, .8]], [.28, .16, .1, .03], D, {k: .12, n: 12});
  const sp = [[-2.3, 1.95, 0], [-1.2, 2.05, 0], [0, 2.1, 0], [.8, 2.25, 0], [1.6, 2.15, 0]]; for (let i = 0; i < 17; i++) { const p = spline(sp, i / 16); b.spike([p[0], p[1] - .06, 0], [-.75, 1, 0], .2 + .3 * Math.sin(i / 16 * 3) , .07, D, {n: 3, curl: .25, bend: [-1, 0, 0]}); }
  b.at([2.05, 1.62, 0], {yaw, pitch}, () => {
    b.tube([[-.1, .1, 0], [.4, .2, 0], [.95, .08, 0], [1.3, -.02, 0]], [.36, .36, .25, .17], B, {k: .07, flat: .85}); b.lump([.0, .32, 0], [.75, .3, 0], .1, .06, B, {k: .1}); // a skull with no place for an eye
    for (const s of S2) { b.tube([[-.05, -.1, .32 * s], [.4, -.06, .33 * s], [.95, -.08, .2 * s]], [.12, .09, .06], B, {k: .05}); b.cut([1.36, .06, .07 * s], [1.46, .04, .09 * s], .04, .05, M.deep, {k: .02});
      b.spike([1.12, -.1, .15 * s], [.1, -1, .14 * s], .82, .075, M.tooth, {bend: [-1, 0, 0], curl: .26, n: 5}); for (let i = 0; i < 7; i++) b.spike([.42 + i * .09, -.13, (.27 - i * .012) * s], [0, -1, .1 * s], .12 + (i % 2) * .04, .032, M.tooth, {n: 2}); b.spike([1.28, -.12, .06 * s], [.1, -1, 0], .16, .03, M.tooth, {n: 2});
      for (const [pts, k, m] of [[[[-.1, .3, .22 * s], [-.4, .75, .6 * s], [-.5, 1.3, .95 * s], [-.2, 1.85, 1.1 * s], [.3, 2.2, .98 * s]], 1, 11], [[[-.15, .1, .3 * s], [-.5, .25, .8 * s], [-.75, .5, 1.3 * s], [-.65, .95, 1.65 * s]], .75, 8]]) { b.tube(pts, [.13 * k, .13 * k, .11 * k, .08 * k, .02], D, {k: .05, n: 14, flat: .7, w: V.norm([0, .4, s])}); for (let i = 1; i < m; i++) b.spike(spline(pts, i / m), [.8, .25, -.35 * s], (.42 - i * .02) * k, .036, G, {n: 2, curl: .12, bend: [0, 1, 0]}); } }
    for (let i = 0; i < 5; i++) b.ring([-.05 - i * .16, -.3 - i * .02, 0], V.norm([1, .55, 0]), .27, .035, i % 2 ? D : G, {k: .03, tall: 1.4}); // the throat it calls with
    b.cut([.35, -.17, 0], [1.2, -.15, 0], .12, .1, M.deep, {k: .04, flat: 1.4});
    b.at([.0, -.16, 0], {pitch: -jaw}, () => { for (const s of S2) { b.tube([[0, 0, .28 * s], [.5, -.06, .23 * s], [1.12, .02, .1 * s]], [.12, .095, .07], B, {k: .04}); for (let i = 0; i < 7; i++) b.spike([.42 + i * .08, .03, (.23 - i * .014) * s], [0, 1, .1 * s], .11 + (i % 2) * .04, .03, M.tooth, {n: 2}); b.spike([1.08, .05, .1 * s], [.2, 1, .25 * s], .34, .05, M.tooth, {n: 3, curl: .2, bend: [-1, 0, 0]}); } b.tube([[.1, .02, 0], [.6, .05, 0], [1.05, .1, .04]], [.12, .1, .04], M.flesh, {k: .02, flat: 1.25}); b.lump([.2, -.06, 0], [1, -.02, 0], .13, .08, M.gum, {k: .05}); });
  });
}
/** Mire, who feels you move: a land crocodile with a boar's tusks, so still that the forest has grown on it. */
export function mire(b, o = {}) {
  const {jaw = 32, yaw = 0, pitch = 8, hair = 1} = o, rnd = rand(23), H = mat('#2f3024', {bump: .92, rough: .6}), D = mat('#1c1d17', {bump: .85, rough: .6}), P = mat('#4b4a3d', {bump: .8, rough: .8}), U = mat('#6b6350', {bump: .75, rough: .6}), wood = mat('#3b3026', {bump: .4, rough: .9}), up = {w: [0, 1, 0], flat: .78};
  b.tube([[-3, 1.35, 0], [-1.6, 1.5, 0], [0, 1.55, 0], [1.4, 1.5, 0], [2.4, 1.5, 0]], [.75, 1.05, 1.2, .98, .72], H, {n: 12, k: .2, ...up}); b.tube([[-2.8, 1.35, 0], [-4.4, 1.05, .1], [-6, .6, .55], [-7.6, .4, 1.5]], [.78, .52, .32, .08], H, {n: 14, k: .25}); b.lump([-2, .95, 0], [1.8, .95, 0], .62, .6, U, {k: .3, flat: 1.3});
  for (const s of S2) { for (const [x, d, r] of [[1.55, .35 * s, .5], [-2.25, -.4 * s, .55]]) { const e = [x - .25 + d * .5, 1.25, 1.75 * s], w = [x + .1 + d, .5, 1.95 * s], p = [x + .2 + d, 0, 2.0 * s]; b.tube([[x, 1.45, .85 * s], e, w, V.add(p, [0, .22, 0])], [r, r * .82, r * .56, r * .5], H, {k: .14, n: 10}); paw(b, p, [1, 0, .35 * s], s, .3, D, {claw: .5, toes: 5, spread: 24}); }
    for (let i = 0; i < 26; i++) { const t = i / 25, x = 2.3 - t * 6.4; b.spike([x, 1.35 - t * .25, (1.12 - Math.abs(t - .35) * .75) * s], [-.15 + rnd() * .1, .35 + .5 * hair * rnd(), 1 * s], (.5 + .5 * rnd()) * (.5 + .5 * hair), .038, mat('#b8ad8c', {rough: .5}), {n: 2, curl: .12 * (1 - hair), k: .01}); } }
  // plates in rows, moss, and what took root in them
  for (let i = 0; i < 19; i++) for (let j = -2; j <= 2; j++) { const t = i / 18, x = 2.5 - t * 9.2, body = x > -3, a = j * (body ? .42 : .5), R = body ? 1.0 - Math.abs(x + .2) * .08 : .62 + (x + 3) * .11, y = body ? 1.5 : 1.35 + (x + 3) * .2, z = body ? 0 : Math.pow(-(x + 3) / 4.6, 2) * 1.45; if (R < .12) continue; if (Math.abs(j) === 2 && !body) continue;
    const u = [0, Math.cos(a), Math.sin(a)], c = [x + (j % 2 ? .22 : 0), y + u[1] * R * (body ? .92 : 1), z + u[2] * R * 1.3], L = (j === 0 ? .26 : .34) * (body ? 1 : .8); b.tube([V.add(c, [.22, -.05, 0]), V.add(c, [-.05, .05, 0]), V.add(V.add(c, [-.34, .02, 0]), V.mul(u, L))], [.24, .22, .035], rnd() < .3 ? M.moss : P, {flat: .5, w: [0, -u[2], u[1]], k: .04, n: 4}); }
  for (const [x, z, h, l] of [[-.6, .25, 1.7, .5], [-1.6, -.45, 1.2, -.3], [.7, -.35, .9, .3]]) { const top = [x + l * .4, 2.35 + h, z - l * .4]; b.tube([[x, 2.3, z], [x + .1 * l, 2.4 + h * .5, z + .15 * l], top], [.09, .06, .02], wood, {n: 6, k: .06}); for (let i = 0; i < 5; i++) b.spike(V.mix([x, 2.4, z], top, .35 + i * .13), [rnd() - .5, .6, rnd() - .5], .3 + rnd() * .4, .03, wood, {n: 3, curl: .2, bend: [0, 1, 0], k: .02}); }
  for (let i = 0; i < 16; i++) { const x = 1.8 - rnd() * 4.6, z = (rnd() - .5) * 1.6; b.lump([x, 2.38 - z * z * .5, z], [x - .35, 2.36 - z * z * .5, z + .1], .13, .1, M.moss, {k: .1}); }
  b.at([2.5, 1.5, 0], {yaw, pitch}, () => {
    b.tube([[-.2, .12, 0], [.6, .2, 0], [1.5, .06, 0], [2.6, .06, 0], [3.05, .12, 0]], [.66, .58, .4, .33, .3], H, {n: 14, k: .15, w: [0, 1, 0], flat: .72}); b.lump([.2, .45, 0], [1.4, .28, 0], .16, .08, P, {k: .12});
    for (const s of S2) { b.lump([.25, .42, .36 * s], [.75, .4, .34 * s], .17, .15, P, {k: .06}); b.lump([-.1, -.12, .52 * s], [.35, -.1, .5 * s], .34, .26, H, {k: .12}); b.cut([3.2, .3, .11 * s], [3.28, .36, .12 * s], .05, .06, M.deep, {k: .03});
      for (let i = 0; i < 13; i++) b.ball([.9 + i * .17, .0 + (i % 2) * .09, (.46 - i * .012) * s], .032, mat('#b9ab86', {glow: .05 * hair}), {k: .012}); // it feels the air with these
      for (let i = 0; i < 15; i++) b.spike([.75 + i * .15, -.14, (.42 - i * .011) * s], [0, -1, .15 * s], .16 + (i % 3) * .07, .045, M.tooth, {n: 2});
      b.spike([2.55, -.05, .3 * s], [.1, -1, .55 * s], .78, .1, M.tooth, {n: 5, curl: .3, bend: [-.2, .3, .4 * s]}); b.spike([1.75, -.05, .38 * s], [0, -1, .6 * s], .6, .09, M.tooth, {n: 4, curl: .3, bend: [-.2, .3, .4 * s]}); }
    b.cut([.4, -.22, 0], [2.7, -.2, 0], .2, .16, M.deep, {k: .06, flat: 1.5}); b.lump([-.2, -.3, 0], [.4, -.36, 0], .34, .24, M.gum, {k: .12});
    b.at([.0, -.24, 0], {pitch: -jaw}, () => { for (const s of S2) { b.tube([[-.1, 0, .46 * s], [1.2, -.08, .36 * s], [2.75, .0, .17 * s]], [.25, .2, .16], H, {k: .06}); for (let i = 0; i < 15; i++) b.spike([.65 + i * .14, .08, (.38 - i * .013) * s], [0, 1, .12 * s], .15 + ((i + 1) % 3) * .06, .042, M.tooth, {n: 2}); b.spike([2.35, .02, .25 * s], [.15, 1, .75 * s], .85, .1, M.tooth, {n: 5, curl: .3, bend: [-.3, .6, -.3 * s]}); for (let i = 0; i < 10; i++) b.ball([.8 + i * .19, -.08, (.5 - i * .025) * s], .03, mat('#b9ab86'), {k: .012}); } b.lump([.3, -.1, 0], [2.6, -.04, 0], .24, .13, U, {k: .08, flat: 1.5}); b.lump([.4, .02, 0], [2.0, .05, 0], .2, .12, M.flesh, {k: .04, flat: 1.5}); });
  });
}
/** Gaunt, who smells blood: a giant short-faced bear that has starved for a thousand years. It rears up to find you. */
export function gaunt(b, o = {}) {
  const {jaw = 44, yaw = 0, pitch = -22, nose = 1} = o, rnd = rand(31), H = mat('#4a403b', {bump: .42, fur: .18, rough: .55}), D = mat('#1f1a19', {bump: .3, fur: .6, rough: .7}), B = mat('#8b7d67', {bump: .3, rough: .5}), bl = mat('#3f0b0a', {rough: .18, bump: .3}), R = mat('#8f150d', {rough: .2, glow: .08 + .2 * nose});
  const sp = [[-1.0, 1.95, 0], [-1.05, 2.55, 0], [-.7, 3.35, 0], [.05, 4.1, 0], [.9, 4.4, 0]]; b.tube([[-.75, 1.9, 0], [-.72, 2.4, 0], [-.35, 3.1, 0], [.25, 3.7, 0]], [.4, .22, .56, .58], H, {n: 12, k: .1, flat: .8}); b.lump([-.35, 3.7, 0], [.45, 4.1, 0], .42, .4, H, {k: .2, flat: .85});
  b.tube([[.3, 3.95, 0], [.95, 4.05, 0], [1.55, 3.85, 0]], [.46, .34, .3], H, {k: .12, flat: .85});
  for (let i = 0; i < 19; i++) { const p = spline(sp, i / 18), q = spline(sp, Math.min(1, i / 18 + .03)), f = V.norm(V.sub(q, p)), n = [-f[1], f[0], 0]; b.spike(V.add(p, V.mul(n, -.08)), V.add(n, V.mul(f, -.5)), .34, .1, B, {n: 3, k: .05}); }
  for (const s of S2) {
    for (let i = 0; i < 9; i++) { const t = i / 8, y = 3.72 - t * 1.2, x = .12 - t * .55, w = .56 - Math.abs(t - .3) * .2; b.tube([[x - .52, y + .3, .16 * s], [x - .12, y + .14, w * s], [x + .4 - t * .12, y - .18, (w - .14) * s], [x + .58 - t * .32, y - .36, .08 * s]], [.05, .066, .06, .035], H, {k: .02, n: 9}); }
    b.lump([-.95, 1.98, .2 * s], [-.6, 1.85, .34 * s], .2, .22, B, {k: .07});
    const f = .34 * s; b.lump([-.15, 4.02, .4 * s], [.3, 3.62, .66 * s], .27, .27, H, {k: .06}); b.lump([-.5, 3.9, .24 * s], [-.55, 3.2, .4 * s], .13, .1, H, {k: .05});
    const e = [-.05 + f, 2.55, 1.12 * s], w = [1.15 + f * 1.4, 1.75 + .5 * (s > 0), 1.0 * s], p = [1.42 + f * 1.4, 1.42 + .55 * (s > 0), .98 * s]; b.tube([[.25, 3.65, .68 * s], e, w, p], [.25, .15, .1, .17], H, {k: .05, n: 14}); b.lump(V.mix(e, w, .05), V.mix(e, w, .4), .17, .1, H, {k: .04}); b.spike(e, [-1, .1, .1 * s], .3, .08, B, {k: .03});
    b.paint(V.mix(e, w, .75), p, .12, .3, bl, {k: .25}); for (let i = 0; i < 12; i++) b.spike(V.mix(e, w, i / 14), [-.45, -1, (rnd() - .5) * .5], .3 + rnd() * .5, .045, D, {n: 3, curl: .2});
    for (let i = 0; i < 5; i++) { const q = (i - 2) * .3, d = V.norm([.75 + .1 * i, -.75, q]), k0 = V.add(p, [.08, -.05, q * .4]), k1 = V.add(k0, V.mul(d, .26)); b.tube([p, k0, k1], [.13, .095, .07], D, {k: .04, n: 4}); b.spike(k1, V.add(d, [.1, .15, 0]), .72, .062, M.claw, {n: 5, curl: .4, bend: [-.7, -.6, 0]}); }
    const g = -f * 1.4, k = [.05 + g, 1.3, .58 * s], h = [-.95 + g, .72, .5 * s], q = [-.7 + g, 0, .56 * s]; b.tube([[-.75, 1.9, .3 * s], k, h, V.add(q, [0, .17, 0])], [.32, .19, .095, .15], H, {k: .05, n: 12}); b.lump(V.mix(k, h, .1), V.mix(k, h, .45), .15, .08, H, {k: .04}); paw(b, q, [1, 0, .14 * s], s, .25, D, {claw: .42, k: .05}); for (let i = 0; i < 8; i++) b.spike(V.mix(k, h, i / 8), [-.7, -.6, (rnd() - .5) * .5], .25 + rnd() * .3, .04, D, {n: 2});
  }
  const back = [[-1.0, 2.0, 0], [-1.05, 2.7, 0], [-.7, 3.5, 0], [.05, 4.15, 0], [1.2, 4.25, 0]]; quills(b, back, .3, .98, 150, rnd, {len: [.5, 1.15], off: .16, wide: 105, r: .055, up: .3, back: .9, m: D});
  b.at([1.5, 3.88, 0], {yaw, pitch}, () => {
    b.tube([[-.1, .08, 0], [.35, .17, 0], [.85, .06, 0], [1.2, -.02, 0]], [.38, .36, .28, .22], B, {k: .05, flat: .86}); b.lump([-.1, .42, 0], [.55, .42, 0], .09, .06, B, {k: .08});
    for (const s of S2) { b.tube([[-.1, -.1, .33 * s], [.4, -.05, .37 * s], [1.0, -.1, .22 * s]], [.12, .11, .07], B, {k: .035}); b.lump([.3, .25, .27 * s], [.5, .22, .27 * s], .1, .1, H, {k: .05}); b.lump([-.05, .05, .32 * s], [.1, -.3, .32 * s], .18, .14, H, {k: .06});
      b.cut([1.12, .1, .08 * s], [1.46, .06, .11 * s], .095 + .03 * nose, .12 + .04 * nose, bl, {k: .035}); for (let i = 0; i < 7; i++) { const x = .3 + i * .125; b.cut([x + .04, .31 - i * .022, (.25 - i * .008) * s], [x - .04, .0, (.36 - i * .017) * s], .012 + .014 * nose, .022 + .022 * nose, R, {k: .02}); }
      b.spike([1.2, -.16, .14 * s], [.1, -1, .14 * s], .55, .068, M.tooth, {n: 5, curl: .22, bend: [-1, 0, 0]}); for (let i = 0; i < 9; i++) b.spike([.42 + i * .085, -.14, (.28 - i * .013) * s], [0, -1, .1 * s], .11 + (i % 2) * .06, .034, M.tooth, {n: 2}); b.spike([1.34, -.15, .05 * s], [.15, -1, 0], .18, .034, M.tooth, {n: 2}); }
    b.cut([.35, -.2, 0], [1.3, -.18, 0], .13, .11, M.deep, {k: .04, flat: 1.4}); b.paint([.95, -.12, 0], [1.4, -.1, 0], .2, .24, bl, {k: .3});
    b.at([-.02, -.2, 0], {pitch: -jaw}, () => { for (const s of S2) { b.tube([[0, 0, .3 * s], [.55, -.06, .25 * s], [1.2, .03, .11 * s]], [.13, .1, .08], B, {k: .035}); b.spike([1.13, .06, .12 * s], [.2, 1, .25 * s], .44, .058, M.tooth, {n: 4, curl: .2, bend: [-1, 0, 0]}); for (let i = 0; i < 9; i++) b.spike([.4 + i * .08, .04, (.25 - i * .015) * s], [0, 1, .1 * s], .1 + ((i + 1) % 2) * .05, .03, M.tooth, {n: 2}); }
      b.tube([[.1, .02, 0], [.6, .07, 0], [1.2, .06, .05], [1.5, -.15, .1], [1.55, -.5, .12]], [.13, .12, .09, .06, .015], M.flesh, {k: .02, flat: 1.2, n: 10}); b.lump([.15, -.06, 0], [1.05, -.02, 0], .14, .1, M.gum, {k: .05}); b.paint([.8, -.05, 0], [1.2, 0, 0], .16, .2, bl, {k: .3}); for (let i = 0; i < 9; i++) b.spike([.5 + rnd() * .65, -.08, (rnd() - .5) * .35], [0, -1, 0], .2 + rnd() * .5, .018, bl, {n: 2, k: .02}); for (let i = 0; i < 14; i++) b.spike([.1 + rnd() * .7, -.12, (rnd() - .5) * .5], [-.4, -1, (rnd() - .5) * .4], .25 + rnd() * .3, .035, D, {n: 2, k: .03}); });
  });
}
/** Kite, who sees: the biggest thing that ever flew, tall as a giraffe on the ground. The only one with eyes, and they are not its own any more. */
export function kite(b, o = {}) {
  const {jaw = 24, yaw = 0, pitch = -20, eye = 1, open = 1} = o, rnd = rand(41), H = mat('#3a3f49', {bump: .4, fur: .3, rough: .7}), D = mat('#1c1e25', {bump: .35, fur: .5, rough: .7}), B = mat('#857a66', {bump: .3, rough: .45}), W = mat('#331a1a', {rough: .6}), E = mat('#b04cff', {glow: .3 + .35 * eye}), pupil = mat('#050208', {rough: .1});
  b.tube([[-1.1, 2.25, 0], [-.4, 2.55, 0], [.4, 3.05, 0]], [.34, .5, .6], H, {n: 9, k: .12, flat: .9}); const nk = [[.4, 3.2, 0], [1.05, 3.75, 0], [1.35, 4.5, 0], [1.75, 5.1, 0], [2.3, 5.2, 0]]; b.tube(nk, [.5, .38, .31, .29, .28], H, {n: 14, k: .12, flat: .85}); quills(b, nk, .0, .85, 80, rnd, {len: [.35, .75], off: .22, wide: 100, r: .045, m: D}); b.tube([[-1.1, 2.25, 0], [-1.8, 2.05, 0], [-2.3, 2.1, 0]], [.28, .14, .04], D, {k: .1});
  for (const s of S2) {
    const f = .3 * s, k = [-.15 + f, 1.55, .55 * s], h = [-.95 + f, .85, .5 * s], q = [-.75 + f, 0, .55 * s]; b.tube([[-.75, 2.4, .28 * s], k, h, V.add(q, [0, .15, 0])], [.32, .2, .11, .13], H, {k: .07, n: 12}); paw(b, q, [1, 0, .15 * s], s, .2, D, {claw: .46, k: .05});
    const sh = [.35, 3.15, .5 * s], z = open - 1, el = [-.35 - .1 * z, 4.05 + .5 * z, (1.75 + .15 * z) * s], wr = [.75 + .3 * z, 5.3 + 1.1 * z, (2.75 + .45 * z) * s], w1 = [-.6 + .5 * z, 6.4 + 1.9 * z, (4.4 + 1.0 * z) * s], w2 = [-2.2 + .5 * z, 5.8 + 2.2 * z, (6.0 + 1.3 * z) * s], tip = [-3.6 + .4 * z, 4.5 + 2.4 * z, (7.1 + 1.4 * z) * s]; b.tube([sh, el, wr], [.3, .2, .16], H, {n: 8, k: .08}); b.lump(V.mix(sh, el, .15), V.mix(sh, el, .7), .3, .18, H, {k: .08}); b.tube([wr, w1, w2, tip], [.15, .1, .07, .02], D, {n: 14, k: .05});
    for (let i = 0; i < 3; i++) { const d = V.norm([1, .25 - i * .4, (.1 + i * .2) * s]); b.tube([wr, V.add(wr, V.mul(d, .35))], [.09, .06], D, {n: 2, k: .04}); b.spike(V.add(wr, V.mul(d, .33)), d, .42, .055, M.claw, {n: 4, curl: .5}); }
    // the skin of the wing, pulled in between its lines
    const lead = [], trail = [], N = 18, edge = [[-1.0, 2.2, .35 * s], [-1.5, 1.7, 1.3 * s], [-2.4, 2.35 + .5 * z, 2.9 * s], [-3.0 + .2 * z, 3.15 + 1.3 * z, (4.7 + .7 * z) * s], tip], front = [[.2, 3.1, .5 * s], el, wr, w1, w2, tip]; for (let i = 0; i <= N; i++) { const t = i / N; lead.push(spline(front, t)); const e = spline(edge, t); trail.push(V.add(e, [.28 * Math.abs(Math.sin(t * 9.4)), 0, 0])); }
    const mid = lead.map((p, i) => V.add(V.mix(p, trail[i], .5), [-.12, -.28 * Math.sin(i / N * 3.14), 0])); b.sheet(lead, mid, .045, W, {k: .06}); b.sheet(mid, trail, .038, W, {k: .04});
    b.sheet([[1.0, 3.7, .2 * s], [.95, 4.0, .9 * s], [.85, 4.6, 1.9 * s], wr], [sh, V.mix(sh, el, .4), V.mix(sh, el, .8), V.mix(el, wr, .5)], .04, W, {k: .05}); for (let i = 2; i < N; i += 2) b.tube([lead[i], mid[i], trail[i]], [.075, .06, .045], D, {n: 6, k: .05});
  }
  b.at([2.25, 5.2, 0], {yaw, pitch}, () => {
    b.tube([[-.1, .02, 0], [.4, .06, 0], [1.1, -.02, 0], [2.0, -.05, 0], [2.6, -.2, 0]], [.34, .33, .2, .12, .03], B, {n: 14, k: .06, flat: .8}); b.tube([[.7, .22, 0], [.1, .5, 0], [-.7, .95, 0], [-1.5, 1.15, 0]], [.08, .16, .15, .03], B, {n: 10, k: .08, flat: .4});
    for (const s of S2) { b.tube([[-.1, .28, .2 * s], [.35, .32, .27 * s], [.75, .16, .2 * s]], [.08, .1, .05], H, {k: .04}); b.cut([.38, .12, .32 * s], [.42, .12, .36 * s], .17, .17, M.deep, {k: .03}); b.ball([.4, .12, .25 * s], .155, E, {k: .008}); b.slab([.46, .12, .385 * s], [1, 0, 0], [0, 1, 0], [.018, .1, .03], .012, pupil, {k: .004});
      for (let i = 0; i < 4; i++) { const c = [.02 - i * .27, .32 + i * .16, (.21 - i * .025) * s], r = .075 - i * .012; b.ball(c, r * 1.35, H, {k: .03}); b.ball(V.add(c, [.03, 0, .045 * s]), r, E, {k: .006}); }
      for (let i = 0; i < 12; i++) b.spike([.85 + i * .12, -.1 - i * .006, (.13 - i * .006) * s], [.1, -1, .1 * s], .09 + (i % 2) * .04, .024, M.tooth, {n: 2}); }
    b.spike([2.45, -.17, 0], [.7, -.8, 0], .32, .05, M.claw, {n: 3, curl: .3}); b.at([.1, -.16, 0], {pitch: -jaw}, () => { b.tube([[0, 0, 0], [1.0, -.05, 0], [2.3, .02, 0]], [.2, .13, .03], B, {n: 9, k: .03, flat: .85}); for (const s of S2) for (let i = 0; i < 11; i++) b.spike([.75 + i * .12, .05, (.09 - i * .004) * s], [.1, 1, .1 * s], .08 + (i % 2) * .04, .022, M.tooth, {n: 2}); b.tube([[.2, .06, 0], [1.0, .08, 0], [1.6, .16, 0]], [.1, .07, .01], M.flesh, {n: 6, k: .02}); }); b.lump([-.05, -.2, 0], [.25, -.24, 0], .18, .12, M.gum, {k: .06});
  });
}
// ---- the picture around them
const box = (c, h, m, o = {}) => ({c, h, m, ...o});
/** a player, 1.8 blocks tall, looking along -x, with a torch */
export function player([x, y, z], {torch = true} = {}) {
  const st = mat('#6f7f86'), dk = mat('#2c3338'), skin = mat('#b07a58'), hair = mat('#33221a'), out = [box([x, y + 1.575, z], [.25, .25, .25], skin), box([x + .03, y + 1.68, z], [.262, .16, .262], hair), box([x, y + 1.0, z], [.14, .36, .26], st), box([x - .06, y + .34, z + .13], [.13, .34, .125], dk), box([x + .1, y + .34, z - .13], [.13, .34, .125], dk), box([x, y + 1.0, z + .385], [.125, .36, .12], st), box([x - .22, y + 1.22, z - .385], [.36, .12, .12], st)];
  if (torch) out.push(box([x - .62, y + 1.42, z - .385], [.05, .28, .05], mat('#6b4a2b')), box([x - .62, y + 1.74, z - .385], [.065, .065, .065], mat('#ffb347'), {glow: 14})); return out; }
/** the one ordinary house, with a lamp somebody left on */
function house() { const w = mat('#4d4338'), l = mat('#2c241d'), roof = mat('#26221f'), st = mat('#4a4a4a'), o = [], X = -10, Z = -4.5, add = (x, y, z, a, b, c, m, q = {}) => o.push(box([X + x, y, Z + z], [a, b, c], m, q));
  add(0, .15, .4, 4.2, .15, 3.6, st); add(2.7, .1, 4.4, 1.2, .1, .5, st); add(0, 2, 0, 3.4, 1.75, 2.9, w, {grain: 1}); for (const x of [-3.5, 3.5]) for (const z of [-2.9, 2.95]) add(x, 2.1, z, .25, 1.95, .25, l, {grain: 1}); add(0, 3.85, 2.95, 3.7, .2, .3, l, {grain: 1});
  for (let i = 0; i < 5; i++) add(0, 4.2 + i * .5, 0, 4.1, .25, 3.7 - i * .75, roof); add(2.7, 1.3, 2.92, .5, 1, .06, mat('#6a4a2c'), {grain: 1}); add(-.9, 2.1, 2.93, .75, .6, .05, mat('#ff9a3c'), {glow: 2.2}); add(-.9, 2.1, 2.99, .04, .62, .04, l); add(-.9, 2.1, 2.99, .77, .04, .04, l);
  add(2.6, 4.35, 3.35, .14, .18, .14, mat('#ffb45a'), {glow: 9}); add(2.6, 4.75, 3.35, .03, .25, .03, l); for (const x of [-13, 9.5, 21]) add(x, 11, -14, .6, 11, .6, mat('#5e2417'), {grain: 1}); return o; }
function forest(seed, keep, n = 70, area = [-46, 30, -46, 24]) { const r = rand(seed), out = []; for (let i = 0; i < n * 5 && out.length < n; i++) { const x = area[0] + r() * (area[1] - area[0]), z = area[2] + r() * (area[3] - area[2]); if (!keep(x, z)) continue; const w = r() < .3 ? 1 : .5, h = 9 + r() * 9; out.push(box([Math.round(x), h, Math.round(z)], [w, h, w], mat(r() < .5 ? '#2c2a28' : '#211f1e'), {grain: 1})); if (r() < .5) out.push(box([Math.round(x) + w + .5, .5, Math.round(z)], [.5, .5, .5], mat('#35322e'), {grain: 1})); } return out; }
const night = {keyD: [.55, .75, .75], keyC: [1.0, 1.25, 1.6], rimD: [-.75, .5, -.7], rimC: [5, 6, 7.4], sky: [.007, .0095, .013], ground: [.03, .034, .026], fog: .013, fogH: .12, amb: 1.8, exp: 1.9, bloom: .1, pts: []};
export function scene(j) {
  const b = new Clay(), o = j.pose || {}; b.lean = o.lean || null; const L = {...night, ...(j.light || {})}; let boxes = [], cam = {at: [13.2, 1.5, 9.6], to: [2.3, 2.95, .1], fov: 36}, detail = null;
  if (j.monster === 'pip') { b.at([0, 0, 0], {}, () => pip(b, o)); boxes = player([8.6, 0, 1.5]); L.pts = [{at: [7.95, 1.8, 1.1], r: .1, c: [18, 9, 3.1]}]; detail = [[2.4, 1.0, -2.1], [6.9, 7.2, 2.1]]; }
  const HUNT = {hark: [hark, [6.2, 0, .9], {at: [8.9, 1.15, 5.9], to: [1.75, 1.75, .1], fov: 36}, [[1.7, .5, -1.8], [4.2, 4.1, 1.8]]], mire: [mire, [8.4, 0, 1.9], {at: [11.6, 1.9, 7.4], to: [1.7, 1.55, .1], fov: 36}, [[2.0, .0, -1.4], [6.2, 2.9, 1.4]]],
    gaunt: [gaunt, [5.2, 0, 1.3], {at: [8.4, 1.3, 6.0], to: [.95, 2.6, 0], fov: 41}, [[.8, 2.3, -.8], [3.4, 5.0, .8]]], kite: [kite, [6.2, 0, 1.5], {at: [13.0, 1.6, 8.0], to: [.9, 3.5, 0], fov: 42}, [[1.6, 3.6, -.9], [5.2, 6.8, .9]]]};
  if (HUNT[j.monster]) { const [f, at, c, d] = HUNT[j.monster]; f(b, o); boxes = player(at); L.pts = [{at: [at[0] - .66, 1.8, at[2] - .4], r: .1, c: [13, 6.6, 2.3]}]; cam = c; detail = d; }
  if (j.monster === 'home') { pip(b, {sit: true, jaw: 2, pitch: -66, yaw: 8, horn: .2, nose: .1, ...o}); boxes = house(); L.pts = [{at: [-7.4, 4.35, -.75], r: .12, c: [34, 16, 5]}, {at: [-10.9, 2.2, -1.1], r: .3, c: [18, 8, 2.4]}, {at: [6.2, 1.8, 3.8], r: .1, c: [9, 4.5, 1.5]}]; boxes.push(...player([6.9, 0, 4.2]));
    cam = {at: [3.2, 1.6, 19.5], to: [-1.6, 4.0, -.5], fov: 37}; detail = [[.6, 2.2, -2.3], [5.4, 9.4, 2.3]]; L.rimD = [.35, .45, -.85]; L.rimC = [3.4, 4.1, 5.2]; L.exp = 2.2; j.clear = 8; }
  if (j.side) { boxes = j.monster === 'gaunt' ? player([4.4, 0, 0], {torch: false}) : []; const x = j.side; cam = {at: [x, 3.2, 46], to: [x, 3.2, 0], fov: 10.4}; L.pts = []; L.fog = .006; j.trees = 0; L.keyD = [.7, .8, 1]; L.keyC = [3.4, 3.7, 4.2]; L.rimD = [-.4, .9, -.6]; L.rimC = [9, 11, 13]; }
  const c = {...cam, ...(j.cam || {})}, d = V.norm(V.sub(c.to, c.at)); boxes = boxes.concat(forest(j.seed || 5, (x, z) => { const q = [x - c.at[0], 0, z - c.at[2]], a = q[0] * d[0] + q[2] * d[2], w = Math.abs(q[0] * d[2] - q[2] * d[0]); return a > 17 + (j.clear || 0) && w < a * 1.1 || (a < -3); }, j.trees ?? 60)); if (j.nobox) boxes = [];
  return {clay: b, boxes, cam: c, light: L, detail, fine: {hark: 1.6, gaunt: 1.9, kite: 1.5}[j.monster] || 1};
}
