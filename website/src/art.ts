/*
 * The app's line illustrations (app/src/main/res/drawable/welcome_art.xml and roles_art.xml),
 * split into named parts so GSAP can move each animal on its own.
 */
import { gsap } from "gsap";

export const INK = "#141511";
export const YELLOW = "#FFC535";
export const BLUE = "#0065EF";
export const CREAM = "#FCF5E9";
export const PAW_TINT = "#EAE1D3";
export const TONGUE = "#F2899A";
export const PAD = "#F6AAB6";

export const line = (d: string, w: number, cls = "", color = INK) =>
  `<path ${cls ? `class="${cls}" ` : ""}d="${d}" fill="none" stroke="${color}" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round"/>`;
export const fill = (d: string, color: string, cls = "") =>
  `<path ${cls ? `class="${cls}" ` : ""}d="${d}" fill="${color}"/>`;

export const P = {
  paw: "M12,25 C12,20 20,13 23,13 C28,13 36,21 35,26 C33,32 27,28 23,28 C19,28 12,33 12,25z M7,16 a3.7,5 0 1,0 0,-10 a3.7,5 0 1,0 0,10 M16,10 a3.7,5 0 1,0 0,-10 a3.7,5 0 1,0 0,10 M27,10 a3.7,5 0 1,0 0,-10 a3.7,5 0 1,0 0,10 M37,17 a3.7,5 0 1,0 0,-10 a3.7,5 0 1,0 0,10",
  birdBody: "M251,35 Q258,78 291,78 Q305,76 320,72 M311,75 L304,69 M315,79 L309,75 M255,36 L248,31 L256,33 M254,32 L247,26 L255,28 Q259,30 259,34",
  birdWing: "M279,45 Q271,28 275,22 C280,12 292,23 298,33 C304,41 314,37 322,35 Q324,45 312,49 Q318,51 304,57 Q307,58 291,63",
  birdEye: "M262,39 a2.4,2.4 0 1,0 0,-4.8 a2.4,2.4 0 1,0 0,4.8",
  birdSpot: "M274,59 C267,47 278,49 283,52 C293,59 299,66 293,71 C285,76 278,68 274,59z",
  trail: "M313,103 C337,123 376,123 374,106 C372,91 354,97 355,115 C356,129 376,142 405,143",
  dog: "M86,257 C79,247 101,201 121,177 C132,163 149,144 155,146 C160,149 149,169 146,180 C163,174 176,168 185,178 C197,189 198,205 217,202 C226,199 232,201 239,207 C237,224 243,231 231,240 C214,251 185,249 181,266 C179,277 192,308 200,330 C215,371 223,409 222,420 M158,176 C164,164 177,149 184,148 C187,152 180,166 176,173 M105,260 C97,281 86,296 77,316 M198,375 C194,398 191,409 182,419 M193,400 Q196,414 201,418",
  dogEye: "M188,204 C194,202 197,217 191,218 C185,220 183,206 188,204z",
  dogNose: "M230,201 C246,197 248,210 240,212 C231,215 222,205 230,201z",
  tongue: "M211,248 C209,262 213,271 220,271 C227,271 231,262 228,242z",
  tongueEdge: "M211,248 C209,262 213,271 220,271 C227,271 231,262 228,242",
  tongueCrease: "M219.5,251 Q220.5,256 219.5,262",
  catBody: "M245,396 C238,372 242,353 251,331 C260,304 243,298 250,281 Q254,265 282,254 L294,238 Q297,236 302,254 L326,266 Q339,258 343,258 C347,261 336,299 338,312 C339,335 353,349 363,372 Q374,394 363,420 M254,405 L260,420 M282,376 Q269,399 279,420 M312,420 C290,402 305,369 329,375",
  catTail: "M378,420 C411,394 409,352 400,320 C393,294 371,296 373,317 C374,333 398,372 378,395",
  catFace: "M239,262 L258,273 M234,275 L256,279 M318,289 L340,296 M316,295 L330,306 M274,285 Q278,292 283,285 Q280,293 286,294",
  catEyeL: "M269,267 C274,264 278,269 274,273 C270,278 265,271 269,267z",
  catEyeR: "M299,276 C304,273 307,280 303,284 C298,285 296,280 299,276z",
  catNose: "M280,279 Q285,275 288,280 Q288,284 282,285 Q278,284 280,279z",
  mitten: "M11,2 Q12,24 12,46 C12,62 -12,62 -12,46 L-12,4",
  bowl: "M19,322 H107 M22,334 C9,347 4,362 6,379 C8,400 25,418 47,420 H100 C126,419 144,397 144,373 C144,356 136,344 124,333",
  water: "M15,346 C25,350 35,339 47,344 Q57,350 69,345 Q79,341 89,345 Q99,350 110,345 Q123,342 134,346",
  fishFill: "M43,387 Q57,390 64,399 L69,390 C85,396 101,382 103,372 C95,362 80,364 69,375 L59,383 Q43,371 43,387z",
  fishLine: "M43,384 Q49,386 54,389 Q47,397 48,400 Q55,404 64,393 C78,399 98,387 103,373 C95,362 81,364 66,376 L59,383 Q46,375 43,380z M68,374 L62,368 Q69,361 78,367 M79,394 Q80,401 72,402 M82,370 Q79,383 91,387 M70,379 L73,388 M77,375 L80,384",
  fishEye: "M91,370 a2.7,2.7 0 1,0 0,5.4 a2.7,2.7 0 1,0 0,-5.4",
  ground: "M7,418 H35 M111,421 H266 M271,421 H313 M377,421 H412",
  turtleHead: "M8,63 C1,59 1,44 9,42 C19,38 25,51 28,62 Q33,66 34,72 M12,61 Q17,62 20,59",
  turtleEye: "M13,50 a2.5,2.5 0 1,0 0,5 a2.5,2.5 0 1,0 0,-5",
  turtleShell: "M30,68 Q47,40 65,43 Q85,45 92,70 L102,72 Q96,78 88,78 M30,68 Q48,87 91,73 M34,76 Q50,91 87,80 M45,52 L57,61 L72,61 L81,50 M57,61 L53,77 M72,61 L78,76",
  turtleFront: "M41,81 L36,94 L48,94 L56,85",
  turtleBack: "M75,85 L83,94 H94 L88,80",
};

