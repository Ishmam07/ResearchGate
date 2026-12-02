import { useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import * as THREE from 'three';

/* "Not hidden behind a directory" — a full-block 3D wall of directory cards, tilted back in perspective.
   Cards sit flat and dim like a static listing; a scanner (your pointer, or an automatic sweep when idle)
   lifts the ones it passes toward you and lights them in a discipline colour. Plays on entry, replays on
   re-entry; tilts with scroll. No network/orb — this is the "directory" the headline talks about. */

const COLS = 26, ROWS = 16;
const PALETTE = ['#9db7d6', '#d8b98a', '#8fc1a9', '#c79bb0'].map(h => new THREE.Vector3(parseInt(h.slice(1, 3), 16) / 255, parseInt(h.slice(3, 5), 16) / 255, parseInt(h.slice(5, 7), 16) / 255));

const V = `attribute vec2 aCell; attribute float aSeed; uniform float uTime, uProg; uniform vec2 uPtr;
varying vec2 vUv; varying float vL, vS, vF, vB, vX, vE;
void main(){
  vec2 c = (aCell - vec2(${COLS}.0, ${ROWS}.0) * 0.5 + 0.5) * vec2(1.2, 0.72);
  float near = smoothstep(2.4, 0.2, length((c - uPtr) * vec2(0.8, 1.0)));
  float wave = 0.5 + 0.5 * sin(c.x * 0.4 - c.y * 0.3 + uTime * 0.5 + aSeed * 3.0);
  float it = clamp(uProg * 2.2 - aSeed * 0.9 - length(c) * 0.03, 0.0, 1.0); it = 1.0 - pow(1.0 - it, 3.0);
  vec3 p = vec3(position.xy * (1.0 + near * 0.08) + c, near * 1.1 + wave * 0.04 - (1.0 - it) * 3.5);
  vL = near * it; vS = aSeed; vUv = uv; vB = (aCell.x + 0.5) / ${COLS}.0;
  vF = it * (1.0 - smoothstep(8.0, 15.0, length(c * vec2(0.55, 1.0))));
  vec4 cp = projectionMatrix * modelViewMatrix * vec4(p, 1.0); gl_Position = cp; vec2 n = cp.xy / cp.w; vX = n.x;
  vE = (1.0 - smoothstep(0.62, 1.0, abs(n.x))) * (1.0 - smoothstep(0.5, 1.0, n.y)) * (1.0 - smoothstep(0.78, 1.0, -n.y)); }`;
const F = `uniform vec3 uCol[4]; varying vec2 vUv; varying float vL, vS, vF, vB, vX, vE;
float rbox(vec2 p, vec2 b, float r){ vec2 d = abs(p) - b + r; return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - r; }
void main(){
  vec2 q = (vUv - 0.5) * vec2(1.75, 1.0);
  float sd = rbox(q, vec2(0.875, 0.5), 0.09), aa = fwidth(sd) * 1.2 + 1e-4;
  float shape = 1.0 - smoothstep(-aa, aa, sd), bd = shape * (1.0 - smoothstep(0.0, 0.022, -sd));
  vec3 acc = mix(mix(uCol[0], uCol[1], smoothstep(0.2, 0.3, vB)), mix(uCol[2], uCol[3], smoothstep(0.7, 0.8, vB)), smoothstep(0.45, 0.55, vB));
  float f1 = fract(vS * 7.3), f2 = fract(vS * 3.1);
  float av = 1.0 - smoothstep(0.25, 0.27, length(q - vec2(-0.55, 0.0)));
  float b1 = (1.0 - smoothstep(0.055, 0.065, abs(q.y - 0.14))) * step(-0.2, q.x) * step(q.x, -0.2 + 0.55 + 0.4 * f1);
  float b2 = (1.0 - smoothstep(0.04, 0.05, abs(q.y + 0.12))) * step(-0.2, q.x) * step(q.x, -0.2 + 0.35 + 0.25 * f2);
  float side = smoothstep(-0.2, 0.2, vX), dimL = mix(0.3, 1.0, smoothstep(-0.55, 0.25, vX)), lit = vL * mix(0.65, 1.0, side);
  vec3 col = vec3(0.11, 0.115, 0.125);
  col = mix(col, mix(vec3(0.27, 0.275, 0.285), acc, lit), bd);
  col = mix(col, mix(vec3(0.2, 0.205, 0.215), acc * 0.85, lit), max(b1, b2));
  col = mix(col, mix(vec3(0.24, 0.245, 0.255), acc, lit), av);
  col += acc * lit * 0.08;
  gl_FragColor = vec4(col, shape * vF * vE * mix(0.5 * dimL, 0.95, lit)); }`;
const GLOW_F = `uniform vec3 uAcc; uniform float uOn; varying vec2 vUv;
void main(){ float r = length(vUv - 0.5) * 2.0; gl_FragColor = vec4(uAcc, pow(max(1.0 - r, 0.0), 2.6) * 0.16 * uOn); }`;
const GLOW_V = `varying vec2 vUv; void main(){ vUv = uv; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0); }`;
const bandColor = (x, out) => { const t = Math.min(0.999, Math.max(0, x / (COLS * 1.2) + 0.5)) * 3, i = Math.floor(t); return out.copy(PALETTE[i]).lerp(PALETTE[i + 1], t - i); };

export default function Manifesto3D() {
  const marker = useRef(null), canvas = useRef(null);
  const [host, setHost] = useState(null), [noGL, setNoGL] = useState(false);
  useEffect(() => { setHost(marker.current.closest('.rc-manifesto')); }, []);

  useEffect(() => {
    if (!host) return undefined;
    let renderer;
    try { renderer = new THREE.WebGLRenderer({ canvas: canvas.current, antialias: true, alpha: true }); }
    catch { setNoGL(true); return undefined; }
    const still = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    renderer.setPixelRatio(Math.min(2, window.devicePixelRatio || 1)); renderer.setClearColor(0x000000, 0);

    const scene = new THREE.Scene(), camera = new THREE.PerspectiveCamera(36, 1, 0.1, 80), grp = new THREE.Group(); scene.add(grp);
    const base = new THREE.PlaneGeometry(1.05, 0.6), geo = new THREE.InstancedBufferGeometry();
    geo.index = base.index; geo.setAttribute('position', base.attributes.position); geo.setAttribute('uv', base.attributes.uv); geo.instanceCount = COLS * ROWS;
    const cells = new Float32Array(COLS * ROWS * 2), seeds = new Float32Array(COLS * ROWS);
    for (let i = 0; i < COLS * ROWS; i++) { cells[i * 2] = i % COLS; cells[i * 2 + 1] = Math.floor(i / COLS); seeds[i] = Math.random(); }
    geo.setAttribute('aCell', new THREE.InstancedBufferAttribute(cells, 2)); geo.setAttribute('aSeed', new THREE.InstancedBufferAttribute(seeds, 1));
    const U = { uTime: { value: 0 }, uProg: { value: 0 }, uPtr: { value: new THREE.Vector2(0, 0) }, uCol: { value: PALETTE } };
    const wall = new THREE.Mesh(geo, new THREE.ShaderMaterial({ uniforms: U, vertexShader: V, fragmentShader: F, side: THREE.DoubleSide, transparent: true }));
    wall.frustumCulled = false; grp.add(wall);
    const GU = { uAcc: { value: new THREE.Vector3() }, uOn: { value: 0 } };
    const glow = new THREE.Mesh(new THREE.PlaneGeometry(9, 9), new THREE.ShaderMaterial({ uniforms: GU, vertexShader: GLOW_V, fragmentShader: GLOW_F, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending }));
    glow.frustumCulled = false; glow.position.z = 0.08; grp.add(glow);

    let W = 1, H = 1, px = -1, py = -1, cx = 0, cy = 0, sp = 0.5, prog = 0, target = 0, raf = 0, vis = true, last = 0;
    const ray = new THREE.Raycaster(), ndc = new THREE.Vector2(), inv = new THREE.Matrix4(), o = new THREE.Vector3(), d = new THREE.Vector3(), aim = new THREE.Vector2();

    const resize = () => {
      const r = host.getBoundingClientRect(); W = r.width; H = r.height; if (!W || !H) return;
      renderer.setSize(W, H, false); camera.aspect = W / H; camera.position.set(0, 0, 9.5); camera.lookAt(0, 0, 0); camera.updateProjectionMatrix();
      if (still) draw(0, 0);
    };
    function draw(t, dt) {
      prog = still ? target : prog + (target - prog) * (1 - Math.exp(-dt * 1.1)); U.uProg.value = prog; U.uTime.value = t;
      const r = host.getBoundingClientRect(), vh = window.innerHeight;
      sp += (Math.min(1, Math.max(0, (vh - r.top) / (vh + r.height))) - sp) * 0.08;
      cx += ((px >= 0 ? ((px - r.left) / r.width - 0.5) * 2 : 0) - cx) * 0.05; cy += ((px >= 0 ? ((py - r.top) / r.height - 0.5) * 2 : 0) - cy) * 0.05;
      host.style.setProperty('--mx', cx.toFixed(3)); host.style.setProperty('--my', cy.toFixed(3));
      grp.rotation.set(-0.8 + (sp - 0.5) * 0.4 + cy * 0.05, cx * 0.06, 0.08 + cx * 0.03); grp.position.set(0, -0.3 + (0.5 - sp) * 1.2, 0); grp.updateMatrixWorld(true);

      aim.set(Math.sin(t * 0.22) * 6, Math.cos(t * 0.17) * 2.8);               // idle sweep
      if (px >= 0 && px >= r.left && px <= r.right && py >= r.top && py <= r.bottom) {  // pointer on the wall plane
        ndc.set(((px - r.left) / r.width) * 2 - 1, -((py - r.top) / r.height) * 2 + 1); ray.setFromCamera(ndc, camera);
        inv.copy(grp.matrixWorld).invert(); o.copy(ray.ray.origin).applyMatrix4(inv); d.copy(ray.ray.direction).transformDirection(inv);
        if (Math.abs(d.z) > 1e-4) { const k = -o.z / d.z; aim.set(o.x + d.x * k, o.y + d.y * k); }
      }
      U.uPtr.value.lerp(aim, 1 - Math.exp(-dt * 6)); if (still) U.uPtr.value.copy(aim);
      glow.position.x = U.uPtr.value.x; glow.position.y = U.uPtr.value.y; bandColor(U.uPtr.value.x, GU.uAcc.value); GU.uOn.value = prog;
      renderer.render(scene, camera);
    }
    const clock = new THREE.Clock();
    const frame = () => { raf = requestAnimationFrame(frame); const t = clock.getElapsedTime(); if (vis) draw(t, Math.min(0.1, t - last)); last = t; };
    const ro = new ResizeObserver(resize); ro.observe(host); resize(); const lt = setTimeout(resize, 800);
    const io = new IntersectionObserver(([e]) => { vis = e.isIntersecting; target = e.intersectionRatio >= 0.25 ? 1 : e.intersectionRatio === 0 ? 0 : target; if (still) draw(0, 0); }, { threshold: [0, 0.25] });
    io.observe(host);
    const onMove = e => { px = e.clientX; py = e.clientY; }, onOut = () => { px = -1; py = -1; };
    if (!still) { window.addEventListener('pointermove', onMove, { passive: true }); document.addEventListener('pointerleave', onOut); frame(); }
    return () => {
      cancelAnimationFrame(raf); clearTimeout(lt); ro.disconnect(); io.disconnect();
      ['--mx', '--my'].forEach(k => host.style.removeProperty(k));
      window.removeEventListener('pointermove', onMove); document.removeEventListener('pointerleave', onOut);
      geo.dispose(); base.dispose(); wall.material.dispose(); glow.geometry.dispose(); glow.material.dispose(); renderer.dispose();
    };
  }, [host]);

  return (
    <>
      <span ref={marker} hidden />
      {host && !noGL && createPortal(<div className="m3-layer" aria-hidden="true"><canvas ref={canvas} className="m3-canvas" /></div>, host)}
    </>
  );
}
