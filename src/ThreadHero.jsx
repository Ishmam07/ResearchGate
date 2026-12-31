import { useEffect, useRef, useState } from 'react';
import * as THREE from 'three';
import './landing-clean.css';

/* Four disciplines start apart and braid into one line of work: "research moves further together". */
const FIELDS = [
  ['AI & ML', 'এআই ও এমএল', '#9db7d6'], ['Biomedical', 'বায়োমেডিকেল', '#d8b98a'],
  ['Data science', 'ডেটা সায়েন্স', '#8fc1a9'], ['Human-centred', 'মানবকেন্দ্রিক', '#c79bb0']
];
const VERT = `attribute float aT, aS, aF; uniform float uTime, uW, uFlow, uSize, uHi, uProg; uniform vec2 uPtr; varying float vA;
void main(){
  float t = fract(aT + uTime * uFlow * (0.6 + 0.4 * fract(aF * 7.7)));
  float x = (t - 0.5) * uW * 2.2;
  float join = smoothstep(0.08, 0.68, t);
  float ph = t * 15.0 - uTime * 0.7 + aS * 1.5708;
  float r = 0.42 + 0.14 * sin(t * 9.0 - uTime);
  float y = mix((1.5 - aS) * 1.05 + sin(t * 7.0 + aS * 2.0 + uTime * 0.4) * 0.3, sin(ph) * r, join) + (aF - 0.5) * mix(0.5, 0.13, join);
  float z = cos(ph) * r * join + (fract(aF * 13.1) - 0.5) * 0.3;
  y += (uPtr.y - y) * exp(-(x - uPtr.x) * (x - uPtr.x) * 0.49) * 0.3;
  float hi = uHi < 0.0 ? 1.0 : (abs(aS - uHi) < 0.5 ? 1.9 : 0.18);
  vA = hi * step(t, uProg) * smoothstep(0.0, 0.1, t) * (1.0 - smoothstep(0.86, 1.0, t));
  vec4 mv = modelViewMatrix * vec4(x, y, z, 1.0);
  gl_PointSize = uSize * (10.0 / -mv.z);
  gl_Position = projectionMatrix * mv; }`;
const FRAG = `uniform vec3 uCol; uniform float uAlpha, uDot; varying float vA;
void main(){ float d = uDot > 0.5 ? 1.0 - smoothstep(0.0, 0.5, length(gl_PointCoord - 0.5)) : 1.0;
  gl_FragColor = vec4(uCol, uAlpha * d * vA); }`;

