import "./style.css";
import { gsap } from "gsap";
import { ScrollTrigger } from "gsap/ScrollTrigger";
import { SplitText } from "gsap/SplitText";
import Lenis from "lenis";
import { welcomeArt, petsArt, animatePets } from "./art";
import { initWalk } from "./walk";

gsap.registerPlugin(ScrollTrigger, SplitText);

const reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
const EASE = "expo.out";

// ---------- smooth scroll ----------
let lenis: Lenis | null = null;
if (!reduced) {
  lenis = new Lenis({ lerp: 0.085, wheelMultiplier: 0.9 });
  lenis.on("scroll", ScrollTrigger.update);
  gsap.ticker.add((t) => lenis!.raf(t * 1000));
  gsap.ticker.lagSmoothing(0);
  if (import.meta.env.DEV) (window as unknown as { lenis: Lenis }).lenis = lenis;
}
document.querySelectorAll<HTMLAnchorElement>('a[href^="#"]').forEach((a) =>
  a.addEventListener("click", (e) => {
    const id = a.getAttribute("href")!;
    const el = id === "#top" ? document.body : document.querySelector(id);
    if (!el) return;
    e.preventDefault();
    lenis ? lenis.scrollTo(el as HTMLElement, { duration: 1.6, offset: id === "#top" ? 0 : -10 }) : el.scrollIntoView();
  }),
);

// ---------- illustrations ----------
const heroArt = document.getElementById("hero-art")!;
heroArt.innerHTML = welcomeArt();
const petsBox = document.getElementById("pets-art")!;
petsBox.innerHTML = petsArt();

// ---------- nav ----------
const nav = document.querySelector(".nav")!;
let lastY = 0;
ScrollTrigger.create({
  start: 0, end: "max",
  onUpdate: (self) => {
    const y = self.scroll();
    nav.classList.toggle("is-scrolled", y > 40);
    nav.classList.toggle("is-hidden", y > 400 && y > lastY + 2);
    if (y < lastY - 2) nav.classList.remove("is-hidden");
    lastY = y;
  },
});

// ---------- text helpers ----------
function splitLines(el: HTMLElement, scroll: boolean, delay = 0) {
  return SplitText.create(el, {
    type: "lines", mask: "lines", linesClass: "line-inner", autoSplit: true,
    onSplit: (self) => gsap.from(self.lines, {
      yPercent: 110, rotate: 2.5, transformOrigin: "0% 100%",
      duration: 1.25, ease: EASE, stagger: 0.09, delay,
      scrollTrigger: scroll ? { trigger: el, start: "top 85%", once: true } : undefined,
    }),
  });
}

function heroIntro() {
  const svg = heroArt.querySelector("svg")!;
  const q = gsap.utils.selector(svg);
  const trail = q(".a-trail")[0] as SVGPathElement;
  const len = trail.getTotalLength();
  gsap.set(trail, { strokeDasharray: len, strokeDashoffset: len });
  const tl = gsap.timeline({ defaults: { ease: EASE } });
  tl.from(q(".a-ground"), { scaleX: 0.3, opacity: 0, transformOrigin: "50% 50%", duration: 1.2 }, 0)
    .from(q(".a-bowl .a-rise-in"), { y: 40, opacity: 0, duration: 1.1 }, 0.1)
    .from(q(".a-dog .a-rise-in"), { y: 70, opacity: 0, duration: 1.3, ease: "back.out(1.4)" }, 0.2)
    .from(q(".a-cat .a-rise-in"), { y: 70, opacity: 0, duration: 1.3, ease: "back.out(1.4)" }, 0.35)
    .from(q(".a-bird"), { x: 120, y: -90, opacity: 0, rotation: -12, duration: 1.4, ease: "power3.out" }, 0.55)
    .to(trail, { strokeDashoffset: 0, duration: 1.1, ease: "power2.inOut" }, 1.0)
    .from(q(".a-paws > g"), { scale: 0.4, opacity: 0, transformOrigin: "50% 50%", stagger: 0.12, duration: 0.9, ease: "back.out(2)" }, 1.1);
  animatePets(svg, { delay: 1.4 });
  return tl;
}

