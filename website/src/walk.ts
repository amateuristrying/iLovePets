/*
 * The walk: a pinned scroll sequence in flat illustration style.
 * Anjali (long strides, cap, shades, backpack) walks Cairo (a bouncy little terrier)
 * through the neighbourhood; each stop introduces one part of the app.
 *
 * Scroll sets the distance walked. Legs follow the *speed* of that distance, so they
 * walk while you scroll, settle to a stand when you stop, and turn round when you
 * scroll back up. Cairo bounds rather than trots: squash, stretch, flappy ears.
 */
import { gsap } from "gsap";
import { ScrollTrigger } from "gsap/ScrollTrigger";

const GROUND = 760;
const WORLD = 5600;
const ME_X = 770;
const DOG_X = 1110;
const PAIR_MID = 960;
const CHAPTERS = [0, 760, 1900, 2950, 3980, 4950];
// walk cycle: a planted foot travels STRIDE while the body covers STANCE of a cycle,
// so one cycle is STRIDE / STANCE of street and the feet never skate
const STRIDE = 196;
const STANCE = 0.62;
const WALK_CYCLE = STRIDE / STANCE;

// palette: brand colours for the characters, soft sand tints for the world
export const C = {
  ink: "#141511", blue: "#0065EF", blueDeep: "#0050BD", yellow: "#FFC53A", cream: "#FCF5E9",
  skin: "#F2BE95", skinShade: "#E2A47A", hair: "#1E1F1C",
  sweater: "#EEEAE3", sweaterShade: "#DCD5CA", trousers: "#2B3178", trousersFar: "#1F245C",
  pack: "#1E2452", packShade: "#2C3470", sneaker: "#FFFFFF", sole: "#D9D1C4",
  fur: "#FFFFFF", furShade: "#ECE4D8", patch: "#F2A03D", patchDeep: "#D9862A", tongue: "#F2899A",
  tree: "#DCCCAE", treeHi: "#E7DABF", trunk: "#CBB68F", wall: "#FFF9EF", roof: "#EFC56A",
  far: "#EDE3D0", farTree: "#E6DAC4", ground: "#EADFCB", path: "#E1D4BC", post: "#BEB098",
};

type Pt = { x: number; y: number };
const rad = (d: number) => (d * Math.PI) / 180;
const clamp01 = (v: number) => Math.min(1, Math.max(0, v));
const smooth = (a: number, b: number, v: number) => { const t = clamp01((v - a) / (b - a)); return t * t * (3 - 2 * t); };
const n = (v: number) => v.toFixed(1);

/** Two-segment limb. Angles in degrees: 0 hangs straight down, positive swings backwards. */
function limb(root: Pt, a1: number, l1: number, a2: number, l2: number): [Pt, Pt] {
  const k = { x: root.x - Math.sin(rad(a1)) * l1, y: root.y + Math.cos(rad(a1)) * l1 };
  const f = { x: k.x - Math.sin(rad(a1 + a2)) * l2, y: k.y + Math.cos(rad(a1 + a2)) * l2 };
  return [k, f];
}
const rot = (p: Pt, c: Pt, deg: number): Pt => {
  const a = rad(deg), dx = p.x - c.x, dy = p.y - c.y;
  return { x: c.x + dx * Math.cos(a) - dy * Math.sin(a), y: c.y + dx * Math.sin(a) + dy * Math.cos(a) };
};
const lerpPt = (a: Pt, b: Pt, t: number): Pt => ({ x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t });
const seg = (a: Pt, b: Pt) => `M${n(a.x)},${n(a.y)}L${n(b.x)},${n(b.y)}`;
const P = (d: string, fill: string, extra = "") => `<path d="${d}" fill="${fill}" ${extra}/>`;
const L = (d: string, stroke: string, w: number, extra = "") =>
  `<path d="${d}" fill="none" stroke="${stroke}" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round" ${extra}/>`;
const heart = (x: number, y: number, s: number, fill: string, cls = "") =>
  `<path ${cls ? `class="${cls}"` : ""} transform="translate(${x},${y}) scale(${s})" d="M0,9 C-8,3 -12,-1 -12,-6 C-12,-10 -9,-13 -5.5,-13 C-3,-13 -1,-11.5 0,-9.5 C1,-11.5 3,-13 5.5,-13 C9,-13 12,-10 12,-6 C12,-1 8,3 0,9 Z" fill="${fill}"/>`;

// ======================================================================================
// Walker
// ======================================================================================

type WalkerLook = {
  cap: string; brim: string; sweater: string; sweaterShade: string; trousers: string; trousersFar: string;
  socks: string; hair: "pony" | "short"; badge: string; pack: boolean;
};

