import { useEffect } from 'react';

/* Smooth pointer parallax for the landing hero.
   Writes --mx / --my (-1..1) on .rc-hero with eased inertia; CSS reads them through the
   independent `translate` property, so it never fights the entrance/float animations.
   Disabled for touch devices and prefers-reduced-motion. */
export default function HeroMotion() {
  useEffect(() => {
    const hero = document.querySelector('.rc-hero');
    if (!hero) return undefined;
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return undefined;
    if (!window.matchMedia('(hover: hover) and (pointer: fine)').matches) return undefined;
    let tx = 0, ty = 0, cx = 0, cy = 0, raf = 0, last = 0;
    const loop = now => {
      const dt = Math.min(64, Math.max(1, now - (last || now - 16)));
      last = now;
      const k = 1 - Math.exp(-dt / 140);
      cx += (tx - cx) * k; cy += (ty - cy) * k;
      hero.style.setProperty('--mx', cx.toFixed(4));
      hero.style.setProperty('--my', cy.toFixed(4));
      if (Math.abs(tx - cx) > 0.001 || Math.abs(ty - cy) > 0.001) raf = requestAnimationFrame(loop);
      else { raf = 0; last = 0; }
    };
    const kick = () => { if (!raf) { last = 0; raf = requestAnimationFrame(loop); } };
    const move = e => {
      const r = hero.getBoundingClientRect();
      tx = ((e.clientX - r.left) / r.width - 0.5) * 2;
      ty = ((e.clientY - r.top) / r.height - 0.5) * 2;
      kick();
    };
    const leave = () => { tx = 0; ty = 0; kick(); };
    hero.addEventListener('pointermove', move, { passive: true });
    hero.addEventListener('pointerleave', leave);
    return () => {
      hero.removeEventListener('pointermove', move);
      hero.removeEventListener('pointerleave', leave);
      if (raf) cancelAnimationFrame(raf);
    };
  }, []);
  return null;
}