// ---- part builders (all in the welcome art's own coordinates) ----

const bird = () => `
  <g class="a-bird"><g class="a-bird-bob">
    ${line(P.birdWing, 3.4, "a-bird-wing")}
    ${line(P.birdBody, 3.4)}
    ${fill(P.birdEye, INK)}
    ${fill(P.birdSpot, YELLOW)}
  </g></g>`;

const dog = () => `
  <g class="a-dog-tongue">
    ${fill(P.tongue, TONGUE)}${line(P.tongueEdge, 3)}${line(P.tongueCrease, 2.2, "", "rgba(20,21,17,.7)")}
  </g>
  ${line(P.dog, 4.5)}
  ${fill(P.dogEye, INK, "a-blink a-dog-eye")}
  ${fill(P.dogNose, INK)}`;

const cat = () => `
  ${line(P.catTail, 4.3, "a-cat-tail")}
  ${line(P.catBody, 4.3)}
  ${line(P.catFace, 3)}
  ${fill(P.catEyeL, INK, "a-blink a-cat-eye")}
  ${fill(P.catEyeR, INK, "a-blink a-cat-eye")}
  ${fill(P.catNose, INK)}
  <g transform="translate(268,372)"><g class="a-cat-arm" opacity="0">
    <path d="${P.mitten}" fill="${CREAM}" stroke="${INK}" stroke-width="4.3" stroke-linecap="round" stroke-linejoin="round"/>
    <ellipse cx="0" cy="42" rx="6.5" ry="5" fill="${PAD}"/>
    <circle cx="-6" cy="51" r="2.4" fill="${PAD}"/><circle cx="0" cy="53.5" r="2.4" fill="${PAD}"/><circle cx="6" cy="51" r="2.4" fill="${PAD}"/>
  </g></g>`;