export function createWalker(g: SVGGElement, o: WalkerLook) {
  const sleeve = (cls: string, color: string) => `<path class="${cls}" fill="none" stroke="${color}" stroke-width="25" stroke-linecap="round" stroke-linejoin="round"/>`;
  g.innerHTML = `
    <ellipse class="shadow" cx="10" cy="4" rx="90" ry="9" fill="${C.ink}" opacity=".08"/>
    ${sleeve("arm-far", o.sweaterShade)}<circle class="hand-far" r="10" fill="${C.skinShade}"/>
    <path class="sock-far" fill="none" stroke="${o.socks}" stroke-width="27" stroke-linecap="round"/>
    <path class="shin-far" fill="none" stroke="${o.trousersFar}" stroke-width="30" stroke-linecap="round"/>
    <path class="thigh-far" fill="none" stroke="${o.trousersFar}" stroke-width="38" stroke-linecap="round"/>
    <g class="shoe-far"></g>
    <path class="sock-near" fill="none" stroke="${o.socks}" stroke-width="27" stroke-linecap="round"/>
    <path class="shin-near" fill="none" stroke="${o.trousers}" stroke-width="30" stroke-linecap="round"/>
    <path class="thigh-near" fill="none" stroke="${o.trousers}" stroke-width="38" stroke-linecap="round"/>
    <g class="shoe-near"></g>
    <g class="upper">
      ${o.pack ? `<g class="pack">
        ${P("M-74,-350 C-78,-356 -64,-364 -40,-362 C-28,-360 -24,-350 -24,-340 L-24,-266 C-24,-258 -30,-252 -40,-252 L-62,-252 C-72,-252 -78,-258 -78,-268 Z", C.pack)}
        ${P("M-74,-312 L-30,-312 L-30,-276 C-30,-268 -36,-264 -44,-264 L-62,-264 C-70,-264 -74,-268 -74,-276 Z", C.packShade)}
        ${L("M-66,-300 L-38,-300", "#3E478C", 3)}
        ${L("M-52,-366 C-52,-376 -40,-378 -38,-366", C.pack, 6)}
      </g>` : ""}
      ${L("M3,-352 L5,-370", C.skin, 16)}
      ${P("M-32,-350 C-40,-318 -42,-272 -36,-238 Q0,-230 36,-238 C42,-274 40,-320 30,-350 C16,-362 -18,-362 -32,-350 Z", o.sweater)}
      ${P("M-36,-250 Q0,-242 36,-250 L37,-238 Q0,-229 -37,-238 Z", o.sweaterShade)}
      ${L("M-10,-356 Q4,-347 20,-355", o.sweaterShade, 5)}
      ${heart(15, -306, 1.05, o.badge)}
      ${o.pack ? L("M-24,-352 C-6,-354 10,-348 12,-334 C14,-316 10,-296 8,-282", C.pack, 8) : ""}
      <g class="head">
        ${o.hair === "pony" ? `<g class="pony">${P("M-20,-410 C-44,-412 -58,-394 -54,-366 C-46,-378 -36,-390 -18,-394 Z", C.hair)}</g>` : ""}
        ${P(o.hair === "pony" ? "M-26,-404 C-34,-386 -30,-370 -20,-362 C-16,-378 -14,-392 -10,-402 Z" : "M-26,-404 C-32,-390 -30,-378 -22,-372 C-18,-382 -16,-394 -12,-402 Z", C.hair)}
        <circle cx="5" cy="-392" r="29" fill="${C.skin}"/>
        <circle cx="33" cy="-386" r="7.5" fill="${C.skin}"/>
        <circle cx="-8" cy="-388" r="7" fill="${C.skinShade}"/>
        ${L("M-4,-396 L12,-397", C.ink, 3)}
        <rect x="11" y="-403" width="27" height="14" rx="6" fill="${C.ink}"/>
        ${L("M19,-374 Q26,-369 32,-375", "#8A4632", 3)}
        <circle cx="21" cy="-381" r="4.5" fill="#F29C9C" opacity=".55"/>
        ${P("M-26,-398 C-28,-430 28,-436 34,-404 Z", o.cap)}
        ${P("M26,-405 C42,-408 58,-404 63,-399 C52,-394 36,-396 24,-399 Z", o.brim)}
        <circle cx="4" cy="-430" r="4" fill="${o.brim}"/>
      </g>
      <path class="arm-near-edge" fill="none" stroke="${o.sweaterShade}" stroke-width="29" stroke-linecap="round" stroke-linejoin="round"/>
      ${sleeve("arm-near", o.sweater)}<circle class="hand-near" r="10" fill="${C.skin}"/>
    </g>`;
  const q = (c: string) => g.querySelector(c) as SVGElement;
  const el = {
    shadow: q(".shadow"), upper: q(".upper"), head: q(".head"), pony: g.querySelector(".pony") as SVGElement | null,
    pack: g.querySelector(".pack") as SVGElement | null,
    armFar: q(".arm-far"), handFar: q(".hand-far"), armNear: q(".arm-near"), armNearEdge: q(".arm-near-edge"), handNear: q(".hand-near"),
    near: { thigh: q(".thigh-near"), shin: q(".shin-near"), sock: q(".sock-near"), shoe: q(".shoe-near") },
    far: { thigh: q(".thigh-far"), shin: q(".shin-far"), sock: q(".sock-far"), shoe: q(".shoe-far") },
  };
  const shoeMarkup = `
    ${P("M-12,10 C-14,-6 -2,-12 10,-8 L30,-2 C39,0 40,10 34,12 L-10,12 C-13,12 -13,11 -12,10 Z", C.sneaker)}
    ${P("M-13,8 L39,8 L38,14 C38,15 37,16 35,16 L-11,16 C-13,16 -13,14 -13,13 Z", C.sole)}
    ${L("M6,-4 L14,2", C.sole, 2.5)}`;
  el.near.shoe.innerHTML = shoeMarkup;
  el.far.shoe.innerHTML = shoeMarkup;

  /*
   * Walk cycle, the way an animator would block it:
   * each foot spends 62% of the cycle planted (sliding back exactly as fast as the
   * street scrolls, so it never skates), rolls heel-to-toe, then swings through
   * with a lifted knee. Legs are solved with two-bone IK from hip to ankle, the hips
   * bob twice per cycle and the free arm swings against the legs, a beat late.
   */
  const THIGH = 120, SHIN = 108;
  const ANKLE = 20.5, HEEL = 16.6, TOE = 50;        // shoe geometry at scale 1.28
  const STAND_HIP = 242;
  const ease = (x: number) => x * x * (3 - 2 * x);

  type Foot = { ankle: Pt; angle: number; lift: number };
  function footAt(c: number): Foot {
    if (c < STANCE) {
      const k = c / STANCE;
      const x = STRIDE * (0.5 - k);
      if (k < 0.14) {                               // heel strike: toes come down
        const a = -14 * (1 - k / 0.14);
        return { ankle: rot({ x, y: -ANKLE }, { x: x - HEEL, y: 0 }, a), angle: a, lift: 0 };
      }
      if (k > 0.66) {                               // toe-off: heel peels up
        const a = 34 * Math.pow((k - 0.66) / 0.34, 1.6);
        return { ankle: rot({ x, y: -ANKLE }, { x: x + TOE, y: 0 }, a), angle: a, lift: 0 };
      }
      return { ankle: { x, y: -ANKLE }, angle: 0, lift: 0 };
    }
    const k = (c - STANCE) / (1 - STANCE);          // swing: knee up, foot passes under the hip
    const e = ease(k);
    const start = rot({ x: -STRIDE / 2, y: -ANKLE }, { x: -STRIDE / 2 + TOE, y: 0 }, 34);   // where toe-off ends
    const end = rot({ x: STRIDE / 2, y: -ANKLE }, { x: STRIDE / 2 - HEEL, y: 0 }, -14);    // where heel strike begins
    const lift = 34 * Math.sin(Math.PI * Math.pow(k, 0.8));
    return { ankle: { x: start.x + (end.x - start.x) * e, y: start.y + (end.y - start.y) * e - lift }, angle: 34 - 48 * e, lift };
  }

  /** Two-bone IK: the knee bends forward, toward the walking direction. */
  function solveLeg(hip: Pt, target: Pt): [Pt, Pt] {
    let dx = target.x - hip.x, dy = target.y - hip.y;
    let d = Math.hypot(dx, dy);
    const max = THIGH + SHIN - 0.5;
    if (d > max) { dx *= max / d; dy *= max / d; d = max; }
    const cosA = (THIGH * THIGH + d * d - SHIN * SHIN) / (2 * THIGH * d);
    const a = Math.acos(Math.max(-1, Math.min(1, cosA)));
    const base = Math.atan2(dy, dx);
    const k1 = { x: hip.x + Math.cos(base - a) * THIGH, y: hip.y + Math.sin(base - a) * THIGH };
    const k2 = { x: hip.x + Math.cos(base + a) * THIGH, y: hip.y + Math.sin(base + a) * THIGH };
    return [k1.x > k2.x ? k1 : k2, { x: hip.x + dx, y: hip.y + dy }];
  }

  const standing = (side: number): Foot => ({ ankle: { x: 12 * side, y: -ANKLE }, angle: 0, lift: 0 });
  const mix = (a: Foot, b: Foot, w: number): Foot => ({
    ankle: lerpPt(a.ankle, b.ankle, w), angle: a.angle + (b.angle - a.angle) * w, lift: a.lift + (b.lift - a.lift) * w,
  });

  /** c: position in the walk cycle (0..1, driven by distance). amp: 0 standing .. 1 walking. */
  return function pose(c: number, amp: number, t: number): Pt {
    const w = ease(Math.min(1, amp * 1.15));
    const cA = ((c % 1) + 1) % 1, cB = (cA + 0.5) % 1;
    const near = mix(standing(1), footAt(cA), w);
    const far = mix(standing(-1), footAt(cB), w);

    // hips: lowest as weight lands, highest as the body vaults over the planted leg
    const bob = Math.cos(4 * Math.PI * (cA - STANCE / 2));
    const hipH = STAND_HIP + (-7 + 8 * bob) * w;     // ~227 at heel strike, ~243 passing over a straight leg
    const hipX = 4 * w;
    const hip = { x: hipX, y: -hipH };
    const drop = 244 - hipH;

    const draw = (leg: typeof el.near, f: Foot) => {
      const [knee, ankle] = solveLeg(hip, f.ankle);
      const hem = lerpPt(knee, ankle, 0.76);
      leg.thigh.setAttribute("d", seg(hip, knee));
      leg.shin.setAttribute("d", seg(knee, hem));
      leg.sock.setAttribute("d", seg(hem, ankle));
      leg.shoe.setAttribute("transform", `translate(${n(ankle.x)},${n(ankle.y)}) rotate(${n(f.angle)}) scale(1.28)`);
    };
    draw(el.far, far);
    draw(el.near, near);

    // torso leans into the walk and settles a touch after the hips (overlap)
    const lean = 4 * w + 1.2 * w * Math.cos(4 * Math.PI * (cA - STANCE / 2 - 0.08));
    el.upper.setAttribute("transform", `translate(${n(hipX)},${n(drop)}) rotate(${n(lean)} 0 -244)`);
    el.shadow.setAttribute("rx", n(70 + 0.28 * Math.abs(near.ankle.x - far.ankle.x)));

    // free arm swings against the near leg, a beat late; elbow folds on the forward swing
    const lag = (cA - 0.07 + 1) % 1;
    const swing = Math.sin(2 * Math.PI * (lag - STANCE / 2 + 0.25));
    const armA = 24 * w * swing + 3;
    const nearArm = limb({ x: -2, y: -336 }, armA, 62, -(10 + 26 * w * Math.max(0, -swing)), 56);
    const nearD = `M-2,-336L${n(nearArm[0].x)},${n(nearArm[0].y)}L${n(nearArm[1].x)},${n(nearArm[1].y)}`;
    el.armNear.setAttribute("d", nearD);
    el.armNearEdge.setAttribute("d", nearD);
    el.handNear.setAttribute("cx", n(nearArm[1].x));
    el.handNear.setAttribute("cy", n(nearArm[1].y));

    // leash arm stays out front, giving a little with each step; it lives outside the
    // upper group, so it rides the same bob and lean explicitly
    const sh = rot({ x: 2, y: -338 }, { x: 0, y: -244 }, lean);
    sh.x += hipX; sh.y += drop;
    const leashArm = limb(sh, -22 - 4 * w * swing, 64, -40 + 6 * w * swing, 60);
    el.armFar.setAttribute("d", `M${n(sh.x)},${n(sh.y)}L${n(leashArm[0].x)},${n(leashArm[0].y)}L${n(leashArm[1].x)},${n(leashArm[1].y)}`);
    el.handFar.setAttribute("cx", n(leashArm[1].x));
    el.handFar.setAttribute("cy", n(leashArm[1].y));

    // head counters the bob slightly; ponytail and backpack follow through late
    el.head.setAttribute("transform", `rotate(${n(-1.6 * w * bob + 1.2 * Math.sin(t * 0.8))} 4 -362)`);
    el.pony?.setAttribute("transform", `rotate(${n(9 * w * Math.cos(4 * Math.PI * (cA - STANCE / 2 - 0.16)) + 4 * w + 3 * Math.sin(t * 1.6))} -20 -404)`);
    el.pack?.setAttribute("transform", `translate(0,${n(2.5 * w * Math.cos(4 * Math.PI * (cA - STANCE / 2 - 0.12)))})`);
    return { x: leashArm[1].x, y: leashArm[1].y };
  };
}

