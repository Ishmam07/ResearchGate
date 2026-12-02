import { useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import * as THREE from 'three';

/* Research Gate hero — 3D research constellation.
   Four discipline clusters (kNN-linked particle clouds) around a shader-driven hub, joined by arcs that
   carry travelling signal packets. Hover a cluster (or its tag) to light it up; scrolling pulls the camera
   back and fades the scene. Monochrome palette to match the dark theme. */

const INK = 0xf4f0e8, MUTED = 0xa7a49c;
const CL = [
  { code: '01', title: 'AI & ML', sub: 'Intelligent systems', p: [-3.1, 1.35, 0.5], up: 1 },
  { code: '02', title: 'Biomedical', sub: 'Health research', p: [3.1, 1.45, -0.5], up: 1 },
  { code: '03', title: 'Data Science', sub: 'Evidence & methods', p: [-3.1, -1.35, -0.6], up: -1 },
  { code: '04', title: 'Human-Centred', sub: 'People & society', p: [3.1, -1.45, 0.6], up: -1 }
];
const ROUTE = [[0, 1], [1, 3], [3, 2], [2, 0]];
const ease = t => 1 - Math.pow(1 - Math.min(1, Math.max(0, t)), 3);
const gauss = () => Math.random() + Math.random() + Math.random() - 1.5;

const PTS_V = `attribute float aSize; attribute float aPh; uniform float uTime, uPx, uH; varying float vA;
void main(){ vec4 mv = modelViewMatrix * vec4(position, 1.0);
  vA = 0.65 + 0.35 * sin(uTime * 1.6 + aPh * 6.283);
  gl_PointSize = aSize * (1.0 + uH * 0.7) * uPx * (10.0 / -mv.z);
  gl_Position = projectionMatrix * mv; }`;
const PTS_F = `uniform float uH; varying float vA;
void main(){ float d = length(gl_PointCoord - 0.5); float a = pow(smoothstep(0.5, 0.0, d), 1.6);
  vec3 c = mix(vec3(0.655, 0.643, 0.612), vec3(0.957, 0.941, 0.91), uH);
  gl_FragColor = vec4(c, a * (0.55 + 0.45 * uH) * vA); }`;
const ARC_V = `attribute float aT; varying float vT; void main(){ vT = aT; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0); }`;
const ARC_F = `uniform float uTime, uProg, uH, uOff; varying float vT;
void main(){ if (vT > uProg) discard;
  float p = fract(uTime * 0.2 + uOff); float d = abs(vT - p); d = min(d, 1.0 - d);
  float pk = smoothstep(0.1, 0.0, d);
  gl_FragColor = vec4(vec3(0.957, 0.941, 0.91), 0.18 + 0.35 * uH + pk * (0.55 + 0.4 * uH)); }`;
const CORE_V = `uniform float uTime; varying vec3 vN, vV, vP;
void main(){ vec3 p = position;
  float n = sin(p.x * 3.1 + uTime * 0.9) * sin(p.y * 2.7 + uTime * 1.1) * sin(p.z * 3.3 + uTime * 0.7);
  p += normal * n * 0.07; vec4 mv = modelViewMatrix * vec4(p, 1.0);
  vN = normalize(normalMatrix * normal); vV = normalize(-mv.xyz); vP = position; gl_Position = projectionMatrix * mv; }`;
const CORE_F = `varying vec3 vN, vV, vP;
void main(){ float f = pow(1.0 - max(dot(normalize(vN), normalize(vV)), 0.0), 2.4);
  float bands = smoothstep(0.93, 1.0, abs(sin(vP.y * 16.0))) * 0.16;
  vec3 ink = vec3(0.957, 0.941, 0.91);
  gl_FragColor = vec4(vec3(0.075, 0.078, 0.086) + ink * (f * 0.85 + bands * (0.35 + f)), 1.0); }`;
const FLOOR_V = `varying vec2 vUv; void main(){ vUv = uv; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0); }`;
const FLOOR_F = `uniform float uTime; varying vec2 vUv;
void main(){ vec2 p = (vUv - 0.5) * vec2(56.0, 40.0) / 1.7; p.y += uTime * 0.25;
  vec2 g = abs(fract(p - 0.5) - 0.5) / fwidth(p); float l = 1.0 - min(min(g.x, g.y), 1.0);
  float fade = smoothstep(0.5, 0.04, length((vUv - 0.5) * vec2(1.0, 1.5)));
  gl_FragColor = vec4(vec3(0.957, 0.941, 0.91), l * fade * 0.17); }`;
const SHAPES = [[-0.9, 0.5, -3, 0, 0.7], [-0.5, -0.55, -5, 1, 0.9], [-0.12, 0.82, -6, 2, 0.6], [0.08, -0.72, -4, 0, 0.5], [-0.97, -0.1, -2, 1, 0.45], [0.55, 0.9, -7, 1, 0.7], [0.95, -0.5, -5, 0, 0.8]];

export default function Hero3D({ onNavigate }) {
  const slot = useRef(null), stage = useRef(null), canvas = useRef(null), tags = useRef([]), hubTag = useRef(null), tagHover = useRef(-1);
  const [noGL, setNoGL] = useState(false);
  const [host, setHost] = useState(null);
  useEffect(() => { setHost(slot.current.closest('.rc-hero')); }, []);

  useEffect(() => {
    if (!host) return undefined;
    const el = stage.current, hero = host;
    let renderer;
    try { renderer = new THREE.WebGLRenderer({ canvas: canvas.current, antialias: true, alpha: true }); }
    catch { setNoGL(true); return undefined; }
    const still = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    const pr = Math.min(2, window.devicePixelRatio || 1);
    renderer.setPixelRatio(pr);

    const scene = new THREE.Scene();
    const camera = new THREE.PerspectiveCamera(36, 1, 0.1, 80);
    const root = new THREE.Group(); scene.add(root);
    const uTime = { value: 0 }, uPx = { value: 1 };
    const add = THREE.AdditiveBlending;

    // hub
    const hubG = new THREE.Group();
    const core = new THREE.Mesh(new THREE.SphereGeometry(0.95, 64, 48), new THREE.ShaderMaterial({ uniforms: { uTime }, vertexShader: CORE_V, fragmentShader: CORE_F }));
    const shell = new THREE.LineSegments(new THREE.EdgesGeometry(new THREE.IcosahedronGeometry(1.3, 1)), new THREE.LineBasicMaterial({ color: INK, transparent: true, opacity: 0.35 }));
    const gyros = [0, 1, 2].map(i => {
      const m = new THREE.Mesh(new THREE.TorusGeometry(1.75 + i * 0.08, 0.004, 6, 220), new THREE.MeshBasicMaterial({ color: INK, transparent: true, opacity: 0.3 - i * 0.06 }));
      m.rotation.set(i * 1.05, i * 0.6, 0); return m;
    });
    hubG.add(core, shell, ...gyros); root.add(hubG);

    const ptsMat = uH => new THREE.ShaderMaterial({ uniforms: { uTime, uPx, uH }, vertexShader: PTS_V, fragmentShader: PTS_F, transparent: true, depthWrite: false, blending: add });

    // clusters
    const hits = [];
    const clusters = CL.map((c, ci) => {
      const g = new THREE.Group(), N = 170, v = [];
      for (let i = 0; i < N; i++) v.push(new THREE.Vector3(gauss() * 0.62, gauss() * 0.5, gauss() * 0.55));
      const pos = new Float32Array(N * 3), size = new Float32Array(N), ph = new Float32Array(N), e = [];
      v.forEach((p, i) => {
        p.toArray(pos, i * 3); size[i] = i % 14 === 0 ? 15 : 4 + Math.random() * 5; ph[i] = Math.random();
        v.map((q, j) => [j, p.distanceToSquared(q)]).filter(x => x[0] !== i).sort((a, b) => a[1] - b[1]).slice(0, 2)
          .forEach(([j, d]) => { if (d < 0.35) e.push(p.x, p.y, p.z, v[j].x, v[j].y, v[j].z); });
      });
      const pg = new THREE.BufferGeometry();
      pg.setAttribute('position', new THREE.BufferAttribute(pos, 3));
      pg.setAttribute('aSize', new THREE.BufferAttribute(size, 1));
      pg.setAttribute('aPh', new THREE.BufferAttribute(ph, 1));
      const pts = new THREE.Points(pg, ptsMat({ value: 0 }));
      const lg = new THREE.BufferGeometry(); lg.setAttribute('position', new THREE.BufferAttribute(new Float32Array(e), 3));
      const lines = new THREE.LineSegments(lg, new THREE.LineBasicMaterial({ color: INK, transparent: true, opacity: 0.1, blending: add, depthWrite: false }));
      const hit = new THREE.Mesh(new THREE.SphereGeometry(1.15, 12, 12), new THREE.MeshBasicMaterial({ visible: false }));
      hit.userData.i = ci; hits.push(hit);
      g.add(pts, lines, hit); root.add(g);
      return { g, pts, lines, h: 0 };
    });

    // ambient depth layer spanning the whole hero: wide dust, drifting wire solids, perspective floor
    const amb = new THREE.Group(); scene.add(amb);
    const DN = 520, dp = new Float32Array(DN * 3), ds = new Float32Array(DN), dph = new Float32Array(DN);
    for (let i = 0; i < DN; i++) { dp.set([(Math.random() * 2 - 1) * 16, (Math.random() * 2 - 1) * 8, -9 + Math.random() * 11], i * 3); ds[i] = 2 + Math.random() * 2.5; dph[i] = Math.random(); }
    const dg = new THREE.BufferGeometry();
    dg.setAttribute('position', new THREE.BufferAttribute(dp, 3)); dg.setAttribute('aSize', new THREE.BufferAttribute(ds, 1)); dg.setAttribute('aPh', new THREE.BufferAttribute(dph, 1));
    const dust = new THREE.Points(dg, ptsMat({ value: 0 })); amb.add(dust);
    const shapes = SHAPES.map(([nx, ny, z, k, sz], i) => {
      const geo = k === 0 ? new THREE.OctahedronGeometry(sz) : k === 1 ? new THREE.IcosahedronGeometry(sz) : new THREE.TorusGeometry(sz, sz * 0.3, 8, 18);
      const m = new THREE.LineSegments(new THREE.EdgesGeometry(geo, 25), new THREE.LineBasicMaterial({ color: INK, transparent: true, opacity: 0.13 }));
      amb.add(m); return { m, nx, ny, z, i, by: 0 };
    });
    const floor = new THREE.Mesh(new THREE.PlaneGeometry(56, 40), new THREE.ShaderMaterial({ uniforms: { uTime }, vertexShader: FLOOR_V, fragmentShader: FLOOR_F, transparent: true, depthWrite: false }));
    floor.rotation.x = -Math.PI / 2; floor.position.set(0, -3.9, -6); amb.add(floor);

    // arcs with travelling packets
    const mkArc = (a, b, ctrl, off) => {
      const pts = new THREE.QuadraticBezierCurve3(a, ctrl, b).getPoints(56);
      const geo = new THREE.BufferGeometry().setFromPoints(pts);
      geo.setAttribute('aT', new THREE.BufferAttribute(new Float32Array(pts.map((_, i) => i / 56)), 1));
      const m = new THREE.ShaderMaterial({ uniforms: { uTime, uProg: { value: 0 }, uH: { value: 0 }, uOff: { value: off } }, vertexShader: ARC_V, fragmentShader: ARC_F, transparent: true, depthWrite: false, blending: add });
      const l = new THREE.Line(geo, m); root.add(l); return l;
    };
    const P = CL.map(c => new THREE.Vector3(...c.p));
    const hubArcs = P.map((p, i) => mkArc(p.clone().normalize().multiplyScalar(1.0), p.clone(), p.clone().multiplyScalar(0.5).add(new THREE.Vector3(0, CL[i].up * 0.9, 0.9)), i * 0.27));
    const routeArcs = ROUTE.map(([a, b], i) => {
      const mid = P[a].clone().add(P[b]).multiplyScalar(0.5);
      return mkArc(P[a].clone(), P[b].clone(), mid.clone().add(mid.clone().setZ(0).normalize().multiplyScalar(0.9)).add(new THREE.Vector3(0, 0, -0.6)), 0.13 + i * 0.22);
    });
    const arcs = [...hubArcs, ...routeArcs];

    // state
    let W = 1, H = 1, px = -1, py = -1, cx = 0, cy = 0, sp = 0, spS = 0, vis = true, raf = 0;
    const ray = new THREE.Raycaster(), ndc = new THREE.Vector2(9, 9), v3 = new THREE.Vector3(), tanH = Math.tan(THREE.MathUtils.degToRad(18));

    const resize = () => {
      const hr = host.getBoundingClientRect(), sr = slot.current.getBoundingClientRect();
      W = hr.width; H = hr.height; if (!W || !H) return;
      renderer.setSize(W, H, false); camera.aspect = W / H;
      const z = Math.max(11, (H * 6.4) / (2 * tanH * Math.max(280, sr.height)));
      camera.userData.z = z; camera.updateProjectionMatrix();
      const hw = z * tanH * camera.aspect, hh = z * tanH;
      root.position.set((((sr.left - hr.left + sr.width / 2) / W) * 2 - 1) * hw, -(((sr.top - hr.top + sr.height / 2) / H) * 2 - 1) * hh, 0);
      uPx.value = pr * (H / (2 * z * tanH)) / 80;
      shapes.forEach(sh => { const d = z - sh.z; sh.m.position.set(sh.nx * d * tanH * camera.aspect, sh.ny * d * tanH, sh.z); sh.by = sh.m.position.y; });
      if (still) draw(99);
    };
    const place = (node, x, y, z) => {
      if (!node) return;
      root.localToWorld(v3.set(x, y, z)).project(camera);
      node.style.transform = `translate(${(v3.x * 0.5 + 0.5) * W}px, ${(-v3.y * 0.5 + 0.5) * H}px) translate(-50%, -50%)`;
    };

    function draw(t) {
      uTime.value = t;
      cx += ((px / innerWidth - 0.5) * 2 - cx) * 0.05; cy += ((py / innerHeight - 0.5) * 2 - cy) * 0.05;
      if (px < 0) { cx *= 0.9; cy *= 0.9; }
      spS += (sp - spS) * 0.08;
      root.rotation.y = Math.sin(t * 0.22) * 0.22 + cx * 0.3 + spS * 0.9;
      root.rotation.x = cy * 0.16 + spS * 0.15;
      camera.position.set(cx * 0.4, -cy * 0.25, camera.userData.z * (1 + spS * 0.4)); camera.lookAt(0, 0, 0);
      el.style.opacity = (1 - spS * 0.8).toFixed(3);

      hubG.scale.setScalar(0.3 + 0.7 * ease(t / 1.3));
      shell.rotation.set(t * 0.1, -t * 0.18, 0); core.rotation.y = t * 0.1;
      gyros.forEach((m, i) => { m.rotation.z = t * (0.12 + i * 0.07) * (i % 2 ? -1 : 1); m.rotation.x += 0.0015 * (i + 1); });
      amb.position.set(-cx * 0.5, cy * 0.3, 0); dust.position.x = Math.sin(t * 0.05) * 0.8;
      shapes.forEach(sh => { sh.m.position.y = sh.by + Math.sin(t * 0.4 + sh.i) * 0.14; sh.m.rotation.set(t * 0.08 + sh.i, t * 0.11, 0); });
      hero.style.setProperty('--sp', spS.toFixed(3));

      const r = hero.getBoundingClientRect();
      ndc.set(((px - r.left) / r.width) * 2 - 1, -((py - r.top) / r.height) * 2 + 1);
      if (px >= 0) ray.setFromCamera(ndc, camera);
      const rh = px >= 0 ? ray.intersectObjects(hits, false)[0] : null;
      const idx = tagHover.current >= 0 ? tagHover.current : rh ? rh.object.userData.i : -1;

      clusters.forEach((c, i) => {
        const e = ease((t - 0.25 - i * 0.18) / 1.2);
        c.h += ((i === idx ? 1 : 0) - c.h) * 0.12;
        c.g.position.set(...CL[i].p).multiplyScalar(e); c.g.visible = e > 0;
        c.g.scale.setScalar((0.2 + 0.8 * e) * (1 + 0.07 * c.h));
        c.g.rotation.set(Math.sin(t * 0.3 + i) * 0.15, t * 0.12 * (i % 2 ? -1 : 1), 0);
        c.pts.material.uniforms.uH.value = c.h; c.lines.material.opacity = 0.1 + 0.4 * c.h;
        hubArcs[i].material.uniforms.uH.value = c.h;
        tags.current[i]?.classList.toggle('is-on', c.h > 0.5);
        if (tags.current[i]) tags.current[i].style.opacity = ease((t - 0.9 - i * 0.18) / 0.8).toFixed(2);
      });
      arcs.forEach((a, i) => { a.material.uniforms.uProg.value = ease((t - 0.9 - (i % 4) * 0.15) / 1.1) * 1.001; });

      renderer.render(scene, camera);
      CL.forEach((c, i) => place(tags.current[i], c.p[0], c.p[1] + c.up * 1.4, c.p[2]));
      place(hubTag.current, 0, -1.75, 0);
    }

    const clock = new THREE.Clock();
    const frame = () => { raf = requestAnimationFrame(frame); if (vis) draw(clock.getElapsedTime()); };
    const ro = new ResizeObserver(resize); ro.observe(host); resize(); const lt = setTimeout(resize, 800);
    const io = new IntersectionObserver(([e]) => { vis = e.isIntersecting; }); io.observe(el);
    const onMove = e => { px = e.clientX; py = e.clientY; };
    const onOut = () => { px = -1; py = -1; };
    const onScroll = () => { const r = hero.getBoundingClientRect(); sp = Math.min(1, Math.max(0, -r.top / (r.height * 0.8))); };
    window.addEventListener('scroll', onScroll, { passive: true }); onScroll();
    if (!still) { window.addEventListener('pointermove', onMove, { passive: true }); document.addEventListener('pointerleave', onOut); frame(); }

    return () => {
      cancelAnimationFrame(raf); clearTimeout(lt); ro.disconnect(); io.disconnect();
      hero.style.removeProperty('--sp'); window.removeEventListener('scroll', onScroll); window.removeEventListener('pointermove', onMove); document.removeEventListener('pointerleave', onOut);
      scene.traverse(o => { o.geometry?.dispose(); o.material?.dispose?.(); });
      renderer.dispose();
    };
  }, [host]);

  const tagEls = CL.map((n, i) => (
    <button key={n.code} type="button" ref={r => { tags.current[i] = r; }} className="rg3-tag"
      onMouseEnter={() => { tagHover.current = i; }} onMouseLeave={() => { tagHover.current = -1; }}
      onFocus={() => { tagHover.current = i; }} onBlur={() => { tagHover.current = -1; }}
      onClick={() => onNavigate?.('discover')}>
      <span>{n.code}</span><b>{n.title}</b><small>{n.sub}</small>
    </button>
  ));

  const layer = (
    <div className="rg3-layer" ref={stage} aria-hidden="true">
      <canvas ref={canvas} className="rg3-canvas" />
      <div ref={hubTag} className="rg3-hub"><strong>Research Gate</strong><small>IDEAS INTO COLLABORATION</small></div>
      {tagEls}
    </div>
  );
  return (
    <div ref={slot} className={`rg3-slot${noGL ? ' no-gl' : ''}`} role="img" aria-label="Interactive 3D illustration of connected research disciplines">
      <div className="rg3-meta rg3-meta-top"><span>RESEARCH NETWORK</span><span><i />CONNECTED DISCIPLINES</span></div>
      {noGL && <div className="rg3-fallback">{tagEls}</div>}
      <div className="rg3-meta rg3-meta-bot">
        <div><small>START WITH</small><b>A research question</b></div><em>→</em><div><small>BUILD WITH</small><b>Complementary skills</b></div>
      </div>
      {host && !noGL && createPortal(layer, host)}
    </div>
  );
}