// ---------- page intro (loader → hero) ----------
function start() {
  const loader = document.querySelector(".loader") as HTMLElement;
  const heroTitle = document.querySelector(".hero__title") as HTMLElement;
  if (reduced) {
    loader.remove();
    animatePets(heroArt.querySelector("svg")!);
    return;
  }
  const intro = gsap.timeline();
  intro
    .fromTo(".loader__mark", { scale: 0.6, opacity: 0 }, { scale: 1, opacity: 1, duration: 0.5, ease: "back.out(2.5)" })
    .to(".loader__mark", { scale: 1.18, duration: 0.18, ease: "sine.inOut", yoyo: true, repeat: 1 })
    .to(".loader__mark", { scale: 0, opacity: 0, duration: 0.35, ease: "power3.in" })
    .to(loader, { clipPath: "inset(0 0 100% 0)", duration: 1.0, ease: "expo.inOut" }, "-=0.1")
    .add(() => loader.remove())
    .add(() => { splitLines(heroTitle, false); }, "-=0.55")
    .add(heroIntro(), "-=0.5")
    .from(".hero [data-reveal]", { y: 30, opacity: 0, duration: 1.1, ease: EASE, stagger: 0.1 }, "-=1.9")
    .from(".nav > *", { y: -30, opacity: 0, duration: 1, ease: EASE, stagger: 0.08, clearProps: "transform" }, "<");
  gsap.set(loader, { clipPath: "inset(0 0 0% 0)" });
}