// ======================================================================================
// Dog: a bouncy little terrier
// ======================================================================================

type DogLook = { patch: string; patchDeep: string; collar: string; tag: string };

export function createDog(g: SVGGElement, o: DogLook) {
  const leg = (cls: string, color: string) =>
    `<path class="${cls}" fill="none" stroke="${color}" stroke-width="18" stroke-linecap="round" stroke-linejoin="round"/>`;
  g.innerHTML = `
    <ellipse class="dshadow" cx="0" cy="4" rx="74" ry="8" fill="${C.ink}" opacity=".08"/>
    ${leg("lf2", C.furShade)}${leg("lb2", C.furShade)}
    <g class="dbody">
      <g class="dtail">${L("M-64,-94 C-80,-106 -86,-124 -80,-142", C.fur, 14)}<circle cx="-80" cy="-142" r="8" fill="${o.patch}"/></g>
      ${P("M-72,-86 C-74,-114 -46,-120 -8,-118 C26,-116 52,-116 62,-102 C74,-86 68,-56 44,-52 L-44,-52 C-66,-52 -72,-66 -72,-86 Z", C.fur)}
      ${P("M-62,-58 Q0,-48 56,-60 C54,-55 49,-52 44,-52 L-44,-52 C-52,-52 -58,-54 -62,-58 Z", C.furShade)}
      ${P("M-44,-114 C-26,-123 8,-122 22,-113 C19,-97 -4,-90 -26,-94 C-38,-96 -44,-104 -44,-114 Z", o.patch)}
      <g class="dhead">
        <g class="dear-far">${P("M66,-160 C70,-176 88,-176 92,-162 C94,-150 90,-140 84,-134 C80,-146 72,-152 66,-160 Z", o.patchDeep)}</g>
        ${P("M36,-112 C40,-134 58,-146 76,-142 L82,-98 C68,-86 48,-88 36,-102 Z", C.fur)}
        <circle cx="84" cy="-130" r="34" fill="${C.fur}"/>
        <g class="dtongue">${P("M106,-106 C103,-87 110,-77 118,-79 C126,-81 128,-93 120,-106 Z", C.tongue)}${L("M113,-100 L114,-88", "#D9707F", 2)}</g>
        <ellipse cx="114" cy="-115" rx="25" ry="17" fill="${C.fur}"/>
        <ellipse cx="92" cy="-138" rx="16" ry="14" fill="${o.patch}"/>
        <ellipse class="deye" cx="96" cy="-135" rx="5.5" ry="6" fill="${C.ink}"/>
        <circle cx="98.5" cy="-137.5" r="1.9" fill="#fff"/>
        <ellipse cx="136" cy="-120" rx="8" ry="7" fill="${C.ink}"/>
        <circle cx="134" cy="-122.5" r="2" fill="#fff" opacity=".7"/>
        ${L("M124,-105 Q116,-100 107,-104", C.ink, 3)}
        <circle cx="110" cy="-124" r="4.5" fill="#F29C9C" opacity=".5"/>
        <g class="dear">${P("M60,-158 C62,-176 84,-180 90,-166 C95,-154 90,-138 81,-128 C76,-141 64,-146 60,-158 Z", o.patchDeep)}</g>
        ${L("M50,-128 C58,-120 62,-110 63,-100", o.collar, 13)}
        <g class="dtag">${heart(63, -88, 0.66, o.tag)}</g>
      </g>
    </g>
    ${leg("lf1", C.fur)}${leg("lb1", C.fur)}
    <g class="dpaws">${[0, 1, 2, 3].map((k) => `<ellipse class="paw${k}" rx="11" ry="7" fill="${k === 1 || k === 3 ? C.furShade : C.fur}"/>`).join("")}</g>`;
  const q = (c: string) => g.querySelector(c) as SVGElement;
  const el = {
    shadow: q(".dshadow"), body: q(".dbody"), head: q(".dhead"), tail: q(".dtail"), tongue: q(".dtongue"),
    ear: q(".dear"), earFar: q(".dear-far"), tag: q(".dtag"), eye: q(".deye"),
    legs: [q(".lf1"), q(".lf2"), q(".lb1"), q(".lb2")],
    paws: [q(".paw0"), q(".paw1"), q(".paw2"), q(".paw3")],
  };
  const roots: Pt[] = [{ x: 44, y: -60 }, { x: 32, y: -60 }, { x: -48, y: -62 }, { x: -60, y: -62 }];
  const CENTER = { x: 0, y: -84 };
  const NECK = { x: 50, y: -104 };
  const RING = { x: 62, y: -104 };

  return function pose(ph: number, amp: number, t: number, sniff = 0): Pt {
    // bounding gait: front pair together, back pair together, a little out of step for life
    const lag = 2.2;
    const angles = [
      [-36 * amp * Math.sin(ph), 42 * amp * Math.max(0, Math.cos(ph))],
      [-36 * amp * Math.sin(ph - 0.45), 42 * amp * Math.max(0, Math.cos(ph - 0.45))],
      [-34 * amp * Math.sin(ph - lag) + 6, -40 * amp * Math.max(0, Math.cos(ph - lag))],
      [-34 * amp * Math.sin(ph - lag - 0.45) + 6, -40 * amp * Math.max(0, Math.cos(ph - lag - 0.45))],
    ];
    const pitch = -7 * amp * Math.cos(ph - 1.1);
    const stretch = 0.07 * amp * Math.sin(ph - 1.1);
    // lift so the lowest paw touches the ground, plus a goofy hop
    const feet = roots.map((r, k) => limb(rot(r, CENTER, pitch), angles[k][0], 29, angles[k][1], 29)[1].y);
    const hop = 12 * amp * Math.max(0, Math.sin(ph * 2 + 0.4));
    const lift = -(Math.max(...feet) + 9) - hop;
    el.body.setAttribute("transform",
      `translate(0,${n(lift)}) rotate(${n(pitch)} ${CENTER.x} ${CENTER.y}) translate(0,${CENTER.y}) scale(${(1 + stretch).toFixed(3)},${(1 - stretch * 0.7).toFixed(3)}) translate(0,${-CENTER.y})`);
    roots.forEach((r, k) => {
      const root = rot(r, CENTER, pitch);
      root.y += lift;
      const [knee, paw] = limb(root, angles[k][0], 29, angles[k][1], 29);
      el.legs[k].setAttribute("d", `M${n(root.x)},${n(root.y)}L${n(knee.x)},${n(knee.y)}L${n(paw.x)},${n(paw.y)}`);
      el.paws[k].setAttribute("cx", n(paw.x + 4));
      el.paws[k].setAttribute("cy", n(paw.y + 2));
    });
    el.shadow.setAttribute("rx", n(76 - hop * 1.2));
    el.shadow.setAttribute("opacity", (0.08 - hop * 0.002).toFixed(3));

    // head trails the body; when standing still it tilts curiously now and then
    const curious = (1 - amp) * smooth(0.55, 0.75, (Math.sin(t * 0.7) + 1) / 2) * 12;
    const headRot = 7 * amp * Math.sin(ph - 1.7) - curious + sniff * 16;
    el.head.setAttribute("transform", `rotate(${n(headRot)} ${NECK.x} ${NECK.y})`);
    el.ear.setAttribute("transform", `rotate(${n(-30 * amp * Math.sin(ph - 0.5) - 12 * amp + 34 + 5 * Math.sin(t * 3.1) * (1 - amp))} 68 -158)`);
    el.earFar.setAttribute("transform", `rotate(${n(-26 * amp * Math.sin(ph - 0.8) - 10 * amp + 28)} 72 -160)`);
    el.tongue.setAttribute("transform",
      `rotate(${n(16 * amp * Math.sin(ph * 2) + 4 * Math.sin(t * 9))} 113 -106) translate(113,-106) scale(1,${(1 + 0.18 * amp + 0.08 * Math.sin(t * 12)).toFixed(3)}) translate(-113,106)`);
    el.tail.setAttribute("transform", `rotate(${n((14 + 12 * amp) * Math.sin(t * (12 + 6 * amp)))} -64 -94)`);
    el.tag.setAttribute("transform", `rotate(${n(18 * Math.sin(ph * 2 + 1) * amp + 4 * Math.sin(t * 2))} 63 -98)`);

    const ring = rot(rot(RING, NECK, headRot), CENTER, pitch);
    return { x: ring.x, y: ring.y + lift };
  };
}