const bowl = () => `
  ${line(P.bowl, 3.7)}
  ${line(P.water, 3.7, "a-water")}
  <g class="a-fish">${fill(P.fishFill, YELLOW)}${line(P.fishLine, 3.1)}${fill(P.fishEye, INK)}</g>
  <circle class="a-bob" cx="33" cy="365" r="5" fill="none" stroke="${INK}" stroke-width="3.1"/>
  <circle class="a-bob" cx="118" cy="398" r="5" fill="none" stroke="${INK}" stroke-width="3.1"/>
  <g class="a-rise-wrap">${[0, 1, 2].map(() => `<circle class="a-rise" cx="106" cy="368" r="2.4" fill="none" stroke="${INK}" stroke-width="1.8" opacity="0"/>`).join("")}</g>`;

const paw = (x: number, y: number, s: number) =>
  `<g transform="translate(${x},${y}) scale(${s})"><path class="a-paw" d="${P.paw}" fill="${PAW_TINT}"/></g>`;

export function welcomeArt(): string {
  return `<svg viewBox="0 0 422 434" xmlns="http://www.w3.org/2000/svg">
    <g class="a-paws">${paw(28, 0, 0.93)}${paw(355, 0, 0.88)}${paw(357, 182, 0.87)}</g>
    <g transform="translate(7,14)">${bird()}</g>
    ${line(P.trail, 2.5, "a-trail")}
    <g class="a-dog" transform="translate(1,0)"><g class="a-rise-in">${dog()}</g></g>
    <g class="a-cat"><g class="a-rise-in">${cat()}</g></g>
    <g class="a-bowl" transform="translate(0,-3)"><g class="a-rise-in">${bowl()}</g></g>
    ${line(P.ground, 3.8, "a-ground")}
  </svg>`;
}

const turtle = () => `
  <g class="a-turtle-front">${line(P.turtleFront, 3.1)}</g>
  <g class="a-turtle-back">${line(P.turtleBack, 3.1)}</g>
  <g class="a-turtle-body">
    ${line(P.turtleShell, 3.1)}
    <g class="a-turtle-head">${line(P.turtleHead, 3.1)}${fill(P.turtleEye, INK, "a-blink")}</g>
  </g>`;

const ring = (cx: number, cy: number, r: number, color: string) =>
  `<circle class="a-ring" cx="${cx}" cy="${cy}" r="${r}" fill="none" stroke="${color}" stroke-width="2.8" stroke-linecap="round" transform="rotate(-90 ${cx} ${cy})"/>`;

const sparks = (d: string) => line(d, 2.5, "a-sparks", BLUE);

