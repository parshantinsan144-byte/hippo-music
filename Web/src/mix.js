const presets = {
  "Hip-hop": [5, 5, 3, 0, -2, 0, 2, 1, 3, 2, 3],
  Electronic: [5, 3, 1, -2, -1, 1, 0, 3, 5, 4, 2],
  808: [7, 6, 2, -2, -3, 0, 2, 1, 2, 1, 4],
  Club: [4, 5, 1, -2, -2, 1, 2, 4, 3, 2, 2],
  Vocals: [-3, -2, 0, 1, 3, 4, 3, 2, 0, -1, 0],
  Night: [-5, -3, -1, 0, 2, 2, 1, -1, -3, -5, 0],
  Air: [-2, -1, 0, 0, 0, 1, 2, 3, 5, 6, 0],
  Flat: Array(11).fill(0),
  "My mix": JSON.parse(localStorage.myMix || "null") || Array(11).fill(0),
};
const hz = [31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000, 90],
  filters = [],
  curve = $("#curve"),
  mixer = $("#mixer");
let mixState = JSON.parse(localStorage.hippoEQ || "null") || {
    enabled: false,
    name: "Hip-hop",
    gain: [...presets["Hip-hop"]],
  },
  preamp;
function connectMix(node) {
  preamp = ctx.createGain();
  node.connect(preamp);
  node = preamp;
  hz.forEach((f, i) => {
    const b = ctx.createBiquadFilter();
    b.type = i === 10 ? "lowshelf" : "peaking";
    b.frequency.value = f;
    b.Q.value = 1.4;
    node.connect(b);
    node = b;
    filters.push(b);
  });
  const limiter = ctx.createDynamicsCompressor();
  limiter.threshold.value = -2;
  limiter.knee.value = 1;
  node.connect(limiter).connect(analyser).connect(ctx.destination);
  adjust();
}
function adjust() {
  const { enabled, gain, name } = mixState;
  filters.forEach((b, i) =>
    b.gain.setTargetAtTime(enabled ? gain[i] : 0, ctx.currentTime, 0.012),
  );
  preamp?.gain.setTargetAtTime(
    enabled
      ? 10 ** (-Math.max(0, ...gain.slice(0, 10), gain[1] + gain[10]) / 20)
      : 1,
    ctx.currentTime,
    0.012,
  );
  localStorage.hippoEQ = JSON.stringify(mixState);
  $("#power").textContent = enabled ? "On" : "Off";
  $("#power").classList.toggle("on", enabled);
  $("#mix").classList.toggle("on", enabled);
  all("#presets button").forEach((b) =>
    b.classList.toggle("chosen", b.textContent === name),
  );
  all("#mixer input").forEach((r, i) => {
    r.value = gain[i];
    r.style.setProperty(
      "--fill",
      (i === 10 ? gain[i] / 8 : (gain[i] + 12) / 24) * 100 + "%",
    );
    r.parentNode.querySelector("output").textContent =
      (gain[i] > 0 ? "+" : "") + gain[i] + (i === 10 ? " dB" : "");
  });
  const y = gain.map((g) => 115 - g * 8);
  let svg = "";
  for (let n = 12; n >= 0; n--) {
    let d = "M0 " + (y[0] + n * 4);
    for (let i = 0; i < 10; i++) {
      const x = 50 + i * 100,
        v = y[i] + n * 4 + Math.sin(i + n * 0.22) * n * 2;
      d += " S" + (x - 40) + " " + v + " " + x + " " + v;
    }
    svg +=
      '<path fill="none" stroke="currentColor" opacity="' +
      (n ? 0.21 : 1) +
      '" stroke-width="' +
      (n ? 1.6 : 5) +
      '" d="' +
      d +
      ' H1000"/>';
  }
  curve.innerHTML =
    svg +
    y
      .slice(0, 10)
      .map(
        (v, i) =>
          '<circle cx="' +
          (50 + i * 100) +
          '" cy="' +
          v +
          '" r="10" fill="white" stroke="currentColor" stroke-width="5"/>',
      )
      .join("");
}
function tune(i, g) {
  mixState.enabled = true;
  mixState.name = "";
  mixState.gain[i] = g;
  adjust();
}
for (const name of [
  "Hip-hop",
  "Electronic",
  "808",
  "Club",
  "Vocals",
  "Night",
  "Air",
  "Flat",
  "My mix",
]) {
  const b = document.createElement("button");
  b.textContent = name;
  b.onclick = () => {
    mixState = { name, gain: [...presets[name]], enabled: true };
    adjust();
  };
  $("#presets").append(b);
}
for (const f of hz.slice(0, 10))
  $("#faders").insertAdjacentHTML(
    "beforeend",
    '<label><output></output><input type="range" aria-label="' +
      f +
      ' Hz" min="-12" max="12">' +
      (f >= 1000 ? f / 1000 + "k" : f) +
      "</label>",
  );