// ======================================================================================
// Flat scenery (world coordinates; ground at y = 760)
// ======================================================================================

const G = GROUND;

function tree(x: number, k = 1, canopy = C.tree) {
  const top = G - 160 * k, r = 80 * k, cy = top - r * 0.7;
  return `<g class="sway">
    ${L(`M${x},${G} C${x - 4},${G - 70 * k} ${x + 4},${top + 40} ${x},${top}`, C.trunk, 10 * k)}
    ${L(`M${x},${top + 50 * k} L${x + 26 * k},${top + 24 * k}`, C.trunk, 7 * k)}
    <circle cx="${x}" cy="${cy}" r="${r}" fill="${canopy}"/>
    <circle cx="${x - r * 0.35}" cy="${cy - r * 0.35}" r="${r * 0.42}" fill="#fff" opacity=".22"/>
  </g>`;
}
function roundTree(x: number, k = 1) {
  return `<g class="sway">
    ${L(`M${x},${G} L${x},${G - 90 * k}`, C.trunk, 9 * k)}
    <path d="M${x - 46 * k},${G - 90 * k} C${x - 52 * k},${G - 200 * k} ${x + 52 * k},${G - 200 * k} ${x + 46 * k},${G - 90 * k} Z" fill="${C.treeHi}"/>
  </g>`;
}
function lamp(x: number) {
  return `<g>
    <circle class="glow" cx="${x + 44}" cy="${G - 300}" r="56" fill="${C.yellow}" opacity="0"/>
    ${L(`M${x},${G} L${x},${G - 300} C${x},${G - 326} ${x + 28},${G - 330} ${x + 44},${G - 318}`, C.post, 7)}
    ${P(`M${x + 28},${G - 320} L${x + 60},${G - 320} L${x + 54},${G - 302} L${x + 34},${G - 302} Z`, "#8F8471")}
    <rect class="window" x="${x + 36}" y="${G - 303}" width="16" height="5" rx="2" fill="${C.cream}"/>
  </g>`;
}
function bush(x: number, w = 120) {
  const h = w * 0.5;
  return `<g>${P(`M${x - w / 2},${G} C${x - w / 2},${G - h} ${x - w * 0.1},${G - h * 1.3} ${x},${G - h * 0.9} C${x + w * 0.15},${G - h * 1.5} ${x + w / 2},${G - h} ${x + w / 2},${G} Z`, C.tree)}
    <circle cx="${x - w * 0.2}" cy="${G - h * 0.55}" r="6" fill="${C.yellow}"/><circle cx="${x + w * 0.18}" cy="${G - h * 0.75}" r="6" fill="${C.yellow}"/><circle cx="${x + w * 0.02}" cy="${G - h * 0.3}" r="5" fill="#fff"/></g>`;
}
function fence(x: number, w: number) {
  let d = "";
  for (let i = 0; i <= w; i += 30) d += `M${x + i},${G} L${x + i},${G - 80} L${x + i + 9},${G - 92} L${x + i + 18},${G - 80} L${x + i + 18},${G} Z `;
  return P(d, "#E6D8C0") + `<rect x="${x - 6}" y="${G - 64}" width="${w + 30}" height="9" rx="4" fill="#DCCBAE"/><rect x="${x - 6}" y="${G - 30}" width="${w + 30}" height="9" rx="4" fill="#DCCBAE"/>`;
}
function house(x: number, sign = "") {
  return `<g>
    <rect x="${x + 60}" y="${G - 360}" width="34" height="70" fill="#E6D6BC"/>
    <rect x="${x - 160}" y="${G - 236}" width="320" height="236" fill="${C.wall}"/>
    ${P(`M${x - 190},${G - 226} L${x},${G - 346} L${x + 190},${G - 226} Z`, C.roof)}
    ${P(`M${x - 190},${G - 226} L${x + 190},${G - 226} L${x + 176},${G - 212} L${x - 176},${G - 212} Z`, "#E0AE4F")}
    <rect class="window" x="${x - 120}" y="${G - 176}" width="90" height="80" rx="8" fill="#F1E6D2"/>
    ${L(`M${x - 75},${G - 176} L${x - 75},${G - 96} M${x - 120},${G - 136} L${x - 30},${G - 136}`, C.wall, 6)}
    <path d="M${x + 36},${G} L${x + 36},${G - 132} C${x + 36},${G - 158} ${x + 112},${G - 158} ${x + 112},${G - 132} L${x + 112},${G} Z" fill="${C.blue}"/>
    <circle cx="${x + 98}" cy="${G - 66}" r="5" fill="${C.yellow}"/>
    ${sign ? `<text x="${x}" y="${G - 258}" text-anchor="middle" class="svg-label">${sign}</text>` : ""}
  </g>`;
}
function bench(x: number) {
  return `<g fill="#CDB896">
    <rect x="${x - 104}" y="${G - 154}" width="208" height="16" rx="8"/><rect x="${x - 104}" y="${G - 126}" width="208" height="16" rx="8"/>
    <rect x="${x - 110}" y="${G - 90}" width="220" height="16" rx="8"/>
    <rect x="${x - 92}" y="${G - 90}" width="12" height="90" rx="5"/><rect x="${x + 80}" y="${G - 90}" width="12" height="90" rx="5"/>
    <rect x="${x - 86}" y="${G - 154}" width="10" height="70" rx="5"/><rect x="${x + 76}" y="${G - 154}" width="10" height="70" rx="5"/>
  </g>`;
}
function carer(x: number) {
  const c = x - 36;
  return `<g class="carer">
    ${L(`M${c + 10},${G - 98} L${c - 46},${G - 100}`, C.trousers, 34)}
    ${L(`M${c - 46},${G - 100} L${c - 52},${G - 14}`, C.trousers, 28)}
    ${P(`M${c - 72},${G - 2} C${c - 74},${G - 16} ${c - 62},${G - 20} ${c - 52},${G - 16} L${c - 44},${G - 14} L${c - 44},${G} Z`, C.sneaker)}
    ${P(`M${c - 36},${G - 196} C${c - 40},${G - 220} ${c - 16},${G - 230} ${c + 8},${G - 228} C${c + 30},${G - 226} ${c + 36},${G - 210} ${c + 34},${G - 190} L${c + 30},${G - 92} L${c - 30},${G - 92} Z`, C.yellow)}
    ${L(`M${c - 2},${G - 232} L${c - 2},${G - 246}`, C.skin, 15)}
    <circle cx="${c - 4}" cy="${G - 268}" r="27" fill="${C.skin}"/>
    <circle cx="${c - 32}" cy="${G - 262}" r="7" fill="${C.skin}"/>
    ${P(`M${c + 22},${G - 268} C${c + 30},${G - 300} ${c - 20},${G - 310} ${c - 30},${G - 282} C${c - 22},${G - 286} ${c - 10},${G - 288} ${c + 2},${G - 284} C${c + 8},${G - 278} ${c + 14},${G - 272} ${c + 22},${G - 268} Z`, C.hair)}
    <circle cx="${c + 18}" cy="${G - 296}" r="13" fill="${C.hair}"/>
    <circle class="blink" cx="${c - 18}" cy="${G - 270}" r="3.4" fill="${C.ink}"/>
    <circle cx="${c - 20}" cy="${G - 257}" r="4.5" fill="#F29C9C" opacity=".55"/>
    ${L(`M${c - 24},${G - 252} Q${c - 18},${G - 247} ${c - 12},${G - 252}`, "#8A4632", 3)}
    <g class="carer-arm">
      ${L(`M${c - 24},${G - 206} L${c - 44},${G - 156} L${c - 74},${G - 138}`, "#F0B532", 23)}
      <circle cx="${c - 78}" cy="${G - 136}" r="10" fill="${C.skin}"/>
    </g>
  </g>`;
}
function benchCat(x: number) {
  const y = G - 90;
  return `<g class="bcat">
    <g class="bc-tail">${L(`M${x + 18},${y - 6} C${x + 44},${y - 10} ${x + 46},${y - 44} ${x + 30},${y - 52}`, "#2A2B33", 9)}</g>
    ${P(`M${x - 22},${y} C${x - 26},${y - 30} ${x - 14},${y - 56} ${x},${y - 56} C${x + 16},${y - 56} ${x + 26},${y - 30} ${x + 22},${y} Z`, "#2A2B33")}
    <circle cx="${x - 2}" cy="${y - 66}" r="20" fill="#2A2B33"/>
    ${P(`M${x - 20},${y - 74} L${x - 18},${y - 96} L${x - 4},${y - 82} Z M${x + 14},${y - 76} L${x + 16},${y - 98} L${x + 2},${y - 84} Z`, "#2A2B33")}
    <ellipse class="blink" cx="${x - 10}" cy="${y - 68}" rx="3.5" ry="4" fill="${C.yellow}"/><ellipse class="blink" cx="${x + 6}" cy="${y - 68}" rx="3.5" ry="4" fill="${C.yellow}"/>
  </g>`;
}
function cafe(x: number) {
  const w = 410, h = 280, l = x - w / 2;
  let awning = "";
  for (let i = 0; i < 8; i++) {
    const ax = l - 12 + i * 54;
    awning += P(`M${ax},${G - h + 42} L${ax + 54},${G - h + 42} L${ax + 54},${G - h + 78} Q${ax + 27},${G - h + 100} ${ax},${G - h + 78} Z`, i % 2 ? "#fff" : C.yellow);
  }
  return `<g>
    <rect x="${l}" y="${G - h}" width="${w}" height="${h}" fill="${C.wall}"/>
    <text x="${x}" y="${G - h + 30}" text-anchor="middle" class="svg-label">café</text>
    ${awning}
    <rect class="window" x="${l + 34}" y="${G - 156}" width="196" height="110" rx="10" fill="#F1E6D2"/>
    <path d="M${l + 272},${G} L${l + 272},${G - 158} L${l + 356},${G - 158} L${l + 356},${G} Z" fill="${C.blue}"/>
    <circle cx="${l + 342}" cy="${G - 78}" r="5" fill="${C.yellow}"/>
    <rect x="${l + 40}" y="${G - 52}" width="70" height="8" rx="4" fill="#CDB896"/><rect x="${l + 71}" y="${G - 46}" width="8" height="46" fill="#CDB896"/>
    ${P(`M${l + 58},${G - 72} L${l + 82},${G - 72} L${l + 79},${G - 52} L${l + 61},${G - 52} Z`, "#fff")}
    ${L(`M${l + 66},${G - 80} q-5,-8 0,-14 q5,-6 0,-12 M${l + 75},${G - 80} q-5,-8 0,-14 q5,-6 0,-12`, "#C9BBA3", 3, `class="steam"`)}
  </g>`;
}
function signpost(x: number, label: string) {
  return `<g>${L(`M${x},${G} L${x},${G - 172}`, C.post, 8)}
    ${P(`M${x - 10},${G - 200} L${x + 112},${G - 200} L${x + 132},${G - 178} L${x + 112},${G - 156} L${x - 10},${G - 156} Z`, "#fff")}
    <text x="${x + 52}" y="${G - 170}" text-anchor="middle" class="svg-label svg-label--sm">${label}</text></g>`;
}
const hydrant = (x: number) =>
  `<g fill="${C.blue}"><rect x="${x - 14}" y="${G - 56}" width="28" height="56" rx="6"/><circle cx="${x}" cy="${G - 58}" r="14"/><rect x="${x - 22}" y="${G - 44}" width="44" height="10" rx="5"/></g>`;
