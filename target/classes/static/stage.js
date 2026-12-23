'use strict';

// Decorative 3D scene: a penguin writing on a glass platform while document pages orbit it.
// It only listens for the `collab:edit` event; it never touches the text or the socket.
(function () {
  const host = document.getElementById('stage');
  if (!host || !window.THREE || !window.gsap) return;
  const T = THREE;
  let renderer;
  try { renderer = new T.WebGLRenderer({ antialias: true, alpha: true }); }
  catch { host.hidden = true; return; }

  const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
  renderer.setPixelRatio(Math.min(devicePixelRatio, 2));
  renderer.outputEncoding = T.sRGBEncoding;
  renderer.toneMapping = T.ACESFilmicToneMapping;
  renderer.shadowMap.enabled = true;
  renderer.shadowMap.type = T.PCFSoftShadowMap;
  host.appendChild(renderer.domElement);

  const scene = new T.Scene();
  const camera = new T.PerspectiveCamera(32, 1, .1, 100);
  const world = new T.Group();
  scene.add(world);

  scene.add(new T.HemisphereLight(0xcfe6ff, 0x1a1040, .75));
  const sun = new T.DirectionalLight(0xffffff, 1.1);
  sun.position.set(4, 7, 5);
  sun.castShadow = true;
  sun.shadow.mapSize.set(1024, 1024);
  scene.add(sun);
  const cyanLight = new T.PointLight(0x4fd8ff, 1.2, 12); cyanLight.position.set(-4, 1.5, 2);
  const violetLight = new T.PointLight(0x9b7bff, 1.4, 12); violetLight.position.set(4, 1, -3);
  scene.add(cyanLight, violetLight);

  const mat = (color, extra) => new T.MeshStandardMaterial({ color: new T.Color(color).convertSRGBToLinear(), roughness: .45, metalness: .05, ...extra });
  const glass = (color, opacity) => new T.MeshPhysicalMaterial({ color: new T.Color(color).convertSRGBToLinear(), transparent: true, opacity, roughness: .08, clearcoat: 1, metalness: .2 });
  const glow = color => new T.MeshBasicMaterial({ color });

  function add(parent, geometry, material, x = 0, y = 0, z = 0, sx = 1, sy = 1, sz = 1) {
    const mesh = new T.Mesh(geometry, material);
    mesh.position.set(x, y, z);
    mesh.scale.set(sx, sy, sz);
    mesh.castShadow = !material.transparent;
    mesh.receiveShadow = true;
    parent.add(mesh);
    return mesh;
  }

  function roundedSlab(w, h, depth, radius) {
    const s = new T.Shape(), x = -w / 2, y = -h / 2;
    s.moveTo(x + radius, y);
    s.lineTo(x + w - radius, y); s.quadraticCurveTo(x + w, y, x + w, y + radius);
    s.lineTo(x + w, y + h - radius); s.quadraticCurveTo(x + w, y + h, x + w - radius, y + h);
    s.lineTo(x + radius, y + h); s.quadraticCurveTo(x, y + h, x, y + h - radius);
    s.lineTo(x, y + radius); s.quadraticCurveTo(x, y, x + radius, y);
    const g = new T.ExtrudeGeometry(s, { depth, bevelEnabled: true, bevelSize: .03, bevelThickness: .03, bevelSegments: 3 });
    g.center();
    return g;
  }

  // Stacked glass platforms
  const flat = (mesh) => { mesh.rotation.x = -Math.PI / 2; return mesh; };
  flat(add(world, roundedSlab(3.2, 3.2, .18, .45), glass(0x4a55d8, .55), 0, -1.35));
  flat(add(world, roundedSlab(3.9, 3.9, .08, .55), glass(0x8b5cf6, .24), 0, -1.75));
  const rim = add(world, new T.TorusGeometry(2.75, .018, 8, 96), glow(0xa678ff), 0, -1.75);
  rim.rotation.x = Math.PI / 2;

  // Penguin
  const penguin = new T.Group();
  penguin.position.set(0, -.2, -.35);
  world.add(penguin);
  const ball = new T.SphereGeometry(1, 40, 32);
  const navy = mat(0x1b2a4a, { roughness: .35 }), white = mat(0xf2f7ff), orange = mat(0xff9a3c), black = mat(0x070b16, { roughness: .15 });
  add(penguin, ball, navy, 0, -.22, 0, .72, .9, .62);
  add(penguin, ball, white, 0, -.32, .2, .55, .7, .47);
  const head = new T.Group(); head.position.y = .72; penguin.add(head);
  add(head, ball, navy, 0, 0, 0, .56, .52, .52);
  const eyes = [-1, 1].map(side => {
    add(head, ball, white, side * .2, .02, .4, .17, .2, .13);
    const pupil = add(head, ball, black, side * .19, .02, .525, .065, .08, .045);
    add(head, new T.TorusGeometry(.19, .02, 10, 40), black, side * .21, .02, .55); // glasses
    add(head, ball, glow(0x4fd8ff), side * .59, .02, 0, .08, .18, .18); // headphone light
    add(head, ball, mat(0x34508c, { metalness: .5 }), side * .55, .02, 0, .13, .24, .24);
    const wing = add(penguin, ball, navy, side * .72, -.15, .18, .15, .55, .24);
    wing.rotation.set(-.55, 0, side * .28);
    add(penguin, ball, orange, side * .3, -1.09, .34, .25, .08, .34);
    return pupil;
  });
  const band = add(head, new T.TorusGeometry(.56, .04, 10, 48, Math.PI), mat(0x34508c, { metalness: .5 }));
  band.position.y = .02;
  const beak = add(head, new T.ConeGeometry(.14, .26, 24), orange, 0, -.15, .62, 1, 1.15, .7);
  beak.rotation.x = Math.PI / 2;

  // Laptop with a see-through screen
  const laptop = new T.Group(); laptop.position.set(0, -.98, .85); world.add(laptop);
  add(laptop, new T.BoxGeometry(1.25, .07, .7), mat(0x8fb4ff, { metalness: .6, roughness: .25 }));
  const lid = new T.Group(); lid.position.set(0, .04, .34); lid.rotation.x = .28; laptop.add(lid);
  add(lid, new T.BoxGeometry(1.25, .74, .04), glass(0x4fd8ff, .3), 0, .37);
  const bars = [.8, .55, .9, .4].map((w, i) => add(lid, new T.BoxGeometry(w, .045, .012), glow(i === 1 ? 0xff9a3c : 0xbdefff), -(1 - w) / 2, .58 - i * .13, .032));

  // Orbiting document pages, drawn on a canvas so no image files are needed
  function pageTexture(accent) {
    const c = document.createElement('canvas'); c.width = 256; c.height = 340;
    const g = c.getContext('2d');
    g.fillStyle = '#eaf4ff'; g.fillRect(0, 0, 256, 340);
    g.fillStyle = accent; g.fillRect(28, 32, 120, 16);
    g.fillStyle = '#7d93bd';
    [200, 180, 196, 130, 200, 170, 90].forEach((w, i) => g.fillRect(28, 80 + i * 32, w, 9));
    g.fillStyle = accent; // a collaborator's cursor
    g.beginPath(); g.moveTo(150, 190); g.lineTo(208, 236); g.lineTo(180, 238); g.lineTo(166, 264); g.fill();
    const texture = new T.CanvasTexture(c); texture.encoding = T.sRGBEncoding;
    return texture;
  }
  const accents = ['#4fd8ff', '#ff9a3c', '#9b7bff'];
  const textures = accents.map(pageTexture);
  const orbit = new T.Group(); world.add(orbit);
  const pageGeometry = new T.PlaneGeometry(.62, .82);
  const pages = Array.from({ length: 9 }, (_, i) => {
    const page = new T.Mesh(pageGeometry, new T.MeshBasicMaterial({ map: textures[i % 3], transparent: true, opacity: .9, side: T.DoubleSide }));
    page.userData = { angle: i / 9 * Math.PI * 2, radius: 2.55, lift: (i % 3) * .28 - .15, phase: i };
    orbit.add(page);
    return page;
  });

  // Small floating crystals and dust for depth
  const crystals = [[-2.2, 1.6, -.5], [2.3, 1.35, .2], [1.6, 2.1, -1.4]].map(([x, y, z], i) =>
    add(world, new T.OctahedronGeometry(.2), glass(i % 2 ? 0x4fd8ff : 0x9b7bff, .75), x, y, z));
  const points = new Float32Array(600);
  for (let i = 0; i < points.length; i++) points[i] = (Math.random() - .5) * 12;
  const dust = new T.BufferGeometry(); dust.setAttribute('position', new T.BufferAttribute(points, 3));
  scene.add(new T.Points(dust, new T.PointsMaterial({ color: 0x9fdcff, size: .025, transparent: true, opacity: .6 })));

  // Interaction: drag to spin (with inertia), pointer parallax
  let spin = 0, velocity = 0, dragX = null, pointerX = 0, pointerY = 0;
  host.addEventListener('pointerdown', e => { dragX = e.clientX; host.setPointerCapture(e.pointerId); });
  host.addEventListener('pointermove', e => {
    if (dragX === null) return;
    velocity = (e.clientX - dragX) * .006; spin += velocity; dragX = e.clientX;
    if (still) draw(0);
  });
  ['pointerup', 'pointercancel'].forEach(type => host.addEventListener(type, () => { dragX = null; }));
  addEventListener('pointermove', e => { pointerX = e.clientX / innerWidth - .5; pointerY = e.clientY / innerHeight - .5; });

  // An edit sends a small spark: orange goes out (yours), cyan comes in (theirs)
  const sparkGeometry = new T.SphereGeometry(.07, 12, 12);
  let lastSpark = 0, turn = 0;
  addEventListener('collab:edit', ({ detail }) => {
    const now = performance.now();
    if (still || now - lastSpark < 140 || !host.clientWidth) return;
    lastSpark = now;
    const page = pages[turn = (turn + 4) % pages.length];
    const target = world.worldToLocal(page.getWorldPosition(new T.Vector3()));
    const home = new T.Vector3(0, -.6, 1);
    const [from, to] = detail.remote ? [target, home] : [home, target];
    const spark = add(world, sparkGeometry, glow(detail.remote ? 0x4fd8ff : 0xff9a3c));
    const p = { t: 0 };
    gsap.to(p, {
      t: 1, duration: .75, ease: 'power2.inOut',
      onUpdate: () => { spark.position.lerpVectors(from, to, p.t); spark.position.y += Math.sin(p.t * Math.PI) * .8; },
      onComplete: () => { world.remove(spark); spark.material.dispose(); }
    });
    gsap.fromTo(page.scale, { x: 1.3, y: 1.3 }, { x: 1, y: 1, duration: .9, ease: 'elastic.out(1, .5)' });
    bars.forEach((bar, i) => gsap.fromTo(bar.scale, { x: .3 }, { x: 1, duration: .4, delay: i * .04 }));
  });

  const view = { distance: 11.5, height: 3.4 };
  function draw(time) {
    const t = time / 1000;
    if (dragX === null) { velocity *= .94; spin += velocity; }
    world.rotation.y += (spin + pointerX * .5 - .25 - world.rotation.y) * (still ? 1 : .07);
    camera.position.set(0, view.height - pointerY * 1.2, view.distance);
    camera.lookAt(0, -.1, 0);
    pages.forEach(page => {
      const u = page.userData, a = u.angle + t * .12;
      page.position.set(Math.cos(a) * u.radius, u.lift + Math.sin(t + u.phase) * .08, Math.sin(a) * u.radius);
      page.rotation.y = Math.PI / 2 - a;
    });
    penguin.position.y = -.2 + Math.sin(t * 1.6) * .03;
    head.rotation.set(.1 + pointerY * .25, pointerX * .5, Math.sin(t * .7) * .03);
    eyes.forEach(pupil => { pupil.scale.y = t % 4 > 3.86 ? .01 : .08; }); // blink
    crystals.forEach((c, i) => { c.rotation.y = t * .6 + i; c.position.y += Math.sin(t + i * 2) * .0015; });
    renderer.render(scene, camera);
  }

  function resize() {
    const { clientWidth: w, clientHeight: h } = host;
    if (!w || !h) return;
    renderer.setSize(w, h);
    camera.aspect = w / h;
    camera.zoom = Math.min(1, camera.aspect / 1.05); // keep the whole orbit visible in narrow columns
    camera.updateProjectionMatrix();
    if (still) draw(0);
  }
  new ResizeObserver(resize).observe(host);
  resize();

  // Animate only while the stage is visible (hidden on phones, so nothing runs there).
  if (still) return draw(0);
  // The stage sits on the second screen, so the entrance plays the first time it scrolls into view.
  let entered = false;
  function enter() {
    // Entrance: camera glides in, pages fan out from the penguin
    gsap.from(view, { distance: 20, height: 9, duration: 2.2, ease: 'power3.out' });
    gsap.from(pages.map(p => p.userData), { radius: .2, duration: 1.8, stagger: .07, delay: .3, ease: 'power3.out' });
    gsap.from(penguin.scale, { x: 0, y: 0, z: 0, duration: 1.1, delay: .15, ease: 'back.out(1.6)' });
    gsap.from('.work > *', { y: 18, opacity: 0, duration: .8, stagger: .08, ease: 'power2.out', clearProps: 'all' });
  }
  new IntersectionObserver(([entry]) => {
    if (entry.isIntersecting && !entered) { entered = true; enter(); }
    renderer.setAnimationLoop(entry.isIntersecting ? draw : null);
  }, { threshold: .05 }).observe(host);
})();