export function petsArt(): string {
  return `<svg viewBox="0 0 408 408" xmlns="http://www.w3.org/2000/svg">
    <defs>
      <clipPath id="clip-cat"><circle cx="331" cy="101" r="67"/></clipPath>
      <clipPath id="clip-dog"><circle cx="193" cy="219" r="83"/></clipPath>
    </defs>
    <g class="a-paws">${paw(177, 34, 0.92)}${paw(22, 186, 0.9)}${paw(201, 375, 0.85)}</g>
    ${line("M96,101 C107,123 132,137 151,125", 2.2, "a-trail")}
    ${line("M309,254 C326,269 347,251 354,233 C362,215 375,206 396,212", 2, "a-trail", YELLOW)}

    <g class="a-bubble" data-delay="0">
      ${ring(193, 219, 83, BLUE)}
      <g class="a-bubble-in" clip-path="url(#clip-dog)"><g transform="translate(63,63) scale(0.76)">${dog()}</g></g>
      ${sparks("M219,188 L220,175 M228,194 L238,184 M236,205 L250,200")}
    </g>
    <g class="a-bubble" data-delay="1">
      ${ring(74, 70, 61, YELLOW)}
      <g class="a-bubble-in"><g transform="translate(-258,15) scale(1.17)">${bird()}</g></g>
      ${sparks("M38,50 L31,47 M42,45 L36,37")}
    </g>
    <g class="a-bubble" data-delay="2">
      ${ring(331, 101, 67, YELLOW)}
      <g class="a-bubble-in" clip-path="url(#clip-cat)"><g transform="translate(124,-114) scale(0.66)">${cat()}</g></g>
      ${sparks("M350,63 L354,54 M361,68 L367,61 M365,76 L375,74")}
    </g>
    <g class="a-bubble" data-delay="3">
      ${ring(64, 327, 60, BLUE)}
      <g class="a-bubble-in"><g transform="translate(13,84) scale(0.69)">${bowl()}</g>
        <circle class="a-yb" cx="86" cy="316" r="3" fill="none" stroke="${YELLOW}" stroke-width="2"/>
        <circle class="a-yb" cx="94" cy="305" r="2.3" fill="none" stroke="${YELLOW}" stroke-width="2"/>
      </g>
    </g>
    <g class="a-bubble" data-delay="4">
      ${ring(340, 345, 55, YELLOW)}
      <g class="a-bubble-in"><g transform="translate(297,289) scale(0.83)">${turtle()}</g></g>
      ${sparks("M360,328 L365,321 M367,334 L376,332")}
    </g>
  </svg>`;
}

// ---- idle loops, scoped to one root so both illustrations can run them ----

const rand = gsap.utils.random;