const cloud = (x: number, y: number, k: number) =>
  `<g class="cloud" data-x="${x}" data-y="${y}" data-k="${k}" transform="translate(${x},${y}) scale(${k})">${P("M0,0 C-6,-24 22,-34 34,-20 C42,-44 80,-42 84,-14 C106,-18 112,8 92,12 L6,12 C-10,12 -12,2 0,0 Z", "#fff", `opacity=".9"`)}</g>`;

function hills() {
  let d = `M-400,${G - 40}`;
  for (let x = -400; x < 4200; x += 320) d += ` C${x + 90},${G - 180} ${x + 230},${G - 180} ${x + 320},${G - 60}`;
  d += ` L4200,${G} L-400,${G} Z`;
  let trees = "";
  for (let x = -200; x < 4100; x += 240) {
    const k = 0.4 + ((x * 7) % 5) * 0.05;
    trees += `<g transform="translate(${x},${G - 96}) scale(${k})">${L("M0,0 L0,-110", C.farTree, 12)}<circle cx="0" cy="-160" r="62" fill="${C.farTree}"/></g>`;
  }
  return P(d, C.far) + trees;
}
function tufts() {
  let d = "";
  for (let x = -200; x < WORLD * 1.4 + 1800; x += 120 + ((x * 13) % 90)) {
    const y = 790 + ((x * 7) % 12);
    d += `M${x},${y} q2,-14 7,-19 M${x + 6},${y} q1,-10 -3,-15 M${x + 11},${y} q4,-9 10,-12 `;
  }
  return L(d, "#D4C4A6", 3.5);
}

