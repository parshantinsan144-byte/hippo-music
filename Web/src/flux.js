// WebGL 2 shares the Android GLSL programs and instanced draw passes.
const gl = canvas.getContext("webgl2", { alpha: false, antialias: true }),
  programs = {},
  levels = new Float32Array(10),
  fft = new Uint8Array(1024);
let phase = 1,
  yaw = 0,
  pitch = 0,
  last = 0,
  frame = 0;
const defaults = { color: "", speed: 1, density: 100, bass: 1 };
let look = { ...defaults, ...JSON.parse(localStorage.hippoLook || "{}") };
const webVertex = shaders.base
  .replace(
    "uniform vec3 accent;",
    "uniform vec3 accent,tint;uniform float density;",
  )
  .replace(
    "color=vec4(rgb,alpha);",
    `
if(tint.r>=0.)rgb=mix(tint*max(rgb.r,max(rgb.g,rgb.b))*1.28,vec3(1.),min(rgb.r,min(rgb.g,rgb.b))*.85);
if(diameter>1.&&hash(id+row*503)>density)alpha=0.;
color=vec4(rgb,alpha);`,
  );
function compile(type, source) {
  const s = gl.createShader(type);
  gl.shaderSource(s, source);
  gl.compileShader(s);
  if (!gl.getShaderParameter(s, gl.COMPILE_STATUS))
    throw Error(gl.getShaderInfoLog(s));
  return s;
}
function use(name, rgb) {
  let p = programs[name];
  if (!p) {
    const id = gl.createProgram();
    for (const shader of [
      compile(gl.VERTEX_SHADER, webVertex + shaders[name]),
      compile(gl.FRAGMENT_SHADER, shaders.paint),
    ]) {
      gl.attachShader(id, shader);
      gl.deleteShader(shader);
    }
    gl.linkProgram(id);
    if (!gl.getProgramParameter(id, gl.LINK_STATUS))
      throw Error(gl.getProgramInfoLog(id));
    p = programs[name] = { id };
    for (const key of [
      "viewSize",
      "angles",
      "density",
      "tint",
      "accent",
      "t",
      "levels[0]",
      "pass",
      "brush",
    ])
      p[key] = gl.getUniformLocation(id, key);
  }
  gl.useProgram(p.id);
  gl.uniform2f(p.viewSize, canvas.width, canvas.height);
  gl.uniform2f(p.angles, yaw, pitch);
  gl.uniform1f(p.density, look.density / 100);
  const tint = parseInt(look.color.slice(1), 16);
  gl.uniform3f(
    p.tint,
    look.color ? (tint >> 16) / 255 : -1,
    ((tint >> 8) & 255) / 255,
    (tint & 255) / 255,
  );
  gl.uniform1f(p.t, phase);
  gl.uniform1fv(p["levels[0]"], levels);
  gl.uniform3f(
    p.accent,
    (rgb >> 16) / 255,
    ((rgb >> 8) & 255) / 255,
    (rgb & 255) / 255,
  );
  return (pass, brush, geometry, n, k = 1) => {
    gl.uniform1i(p.pass, pass);
    gl.uniform1i(p.brush, brush);
    gl.drawArraysInstanced(geometry, 0, n, k);
  };
}
const fallback = gl ? null : canvas.getContext("2d");
function draw(m) {
  const rgb =
    parseInt(look.color.slice(1), 16) ||
    [0xff8533, 0xfc56c7, 0x47edff, 0x9c75ff, 0x60deff][m - 3] ||
    parseInt(body.style.getPropertyValue("--accent").slice(1), 16);
  if (!gl) {
    const c = fallback;
    c.setTransform(1, 0, 0, 1, 0, 0);
    c.clearRect(0, 0, canvas.width, canvas.height);
    c.translate(canvas.width / 2, canvas.height / 2);
    const r = Math.min(canvas.width, canvas.height) * 0.29;
    c.rotate(yaw + phase * 0.12);
    c.strokeStyle = "#" + rgb.toString(16);
    c.globalAlpha = 0.48;
    for (let j = 0; j < (54 * look.density) / 100; j++) {
      c.beginPath();
      for (let i = 0; i <= 240; i++) {
        const a = (Math.PI * i) / 120,
          d =
            r *
            (0.58 +
              0.008 * j +
              0.16 * Math.sin((3 + m) * a + phase + j * 0.056) +
              levels[j % 10] * 0.3);
        c.lineTo(
          d * Math.cos(a),
          d * Math.sin(a) * Math.cos(pitch + j * 0.018),
        );
      }
      c.stroke();
    }
    return;
  }
  gl.viewport(0, 0, canvas.width, canvas.height);
  gl.enable(gl.BLEND);
  gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
  gl.clearColor(12 / 255, 12 / 255, 14 / 255, 1);
  gl.depthFunc(gl.LEQUAL);
  gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
  let batch = use("field", rgb);
  const points = (p, n, k) => batch(p, 1, gl.POINTS, n, k),
    lines = (p, n, k) => batch(p, 0, gl.LINE_STRIP, n, k),
    strip = (p, b = 2, k) => batch(p, b, gl.TRIANGLE_STRIP, 4, k);
  strip(0);
  points(1, 240);
  batch = use(
    [
      "classic",
      "classic",
      "classic",
      "eclipse",
      "bloom",
      "metro",
      "tunnel",
      "jelly",
    ][m],
    rgb,
  );
  if (m < 3) return points(m, 9600);
  strip(0);
  switch (m) {
    case 3:
      lines(1, 121, 84);
      points(2, 1500);
      strip(3, 4);
      lines(4, 121, 84);
      points(5, 1500);
      strip(6, 2, 2);
      break;
    case 4:
      lines(1, 53, 920);
      points(2, 8, 240);
      strip(3);
      points(4, 210);
      break;
    case 5:
      strip(1, 3);
      gl.enable(gl.DEPTH_TEST);
      batch(2, 5, gl.TRIANGLES, 18, 121);
      lines(3, 2, 121);
      gl.disable(gl.DEPTH_TEST);
      break;
    case 6:
      strip(4, 0, 126);
      strip(1, 0, 126);
      lines(2, 2, 600);
      strip(3);
      break;
    case 7:
      lines(1, 101, 69);
      points(2, 21, 18);
      lines(3, 127, 98);
      points(4, 43, 33);
      strip(5);
  }
}
function previews() {
  canvas.width = 192;
  canvas.height = 132;
  all("#choices canvas").forEach((c, i) => {
    draw(i);
    c.getContext("2d").drawImage(canvas, 0, 0, c.width, c.height);
  });
  resize();
}
function resize() {
  const d = Math.min(devicePixelRatio, 2);
  canvas.width = Math.round(canvas.clientWidth * d);
  canvas.height = Math.round(canvas.clientHeight * d);
  requestDraw();
}
function requestDraw() {
  if (!frame) frame = requestAnimationFrame(update);
}
function update(now) {
  frame = 0;
  if (current.video || !canvas.width || document.hidden) return;
  const dt = Math.min(0.06, (now - last) / 1000);
  last = now;
  if (!media.paused) {
    if (analyser) {
      analyser.getByteFrequencyData(fft);
      let k = 1;
      for (let i = 0; i < 10; i++) {
        let peak = 0,
          end = Math.min(
            1024,
            Math.ceil((44 * 2 ** i * 2048) / ctx.sampleRate),
          );
        for (; k < end; k++) peak = Math.max(peak, fft[k]);
        let delta =
          Math.min(
            1,
            Math.max(0, (peak - 60) / 195) * (i < 3 ? look.bass : 1),
          ) - levels[i];
        levels[i] += delta * (1 - Math.exp(-dt * (delta > 0 ? 65 : 11)));
      }
    }
    phase +=
      dt *
      look.speed *
      (0.66 + (0.85 * (levels[0] + levels[1] + levels[2])) / 3);
    requestDraw();
  }
  draw(scenes.indexOf(mode));
  window.paintStudio?.();
}
function resetScene() {
  yaw = pitch = 0;
  phase = 1;
  requestDraw();
}
canvas.onpointerdown = (e) => canvas.setPointerCapture(e.pointerId);
canvas.onpointermove = (e) => {
  if (canvas.hasPointerCapture(e.pointerId)) {
    yaw += e.movementX * 0.009;
    pitch += e.movementY * 0.009;
    requestDraw();
  }
};
canvas.ondblclick = resetScene;
canvas.onwebglcontextlost = (e) => e.preventDefault();
canvas.onwebglcontextrestored = () => {
  for (let k in programs) delete programs[k];
  resize();
};
new ResizeObserver(resize).observe(canvas);
media.addEventListener("play", requestDraw);
media.addEventListener("loadstart", () => {
  levels.fill(0);
  requestDraw();
});
document.addEventListener("visibilitychange", requestDraw);