export default function ThreadHero({ lang = 'en', onNavigate }) {
  const L = (en, bn) => (lang === 'bn' ? bn : en);
  const box = useRef(null), canvas = useRef(null), hi = useRef(-1), redraw = useRef(null);
  const [active, setActive] = useState(-1);
  const pick = i => { hi.current = i; setActive(i); redraw.current?.(); };

  useEffect(() => {
    let renderer;
    try { renderer = new THREE.WebGLRenderer({ canvas: canvas.current, antialias: true, alpha: true }); }
    catch (error) { console.warn('ThreadHero: WebGL unavailable', error); box.current.classList.add('th-nogl'); return undefined; }
    const host = box.current, still = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    const pr = Math.min(2, window.devicePixelRatio || 1);
    renderer.setPixelRatio(pr);
    const scene = new THREE.Scene(), camera = new THREE.PerspectiveCamera(40, 1, 0.1, 50);
    camera.position.z = 10;
    const group = new THREE.Group(); scene.add(group);
    const shared = { uTime: { value: 0 }, uW: { value: 6 }, uHi: { value: -1 }, uProg: { value: still ? 1 : 0 }, uPtr: { value: new THREE.Vector2(0, 0) } };
    const made = [];
    const add = (Type, n, strand, fil, color, opts) => {
      const g = new THREE.BufferGeometry(), t = new Float32Array(n), s = new Float32Array(n).fill(strand), f = new Float32Array(n);
      for (let i = 0; i < n; i++) { t[i] = fil === null ? Math.random() : (i / (n - 1)) * 0.9999; f[i] = fil === null ? Math.random() : fil; }
      g.setAttribute('position', new THREE.BufferAttribute(new Float32Array(n * 3), 3));
      g.setAttribute('aT', new THREE.BufferAttribute(t, 1)); g.setAttribute('aS', new THREE.BufferAttribute(s, 1)); g.setAttribute('aF', new THREE.BufferAttribute(f, 1));
      const m = new THREE.ShaderMaterial({ vertexShader: VERT, fragmentShader: FRAG, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending,
        uniforms: { ...shared, uCol: { value: new THREE.Color(color) }, uFlow: { value: opts.flow }, uSize: { value: opts.size * pr }, uAlpha: { value: opts.alpha }, uDot: { value: opts.dot } } });
      const obj = new Type(g, m); obj.frustumCulled = false; group.add(obj); made.push(g, m);
    };
    FIELDS.forEach(([, , color], s) => {
      for (let k = 0; k < 9; k++) add(THREE.Line, 260, s, k / 8, color, { flow: 0, size: 1, alpha: 0.3, dot: 0 });
      add(THREE.Points, 260, s, null, color, { flow: 0.035, size: 5.5, alpha: 0.85, dot: 1 });
    });

    const ptr = new THREE.Vector2(0, -9), cur = new THREE.Vector2(0, 0);
    let raf = 0, seen = true, start = performance.now();
    const draw = now => {
      const time = still ? 4 : (now - start) / 1000;
      shared.uTime.value = time; shared.uHi.value = hi.current;
      if (!still) shared.uProg.value = Math.min(1, time / 1.8);
      cur.lerp(ptr.y < -8 ? new THREE.Vector2(0, 0) : ptr, 0.05); shared.uPtr.value.copy(cur);
      group.rotation.set(cur.y * 0.03, cur.x * 0.012, 0);
      renderer.render(scene, camera);
    };
    const loop = now => { draw(now); raf = seen && !still ? requestAnimationFrame(loop) : 0; };
    redraw.current = () => { if (still) draw(performance.now()); };
    const size = () => {
      const w = host.clientWidth, h = host.clientHeight;
      renderer.setSize(w, h, false); camera.aspect = w / h; camera.updateProjectionMatrix();
      shared.uW.value = 3.64 * camera.aspect; group.position.y = -1.75; draw(performance.now());
    };
    const ro = new ResizeObserver(size); ro.observe(host); size();
    const io = new IntersectionObserver(([e]) => { seen = e.isIntersecting; if (seen && !raf) raf = requestAnimationFrame(loop); });
    io.observe(host);
    const move = e => { const r = host.getBoundingClientRect(); ptr.set(((e.clientX - r.left) / r.width - 0.5) * 7.28 * camera.aspect, (0.5 - (e.clientY - r.top) / r.height) * 7.28 + 1.75); };
    const leave = () => ptr.set(0, -9);
    host.addEventListener('pointermove', move); host.addEventListener('pointerleave', leave);
    return () => { cancelAnimationFrame(raf); ro.disconnect(); io.disconnect(); host.removeEventListener('pointermove', move); host.removeEventListener('pointerleave', leave); made.forEach(x => x.dispose()); renderer.dispose(); };
  }, []);

  return <section className="th-hero" ref={box} aria-labelledby="th-title">
    <canvas ref={canvas} aria-hidden="true"/>
    <div className="th-copy">
      <h2 id="th-title">{L('Four fields,', 'চারটি ক্ষেত্র,')}<br/>{L('one question.', 'একটি প্রশ্ন।')}</h2>
      <p>{L('Pick a field to find your collaborators.', 'সহযোগী খুঁজতে একটি ক্ষেত্র বেছে নিন।')}</p>
    </div>
    <div className="th-fields">
      {FIELDS.map(([en, bn, color], i) => <button key={en} className={active === i ? 'on' : ''} style={{ '--c': color }}
        onPointerEnter={() => pick(i)} onPointerLeave={() => pick(-1)} onFocus={() => pick(i)} onBlur={() => pick(-1)}
        onClick={() => onNavigate('discover')}><i/>{L(en, bn)}</button>)}
    </div>
  </section>;
}