// ======================================================================================
// Pop-ups (screen coordinates, never mirrored)
// ======================================================================================

const tag = () => `<g class="pop-tag" opacity="0" filter="url(#soft)">
  <rect x="-156" y="-44" width="312" height="88" rx="44" fill="#fff"/>
  <circle cx="-108" cy="0" r="26" fill="${C.blue}"/>${heart(-108, 2, 1, "#fff")}
  <text x="-68" y="-6" class="svg-label">Maya · Caretaker</text>
  <text x="-68" y="22" class="svg-label svg-label--muted">Loves dogs and cats</text>
  <path d="M-12,42 L0,58 L12,42 Z" fill="#fff"/>
</g>`;
const planCard = () => `<g class="pop-plan" opacity="0" filter="url(#soft)">
  <rect x="0" y="0" width="420" height="160" rx="30" fill="#fff"/>
  <rect x="30" y="34" width="62" height="62" rx="14" fill="${C.cream}"/>
  <path d="M30,54 L92,54 L92,48 C92,40 86,34 78,34 L44,34 C36,34 30,40 30,48 Z" fill="${C.blue}"/>
  <text x="61" y="86" text-anchor="middle" class="svg-label">12</text>
  <text x="114" y="58" class="svg-label">Playdate at the park</text>
  <text x="114" y="88" class="svg-label svg-label--muted">Sat · 5:00 PM · Koregaon Park</text>
  <g class="chip-proposed"><rect x="114" y="106" width="176" height="34" rx="17" fill="#FFF0CA"/><text x="132" y="129" class="svg-label svg-label--sm">Needs your reply</text></g>
  <g class="chip-confirmed" opacity="0"><rect x="114" y="106" width="150" height="34" rx="17" fill="${C.blue}"/>
    ${L("M132,123 L139,130 L152,115", "#fff", 3.5)}<text x="160" y="129" class="svg-label svg-label--sm" fill="#fff">Confirmed</text></g>
</g>`;
const polaroid = () => `<g class="pop-photo" opacity="0" filter="url(#soft)">
  <rect x="0" y="0" width="250" height="296" rx="10" fill="#fff"/>
  <rect x="18" y="18" width="214" height="196" rx="4" fill="#FFE2B0"/>
  <circle cx="178" cy="72" r="26" fill="${C.yellow}"/>
  <path d="M18,176 C70,150 120,170 160,158 C190,150 214,160 232,168 L232,214 L18,214 Z" fill="#F7D99E"/>
  <g transform="translate(40,252) scale(.9)">
    <circle cx="82" cy="-128" r="31" fill="#fff"/><ellipse cx="110" cy="-115" rx="24" ry="16" fill="#fff"/>
    <ellipse cx="88" cy="-137" rx="15" ry="13" fill="${C.patch}"/><ellipse cx="93" cy="-134" rx="5" ry="5.5" fill="${C.ink}"/>
    <ellipse cx="131" cy="-120" rx="7.5" ry="6.5" fill="${C.ink}"/>
    ${P("M103,-106 C100,-88 107,-79 115,-81 C122,-83 124,-94 117,-106 Z", C.tongue)}
    ${P("M60,-152 C64,-170 86,-170 90,-156 C94,-142 88,-128 80,-120 C74,-132 64,-140 60,-152 Z", C.patch)}
  </g>
  <text x="22" y="250" class="svg-label">Evening walk</text>
  <text x="22" y="278" class="svg-label svg-label--muted">42 min · 2.4 km · Cairo</text>
</g>`;
const hearts = () => [0, 1, 2].map((i) => heart(0, 0, 1.6, i === 1 ? C.yellow : C.blue, "pop-heart")).join("");

// ======================================================================================