all("#mixer input").forEach((r, i) => (r.oninput = () => tune(i, +r.value)));
curve.onpointerdown = (e) => {
  curve.setPointerCapture(e.pointerId);
  curve.onpointermove(e);
};
curve.onpointermove = (e) => {
  if (!curve.hasPointerCapture(e.pointerId)) return;
  const r = curve.getBoundingClientRect();
  tune(
    Math.max(0, Math.min(9, Math.floor(((e.clientX - r.x) * 10) / r.width))),
    Math.max(
      -12,
      Math.min(
        12,
        Math.round((115 - ((e.clientY - r.y) * 230) / r.height) / 8),
      ),
    ),
  );
};
$("#power").onclick = () => {
  mixState.enabled = !mixState.enabled;
  adjust();
};
$("#save").onclick = () => {
  presets["My mix"] = [...mixState.gain];
  localStorage.myMix = JSON.stringify(mixState.gain);
  mixState.name = "My mix";
  adjust();
  $("#save").textContent = "Saved";
  setTimeout(() => ($("#save").textContent = "Save mix"), 1400);
};
$("#mix").onclick = () => mixer.showModal();
$("#close").onclick = () => mixer.close();
adjust();
const mobile = matchMedia("(max-width:850px)");
function drawer(open) {
  body.classList.toggle("drawer", open && mobile.matches);
}
function layout() {
  drawer(false);
  const host = mobile.matches ? $("#mobileHead") : $("header .wrap");
  host.append($("nav"), $("#search"), $("#import"));
  if (!mobile.matches) host.insertBefore($("#mix"), $("#search"));
}
layout();
mobile.onchange = layout;
$("#up").onclick = () => drawer(true);
$("#closeList").onclick = () => drawer(false);
let startY;
dock.ontouchstart = (e) => (startY = e.touches[0].clientY);
dock.ontouchend = (e) => {
  if (startY - e.changedTouches[0].clientY > 40) drawer(true);
};
document.ondragover = (e) => e.preventDefault();
document.ondrop = (e) => {
  e.preventDefault();
  if (e.dataTransfer.files.length) {
    $("#files").files = e.dataTransfer.files;
    $("#files").dispatchEvent(new Event("change"));
  }
};
function refreshArt(t) {
  if (t === current)
    $("#cover").style.cssText = $("#jump .art").style.cssText = art(t);
  render();
}
async function readCover(t) {
  // ID3v2 attached JPEG or PNG artwork.
  const a = new Uint8Array(await t.file.slice(0, 4194304).arrayBuffer());
  if (String.fromCharCode(...a.slice(0, 3)) !== "ID3") return;
  const size = (i, b) => a.slice(i, i + 4).reduce((v, n) => v * b + n, 0);
  for (let i = 10; i + 10 < a.length && i < size(6, 128) + 10;) {
    const n = size(i + 4, a[3] === 4 ? 128 : 256);
    if (!n || i + 10 + n > a.length) return;
    if (String.fromCharCode(...a.slice(i, i + 4)) === "APIC") {
      for (let k = i + 10; k < i + 10 + n; k++)
        if (
          (a[k] === 255 && a[k + 1] === 216) ||
          (a[k] === 137 && a[k + 1] === 80)
        ) {
          if (tracks.includes(t)) {
            t.poster = URL.createObjectURL(
              t.file.slice(
                k,
                i + 10 + n,
                a[k] === 255 ? "image/jpeg" : "image/png",
              ),
            );
            refreshArt(t);
          }
          return;
        }
    }
    i += n + 10;
  }
}
