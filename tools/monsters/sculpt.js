// The modelling clay: round cones, slabs and rings that melt into each other. One unit is one block; x forward, y up, z to the animal's right.
export const V = {add: (a, b) => a.map((v, i) => v + b[i]), sub: (a, b) => a.map((v, i) => v - b[i]), mul: (a, s) => a.map(v => v * s), dot: (a, b) => a[0]*b[0]+a[1]*b[1]+a[2]*b[2],
  len: a => Math.hypot(...a), norm: a => { const l = Math.hypot(...a) || 1; return a.map(v => v / l); }, mix: (a, b, t) => a.map((v, i) => v + (b[i] - v) * t),
  cross: (a, b) => [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]]};
const lin = h => [1, 3, 5].map(i => Math.pow(parseInt(h.slice(i, i + 2), 16) / 255, 2.2));
export const mat = (hex, o = {}) => ({c: lin(hex), rough: .8, glow: 0, fur: 0, bump: 0, metal: 0, ...o});
export const rand = seed => () => { seed = (seed + 0x6D2B79F5) | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; };
export function spline(pts, t) {
  const n = pts.length - 1, x = Math.min(Math.max(t, 0), 1) * n, i = Math.min(Math.floor(x), n - 1), u = x - i, P = j => j < 0 ? V.sub(V.mul(pts[0], 2), pts[1]) : j > n ? V.sub(V.mul(pts[n], 2), pts[n - 1]) : pts[j];
  const [a, b, c, d] = [P(i - 1), P(i), P(i + 1), P(i + 2)];
  return b.map((_, k) => .5 * (2*b[k] + (c[k]-a[k])*u + (2*a[k]-5*b[k]+4*c[k]-d[k])*u*u + (3*b[k]-a[k]-3*c[k]+d[k])*u*u*u));
}
const lerpList = (r, t) => { const x = Math.min(Math.max(t, 0), 1) * (r.length - 1), i = Math.min(Math.floor(x), r.length - 2); return r.length < 2 ? r[0] : r[i] + (r[i + 1] - r[i]) * (x - i); };
export class Clay {
  constructor() { this.lean = null; this.groups = []; this.M = [[1,0,0,0],[0,1,0,0],[0,0,1,0]]; this.s = 1; }
  /** lean: [forward, up, sideways, height]: the body moves, the feet stay where they are */
  pt(p) { const q = this.M.map(r => r[0]*p[0] + r[1]*p[1] + r[2]*p[2] + r[3]); if (!this.lean) return q; const t = Math.min(Math.max((q[1] - .15) / this.lean[3], 0), 1.3), k = t * t * (3 - 2 * Math.min(t, 1)); return [q[0] + this.lean[0] * k, q[1] + this.lean[1] * k, q[2] + this.lean[2] * k]; }
  dir(p) { return V.norm(this.M.map(r => r[0]*p[0] + r[1]*p[1] + r[2]*p[2])); }
  /** everything drawn inside fn is moved to `at`, turned (degrees: yaw to its right, pitch up, roll) and scaled */
  at(at, {yaw = 0, pitch = 0, roll = 0, s = 1}, fn) {
    const old = this.M, os = this.s, r = Math.PI / 180, [cy, sy, cp, sp, cr, sr] = [Math.cos(yaw*r), Math.sin(yaw*r), Math.cos(pitch*r), Math.sin(pitch*r), Math.cos(roll*r), Math.sin(roll*r)];
    const Y = [[cy,0,-sy],[0,1,0],[sy,0,cy]], P = [[cp,-sp,0],[sp,cp,0],[0,0,1]], R = [[1,0,0],[0,cr,-sr],[0,sr,cr]];
    const mm = (A, B) => A.map(a => [0,1,2].map(j => a[0]*B[0][j] + a[1]*B[1][j] + a[2]*B[2][j]));
    const L = mm(mm(Y, P), R).map(q => q.map(v => v * s));
    this.M = old.map(a => [...[0,1,2].map(j => a[0]*L[0][j] + a[1]*L[1][j] + a[2]*L[2][j]), a[0]*at[0] + a[1]*at[1] + a[2]*at[2] + a[3]]);
    this.s = os * s; fn(); this.M = old; this.s = os;
  }
  group(prims, {k = .1, op = 0, kin = 0} = {}) { this.groups.push({op, k: Math.max(k * this.s, .0001), prims: prims.map(p => ({...p, kin: kin * this.s}))}); return this; }
  cone(a, b, ra, rb, m, {flat = 1, w = [0,0,1]} = {}) { return {type: 0, a: this.pt(a), b: this.pt(b), ra: ra * this.s, rb: rb * this.s, w: this.dir(w), flat, m}; }
  /** one lump: a round cone, squeezed along w by flat */
  lump(a, b, ra, rb, m, o = {}) { return this.group([this.cone(a, b, ra, rb, m, o)], o); }
  ball(a, r, m, o = {}) { return this.lump(a, V.add(a, [.001, 0, 0]), r, r, m, o); }
  /** a tube through points; radii and materials may be lists */
  tube(pts, radii, m, o = {}) {
    const n = o.n || (pts.length - 1) * 3, out = [];
    for (let i = 0; i < n; i++) { const t = i / n, u = (i + 1) / n; out.push(this.cone(spline(pts, t), spline(pts, u), lerpList(radii, t), lerpList(radii, u), Array.isArray(m) ? m[Math.min(Math.floor(t * m.length), m.length - 1)] : m, o)); }
    return this.group(out, {k: .08, kin: .02, ...o});
  }
  /** a tooth, claw, quill or thorn: from a, `len` along dir, bending toward `bend` */
  spike(a, dir, len, r, m, {bend = [0,-1,0], curl = 0, n = 3, k = .015, flat = 1, w = [0,0,1], tip = .12, op = 0} = {}) {
    dir = V.norm(dir); const p = t => V.add(V.add(a, V.mul(dir, len * t)), V.mul(bend, len * curl * t * t)), out = [];
    for (let i = 0; i < n; i++) out.push(this.cone(p(i / n), p((i + 1) / n), r * (1 - (1 - tip) * Math.pow(i / n, 1.25)), r * (1 - (1 - tip) * Math.pow((i + 1) / n, 1.25)), m, {flat, w}));
    return this.group(out, {k, op});
  }
  slab(c, x, y, half, round, m, o = {}) { return this.group([{type: 1, a: this.pt(c), b: V.mul(this.dir(x), 1), up: this.dir(y), half: half.map(v => v * this.s), ra: round * this.s, m}], o); }
  ring(c, axis, R, r, m, {tall = 1, ...o} = {}) { return this.group([{type: 2, a: this.pt(c), b: this.dir(axis), ra: R * this.s, rb: r * this.s, flat: tall, w: [0,0,1], m}], o); }
  /** a thin sheet between two curves that run side by side */
  sheet(p, q, r, m, o = {}) { const out = [], T = (a, b, c) => out.push({type: 3, a: this.pt(a), b: this.pt(b), w: this.pt(c), ra: r * this.s, rb: 0, flat: 1, m}); for (let i = 0; i + 1 < p.length; i++) { T(p[i], p[i + 1], q[i]); T(p[i + 1], q[i + 1], q[i]); } return this.group(out, {k: .03, ...o}); }
  paint(a, b, ra, rb, m, o = {}) { return this.lump(a, b, ra, rb, m, {...o, op: 2, k: o.k || .3}); }
  cut(a, b, ra, rb, m, o = {}) { return this.lump(a, b, ra, rb, m, {...o, op: 1, k: o.k || .06}); }
}