export function animatePets(root: Element, opts: { delay?: number } = {}) {
  const d = opts.delay ?? 0;
  const q = gsap.utils.selector(root);

  // Bird: two quick flaps every few seconds, gentle hover in between.
  q(".a-bird-wing").forEach((wing, i) => {
    gsap.timeline({ repeat: -1, repeatDelay: 2.7, delay: d + 0.6 + i * 1.3 })
      .to(wing, { rotation: 14, scaleY: 0.15, transformOrigin: "22% 92%", duration: 0.17, ease: "sine.inOut", yoyo: true, repeat: 3 });
  });
  gsap.to(q(".a-bird-bob"), { y: -6, duration: 1.3, ease: "sine.inOut", yoyo: true, repeat: -1, delay: d });

  // Dog: tongue pops out, pants, tucks away.
  q(".a-dog-tongue").forEach((tongue, i) => {
    gsap.set(tongue, { scaleY: 0, transformOrigin: "50% 0%" });
    gsap.timeline({ repeat: -1, repeatDelay: 1.2, delay: d + 0.4 + i * 1.7 })
      .to(tongue, { scaleY: 1, duration: 0.45, ease: "back.out(2.4)" })
      .to(tongue, { scaleY: 1.12, rotation: 3, duration: 0.21, ease: "sine.inOut", yoyo: true, repeat: 17 })
      .to(tongue, { scaleY: 0, rotation: 0, duration: 0.4, ease: "sine.inOut" });
  });

  // Cat: waves a paw, swishes its tail.
  q(".a-cat-arm").forEach((arm, i) => {
    gsap.set(arm, { transformOrigin: "50% 0%" });
    gsap.timeline({ repeat: -1, repeatDelay: 3.6, delay: d + 1.6 + i * 2.2 })
      .to(arm, { opacity: 1, duration: 0.12 })
      .to(arm, { rotation: 165, duration: 0.6, ease: "back.out(1.7)" }, "<")
      .to(arm, { rotation: 178, duration: 0.15, ease: "sine.out" })
      .to(arm, { rotation: 152, duration: 0.3, ease: "sine.inOut", yoyo: true, repeat: 4 })
      .to(arm, { rotation: 0, duration: 0.6, ease: "sine.inOut" })
      .to(arm, { opacity: 0, duration: 0.1 }, "-=0.12");
  });
  gsap.to(q(".a-cat-tail"), { rotation: 4.5, transformOrigin: "17% 100%", duration: 2.2, ease: "sine.inOut", yoyo: true, repeat: -1 });

  // Blinks, each eye group on its own clock.
  q(".a-blink").forEach((eye) => {
    gsap.timeline({ repeat: -1, repeatDelay: rand(2.8, 5.2), delay: d + rand(0.5, 3) })
      .to(eye, { scaleY: 0.1, transformOrigin: "50% 50%", duration: 0.08, ease: "sine.in", yoyo: true, repeat: 1 });
  });

  // Fish and water.
  gsap.to(q(".a-fish"), { x: 4.5, duration: 2.1, ease: "sine.inOut", yoyo: true, repeat: -1 });
  gsap.to(q(".a-fish"), { y: -1.8, rotation: 4, transformOrigin: "50% 50%", duration: 1.05, ease: "sine.inOut", yoyo: true, repeat: -1 });
  gsap.to(q(".a-water"), { x: 1.6, duration: 1.5, ease: "sine.inOut", yoyo: true, repeat: -1 });
  q(".a-bob").forEach((b, i) => gsap.to(b, { y: -2.5, duration: 1.4, ease: "sine.inOut", yoyo: true, repeat: -1, delay: i * 0.7 }));
  q(".a-rise").forEach((b, i) => {
    gsap.timeline({ repeat: -1, delay: d + i * 0.8 })
      .fromTo(b, { y: 0, x: 0, scale: 0.6, opacity: 0 }, { y: -20, x: 2, scale: 1.4, duration: 2.4, ease: "none", transformOrigin: "50% 50%" })
      .to(b, { opacity: 0.8, duration: 1.2, ease: "sine.out", yoyo: true, repeat: 1 }, 0);
  });
  q(".a-yb").forEach((b, i) => {
    gsap.timeline({ repeat: -1, delay: i * 1.6 })
      .fromTo(b, { y: 6, opacity: 0 }, { y: -12, duration: 3.2, ease: "none" })
      .to(b, { opacity: 1, duration: 1.6, ease: "sine.out", yoyo: true, repeat: 1 }, 0);
  });

  // Turtle: strolls on the spot and looks up now and then.
  gsap.to(q(".a-turtle-front"), { rotation: 7, transformOrigin: "40% 0%", duration: 0.65, ease: "sine.inOut", yoyo: true, repeat: -1 });
  gsap.fromTo(q(".a-turtle-back"), { rotation: 7 }, { rotation: -7, transformOrigin: "40% 0%", duration: 0.65, ease: "sine.inOut", yoyo: true, repeat: -1 });
  gsap.to(q(".a-turtle-body"), { y: -1.4, duration: 0.65, ease: "sine.inOut", yoyo: true, repeat: -1 });
  gsap.timeline({ repeat: -1, repeatDelay: 4, delay: d + 2 })
    .to(q(".a-turtle-head"), { rotation: -16, transformOrigin: "95% 85%", duration: 0.5, ease: "power3.out" })
    .to(q(".a-turtle-head"), { rotation: 0, duration: 0.5, ease: "sine.inOut", delay: 1.4 });

  // Sparks flick outward now and then.
  q(".a-sparks").forEach((s, i) => {
    gsap.timeline({ repeat: -1, repeatDelay: 2.4 + i * 0.6, delay: d + 1 + i * 0.9 })
      .to(s, { scale: 1.25, opacity: 1, transformOrigin: "0% 100%", duration: 0.16, ease: "power2.out" })
      .to(s, { scale: 1, opacity: 0.75, duration: 0.7, ease: "sine.inOut" });
  });

  // Background paws drift.
  q(".a-paw").forEach((p, i) => gsap.to(p, { y: -3, duration: 2.8 + i * 0.4, ease: "sine.inOut", yoyo: true, repeat: -1 }));
}