export function initWalk(reduced: boolean) {
  const svg = document.getElementById("walk-svg") as unknown as SVGSVGElement;
  const stage = document.querySelector(".walk__stage") as HTMLElement;

  const CARER = 2240, PAL_DOG = 3670, PAL_OWNER = 3940, CAFE = 4170, HOME = 6420, PAL_K = 0.9;

  let scenery = "";
  scenery += house(250, "ilovepets") + bush(520, 130) + tree(700, 1.05) + lamp(980) + roundTree(1220, 1);
  scenery += fence(1340, 300) + bush(1760, 110) + tree(1920, 1.15, C.treeHi) + bench(CARER) + benchCat(CARER + 58) + carer(CARER);
  scenery += lamp(2520) + roundTree(2760, 1.1) + signpost(2980, "Park") + bush(3180, 150) + tree(3380, 1.2);
  scenery += hydrant(3540) + tree(4460, 1.0, C.treeHi) + cafe(CAFE) + lamp(4560) + bush(4760, 120) + roundTree(4980, 0.95);
  scenery += fence(5150, 340) + tree(5620, 1.15) + lamp(5900) + bush(6120, 110) + house(HOME) + tree(6720, 1.0, C.treeHi);

  const stars = [[180, 56], [420, 70], [760, 150], [980, 60], [1240, 130], [1460, 90], [880, 230], [1320, 250]];
  svg.innerHTML = `
    <defs><filter id="soft" x="-30%" y="-30%" width="160%" height="170%"><feDropShadow dx="0" dy="12" stdDeviation="16" flood-color="#141511" flood-opacity=".14"/></filter></defs>
    <g class="stars" opacity="0">${stars.map(([x, y]) => P(`M${x},${y - 9} L${x + 2.5},${y - 2.5} L${x + 9},${y} L${x + 2.5},${y + 2.5} L${x},${y + 9} L${x - 2.5},${y + 2.5} L${x - 9},${y} L${x - 2.5},${y - 2.5} Z`, C.yellow)).join("")}</g>
    <g class="sun"><circle r="86" fill="${C.yellow}" opacity=".18"/><circle r="54" fill="${C.yellow}"/></g>
    <g class="clouds">${cloud(200, 70, 1.2)}${cloud(760, 48, 0.85)}${cloud(1180, 96, 1.05)}${cloud(1650, 62, 1.3)}${cloud(2150, 40, 0.8)}${cloud(2600, 86, 1.1)}</g>
    <g class="sky-birds">${[0, 1, 2].map(() => `<g class="sky-bird">${L("M-14,0 Q-7,-9 0,0 Q7,-9 14,0", "#9C927F", 3)}</g>`).join("")}</g>
    <g class="far">${hills()}</g>
    <rect x="-600" y="${G}" width="2800" height="240" fill="${C.ground}"/>
    <rect x="-600" y="${G}" width="2800" height="14" fill="${C.path}"/>
    <g class="world">${scenery}</g>
    <line class="kerb" x1="-600" x2="2200" y1="${G + 52}" y2="${G + 52}" stroke="#DCCDB2" stroke-width="5" stroke-dasharray="70 46" stroke-linecap="round"/>
    <g class="pal">
      <g class="pal-dog-wrap"><g class="pal-dog"></g></g>
      <path class="pal-leash" fill="none" stroke="${C.yellow}" stroke-width="5" stroke-linecap="round"/>
      <g class="pal-owner-wrap"><g class="pal-owner"></g></g>
    </g>
    <g class="actors">
      <g class="me" transform="translate(${ME_X},${G})"></g>
      <path class="leash" fill="none" stroke="${C.blue}" stroke-width="5" stroke-linecap="round"/>
      <g class="dog" transform="translate(${DOG_X},${G})"></g>
    </g>
    <g class="front">${tufts()}</g>
    <g class="overlays">
      <g class="hearts">${hearts()}</g>
      <g class="tag-wrap">${tag()}</g>
      <g transform="translate(${ME_X - 90},220)">${planCard()}</g>
      <g transform="translate(${DOG_X + 30},214) rotate(-5)">${polaroid()}</g>
    </g>`;

  const $ = <T extends Element = SVGElement>(c: string) => svg.querySelector(c) as unknown as T;
  const poseMe = createWalker($(".me"), {
    cap: C.blue, brim: C.blueDeep, sweater: C.sweater, sweaterShade: C.sweaterShade,
    trousers: C.trousers, trousersFar: C.trousersFar, socks: C.yellow, hair: "pony", badge: C.yellow, pack: true,
  });
  const poseDog = createDog($(".dog"), { patch: C.patch, patchDeep: C.patchDeep, collar: C.blue, tag: C.yellow });
  const posePal = createDog($(".pal-dog"), { patch: "#8C5A3A", patchDeep: "#6E4329", collar: C.yellow, tag: C.blue });
  const posePalOwner = createWalker($(".pal-owner"), {
    cap: C.yellow, brim: "#E9AE22", sweater: "#DCE9FF", sweaterShade: "#C5D7F5",
    trousers: "#3A3D36", trousersFar: "#2A2C27", socks: C.blue, hair: "short", badge: C.blue, pack: false,
  });
  const world = $(".world"), far = $(".far"), front = $(".front"), kerb = $(".kerb");
  const actors = $(".actors"), leash = $(".leash"), sun = $(".sun"), starsEl = $(".stars");
  const pal = $(".pal"), palLeash = $(".pal-leash"), palDogWrap = $(".pal-dog-wrap"), palOwnerWrap = $(".pal-owner-wrap");
  const heartsEl = $(".hearts"), tagWrap = $(".tag-wrap");
  const clouds = Array.from(svg.querySelectorAll<SVGGElement>(".cloud"));
  const skyBirds = Array.from(svg.querySelectorAll<SVGGElement>(".sky-bird"));
  const glows = svg.querySelectorAll(".glow");
  const windows = svg.querySelectorAll(".window");
  const carerArm = $(".carer-arm");

  // small loops that run whatever the scroll does
  gsap.to(svg.querySelectorAll(".bc-tail"), { rotation: 10, transformOrigin: "0% 90%", duration: 1.6, ease: "sine.inOut", yoyo: true, repeat: -1 });
  gsap.to(svg.querySelectorAll(".steam"), { y: -6, opacity: 0.2, duration: 1.6, ease: "sine.inOut", yoyo: true, repeat: -1 });
  svg.querySelectorAll(".blink").forEach((eye) =>
    gsap.timeline({ repeat: -1, repeatDelay: gsap.utils.random(2.6, 5), delay: gsap.utils.random(0, 3) })
      .to(eye, { scaleY: 0.1, transformOrigin: "50% 50%", duration: 0.08, yoyo: true, repeat: 1 }));
  svg.querySelectorAll(".sway").forEach((t, i) =>
    gsap.to(t, { rotation: 1.2, transformOrigin: "50% 100%", duration: 3 + (i % 3), ease: "sine.inOut", yoyo: true, repeat: -1 }));
  // Cairo blinks too (his eye is redrawn by pose, so blink via scale on a wrapper-free attribute)
  const dogEyes = svg.querySelectorAll(".deye");
  dogEyes.forEach((eye) => gsap.timeline({ repeat: -1, repeatDelay: gsap.utils.random(2.5, 4.5) })
    .to(eye, { attr: { ry: 0.6 }, duration: 0.07, yoyo: true, repeat: 1 }));

  // chapter pop-ups
  const wave = gsap.timeline({ paused: true, repeat: -1, repeatDelay: 0.5 })
    .to(carerArm, { rotation: 118, transformOrigin: "100% 0%", duration: 0.45, ease: "back.out(1.6)" })
    .to(carerArm, { rotation: 98, duration: 0.22, ease: "sine.inOut", yoyo: true, repeat: 3 })
    .to(carerArm, { rotation: 0, duration: 0.5, ease: "sine.inOut" });
  const tagPop = gsap.fromTo($(".pop-tag"), { opacity: 0, scale: 0.5, y: 30, transformOrigin: "50% 100%" },
    { opacity: 1, scale: 1, y: 0, duration: 0.7, ease: "back.out(1.8)", paused: true });
  const planPop = gsap.timeline({ paused: true })
    .fromTo($(".pop-plan"), { opacity: 0, scale: 0.6, y: 40, transformOrigin: "40% 100%" }, { opacity: 1, scale: 1, y: 0, duration: 0.7, ease: "back.out(1.7)" })
    .to($(".chip-proposed"), { opacity: 0, duration: 0.25 }, "+=0.9")
    .fromTo($(".chip-confirmed"), { opacity: 0, scale: 0.7, transformOrigin: "20% 50%" }, { opacity: 1, scale: 1, duration: 0.5, ease: "back.out(2.5)" }, "<");
  const flash = document.createElement("div");
  flash.className = "walk__flash";
  stage.appendChild(flash);
  const photoPop = gsap.timeline({ paused: true })
    .fromTo(flash, { opacity: 0 }, { opacity: 0.85, duration: 0.08 })
    .to(flash, { opacity: 0, duration: 0.6, ease: "power2.out" })
    .fromTo($(".pop-photo"), { opacity: 0, scale: 0.4, rotation: 12, y: 60, transformOrigin: "50% 100%" }, { opacity: 1, scale: 1, rotation: 0, y: 0, duration: 0.9, ease: "elastic.out(1, 0.6)" }, 0.05);
  const heartEls = Array.from(svg.querySelectorAll(".pop-heart"));
  const heartLoop = gsap.timeline({ paused: true, repeat: -1 });
  heartEls.forEach((h, i) => heartLoop.fromTo(h, { opacity: 0, scale: 0.3, x: 0, y: 0, transformOrigin: "50% 50%" },
    { keyframes: [{ opacity: 1, scale: 1.1, y: -30, duration: 0.5, ease: "back.out(2)" }, { opacity: 0, y: -120, x: (i - 1) * 28, scale: 0.8, duration: 1.1, ease: "sine.in" }] }, i * 0.45));

  type Zone = { from: number; to: number; on: () => void; off: () => void; active?: boolean };
  const zones: Zone[] = [
    { from: 820, to: 1520, on: () => { wave.play(); tagPop.play(); }, off: () => { wave.pause(); gsap.to(carerArm, { rotation: 0, duration: 0.4 }); tagPop.reverse(); } },
    { from: 2140, to: 2760, on: () => heartLoop.play(), off: () => { heartLoop.pause(); gsap.to(heartEls, { opacity: 0, duration: 0.3 }); } },
    { from: 3020, to: 3760, on: () => planPop.restart(), off: () => planPop.reverse() },
    { from: 4060, to: 4820, on: () => photoPop.restart(), off: () => { photoPop.pause(); gsap.to($(".pop-photo"), { opacity: 0, y: -30, duration: 0.4 }); } },
  ];

  const chapters = Array.from(document.querySelectorAll<HTMLElement>(".chapter"));
  const sky = gsap.utils.interpolate(["#F7F0E4", "#F7F0E4", "#F9EEDB", "#FCE8C8", "#FBDFB8", "#F7D6B8", "#DFE5F4"]);
  const windowTint = gsap.utils.interpolate(["#F1E6D2", "#FFD36B"]);

  let target = 0;
  const st = ScrollTrigger.create({
    trigger: ".walk", start: "top top", end: "bottom bottom",
    onUpdate: (self) => { target = self.progress * WORLD; },
  });

  let dist = 0, walked = 0, dogPhase = 0, amp = 0, facing = 1, last = performance.now() / 1000, chapter = -1;
  let flipTween: gsap.core.Tween | null = null;
  const flipState = { v: 1 };

  function frame() {
    const now = performance.now() / 1000;
    const dt = Math.min(0.05, now - last);
    last = now;
    const prev = dist;
    dist = reduced ? target : dist + (target - dist) * (1 - Math.exp(-dt * 6));
    const delta = dist - prev;
    const speed = Math.abs(delta) / Math.max(dt, 1e-3);
    amp += (Math.min(1, speed / 240) - amp) * (1 - Math.exp(-dt * (speed > 20 ? 7 : 3.5)));
    walked += Math.abs(delta);
    dogPhase += (Math.abs(delta) / 165) * Math.PI * 2;

    if (speed > 40) {
      const dir = delta > 0 ? 1 : -1;
      if (dir !== facing) {
        facing = dir;
        flipTween?.kill();
        flipTween = gsap.to(flipState, { v: dir, duration: 0.55, ease: "power3.inOut" });
      }
    }
    const p = dist / WORLD;

    world.setAttribute("transform", `translate(${n(-dist)},0)`);
    pal.setAttribute("transform", `translate(${n(-dist)},0)`);
    far.setAttribute("transform", `translate(${n(-dist * 0.32)},0)`);
    front.setAttribute("transform", `translate(${n(-dist * 1.35)},0)`);
    kerb.setAttribute("stroke-dashoffset", n(dist % 116));
    clouds.forEach((c) => {
      const k = Number(c.dataset.k);
      const x = ((Number(c.dataset.x) - dist * 0.12 - now * 6 * k) % 2400 + 2400) % 2400 - 300;
      c.setAttribute("transform", `translate(${n(x)},${c.dataset.y}) scale(${k})`);
    });
    skyBirds.forEach((b, i) => {
      const x = ((now * (46 + i * 9) + i * 700 - dist * 0.2) % 2200 + 2200) % 2200 - 300;
      const y = 54 + i * 26 + Math.sin(now * 1.3 + i) * 8;
      b.setAttribute("transform", `translate(${n(x)},${n(y)}) scale(1,${(0.35 + 0.65 * Math.abs(Math.sin(now * 6 + i))).toFixed(2)})`);
    });

    // daylight
    stage.style.setProperty("--sky", sky(clamp01(p)));
    sun.setAttribute("transform", `translate(${n(1340 - p * 470)},${n(200 + p * p * 420)})`);
    starsEl.setAttribute("opacity", smooth(0.86, 1, p).toFixed(3));
    const dusk = smooth(0.74, 0.95, p);
    glows.forEach((g) => g.setAttribute("opacity", (dusk * 0.35).toFixed(3)));
    windows.forEach((w) => w.setAttribute("fill", windowTint(dusk)));

    // Anjali and Cairo
    const meet = smooth(2120, 2300, dist) * (1 - smooth(2420, 2600, dist));
    const hand = poseMe(walked / WALK_CYCLE, amp, now);
    const ring = poseDog(dogPhase, amp, now, meet);
    const h = { x: ME_X + hand.x, y: G + hand.y }, r = { x: DOG_X + ring.x, y: G + ring.y };
    const sag = 60 - 34 * amp + 6 * Math.sin(now * 2.1) + 8 * amp * Math.sin(dogPhase * 2);
    leash.setAttribute("d", `M${n(h.x)},${n(h.y)} Q${n((h.x + r.x) / 2)},${n(Math.max(h.y, r.y) + sag)} ${n(r.x)},${n(r.y)}`);
    actors.setAttribute("transform", `translate(${PAIR_MID},0) scale(${flipState.v.toFixed(3)},1) translate(${-PAIR_MID},0)`);

    // the playmate pair waits facing us, a step further back
    const base = G - 12;
    palDogWrap.setAttribute("transform", `translate(${PAL_DOG},${base}) scale(${-PAL_K},${PAL_K})`);
    palOwnerWrap.setAttribute("transform", `translate(${PAL_OWNER},${base}) scale(${-PAL_K},${PAL_K})`);
    const palHand = posePalOwner(0, 0, now + 1.3);
    const palRing = posePal(0, 0, now + 0.7, meet);
    const ph = { x: PAL_OWNER - palHand.x * PAL_K, y: base + palHand.y * PAL_K };
    const pr = { x: PAL_DOG - palRing.x * PAL_K, y: base + palRing.y * PAL_K };
    palLeash.setAttribute("d", `M${n(ph.x)},${n(ph.y)} Q${n((ph.x + pr.x) / 2)},${n(Math.max(ph.y, pr.y) + 50)} ${n(pr.x)},${n(pr.y)}`);
    heartsEl.setAttribute("transform", `translate(${n((DOG_X + 140 + PAL_DOG - dist - 126) / 2)},${G - 230})`);
    tagWrap.setAttribute("transform", `translate(${n(CARER - 60 - dist)},${G - 380})`);

    // chapters and pop-ups
    let c = 0;
    CHAPTERS.forEach((start, i) => { if (dist >= start - 1) c = i; });
    const gap = c < CHAPTERS.length - 1 && dist > CHAPTERS[c + 1] - 130;
    const active = gap ? -1 : c;
    if (active !== chapter) {
      chapters.forEach((el, i) => {
        el.classList.toggle("is-active", i === active);
        el.classList.toggle("is-past", i < c || (i === c && gap));
      });
      chapter = active;
    }
    zones.forEach((z) => {
      const inside = dist >= z.from && dist <= z.to;
      if (inside && !z.active) { z.active = true; z.on(); }
      else if (!inside && z.active) { z.active = false; z.off(); }
    });
  }

  gsap.ticker.add(frame);
  frame();
  return st;
}