function scrollScenes() {
  // hero illustration eases away as you leave
  gsap.to(heroArt, { yPercent: 14, scale: 0.94, ease: "none", scrollTrigger: { trigger: ".hero", start: "top top", end: "bottom top", scrub: true } });
  gsap.to(".hero__copy", { yPercent: -12, opacity: 0.2, ease: "none", scrollTrigger: { trigger: ".hero", start: "40% top", end: "bottom top", scrub: true } });

  // headings and eyebrows outside the hero
  document.querySelectorAll<HTMLElement>("[data-split]").forEach((el) => { if (!el.closest(".hero")) splitLines(el, true); });
  document.querySelectorAll<HTMLElement>("[data-reveal]").forEach((el) => {
    if (el.closest(".hero")) return;
    gsap.from(el, { y: 34, opacity: 0, duration: 1.1, ease: EASE, scrollTrigger: { trigger: el, start: "top 88%", once: true } });
  });

  // statement: words light up with scroll
  const statement = document.querySelector<HTMLElement>("[data-words]")!;
  SplitText.create(statement, {
    type: "words", wordsClass: "word", autoSplit: true,
    onSplit: (self) => gsap.to(self.words, {
      opacity: 1, stagger: 0.1, ease: "none",
      scrollTrigger: { trigger: statement, start: "top 78%", end: "bottom 42%", scrub: 0.6 },
    }),
  });

  // cards rise in, a little out of step
  document.querySelectorAll<HTMLElement>(".roles, .steps__row").forEach((group) => {
    gsap.from(group.querySelectorAll("[data-card]"), {
      y: 110, rotate: (i) => (i % 2 ? 2.5 : -2.5), opacity: 0, duration: 1.4, ease: EASE, stagger: 0.14,
      scrollTrigger: { trigger: group, start: "top 82%", once: true },
    });
  });
  gsap.from(".role li", {
    x: -20, opacity: 0, duration: 0.9, ease: EASE, stagger: 0.06,
    scrollTrigger: { trigger: ".roles", start: "top 65%", once: true },
  });
  gsap.from(".role__icon svg", {
    scale: 0, rotate: -30, duration: 1, ease: "back.out(2.2)", stagger: 0.14,
    scrollTrigger: { trigger: ".roles", start: "top 75%", once: true },
  });
  gsap.from(".step__num", {
    scale: 0, duration: 0.9, ease: "back.out(2.6)", stagger: 0.16,
    scrollTrigger: { trigger: ".steps__row", start: "top 75%", once: true },
  });

  // dotted path between the steps draws itself
  const path = document.querySelector<SVGPathElement>(".steps__line path")!;
  const len = path.getTotalLength();
  const svgLine = path.ownerSVGElement!;
  svgLine.insertAdjacentHTML("afterbegin", `<defs><mask id="steps-mask" maskUnits="userSpaceOnUse"><path class="steps-mask" d="${path.getAttribute("d")}" fill="none" stroke="#fff" stroke-width="12" stroke-dasharray="${len}" stroke-dashoffset="${len}"/></mask></defs>`);
  path.setAttribute("mask", "url(#steps-mask)");
  gsap.to(".steps-mask", { strokeDashoffset: 0, ease: "none", scrollTrigger: { trigger: ".steps__row", start: "top 80%", end: "top 30%", scrub: 1 } });

  // pets: bubbles sweep round and pop in, then drift with scroll
  const petsSvg = petsBox.querySelector("svg")!;
  const bubbles = Array.from(petsSvg.querySelectorAll<SVGGElement>(".a-bubble"));
  const petsTl = gsap.timeline({ paused: true });
  bubbles.forEach((b, i) => {
    const ring = b.querySelector(".a-ring") as SVGCircleElement;
    const c = 2 * Math.PI * Number(ring.getAttribute("r"));
    gsap.set(ring, { strokeDasharray: c, strokeDashoffset: c });
    petsTl
      .from(b, { scale: 0.45, opacity: 0, transformOrigin: "50% 50%", duration: 1.1, ease: "back.out(1.9)" }, i * 0.13)
      .to(ring, { strokeDashoffset: 0, duration: 1.1, ease: "power3.out" }, i * 0.13)
      .from(b.querySelector(".a-bubble-in"), { scale: 0.6, opacity: 0, transformOrigin: "50% 50%", duration: 0.9, ease: "back.out(1.6)" }, i * 0.13 + 0.2);
    const sparks = b.querySelector(".a-sparks");
    if (sparks) petsTl.from(sparks, { scale: 0, opacity: 0, transformOrigin: "0% 100%", duration: 0.5, ease: "back.out(3)" }, i * 0.13 + 0.7);
    gsap.to(b, { y: -18 - (i % 3) * 14, ease: "none", scrollTrigger: { trigger: ".pets", start: "top bottom", end: "bottom top", scrub: true } });
  });
  petsSvg.querySelectorAll<SVGPathElement>(".a-trail").forEach((t) => {
    const l = t.getTotalLength();
    gsap.set(t, { strokeDasharray: l, strokeDashoffset: l });
    petsTl.to(t, { strokeDashoffset: 0, duration: 1, ease: "power2.inOut" }, 0.6);
  });
  petsTl.from(petsSvg.querySelectorAll(".a-paws > g"), { scale: 0, opacity: 0, transformOrigin: "50% 50%", stagger: 0.1, duration: 0.8, ease: "back.out(2)" }, 0.8);
  ScrollTrigger.create({ trigger: ".pets", start: "top 70%", once: true, onEnter: () => { petsTl.play(); animatePets(petsSvg, { delay: 1 }); } });

  // join: panel rises, the giant wordmark bounces up letter by letter
  gsap.from(".join", { yPercent: 8, borderRadius: "120px 120px 0 0", ease: "none", scrollTrigger: { trigger: ".join", start: "top bottom", end: "top 40%", scrub: true } });
  gsap.from(".join__giant span", {
    yPercent: 105, rotate: (i) => (i % 2 ? 8 : -8), duration: 1.3, ease: "back.out(1.5)", stagger: 0.05,
    scrollTrigger: { trigger: ".join__giant", start: "top 95%", once: true },
  });
}

document.fonts.ready.then(() => {
  initWalk(reduced);
  if (!reduced) scrollScenes();
  start();
  ScrollTrigger.refresh();
});
