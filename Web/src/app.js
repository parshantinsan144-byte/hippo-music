const $ = (q) => document.querySelector(q),
  all = (q) => [...document.querySelectorAll(q)];
const icons = {
  studio:
    "M12 2Q12 12 22 12Q12 12 12 22Q12 12 2 12Q12 12 12 2ZM19 2v5m-2.5-2.5h5",
  close: "M5 5L19 19M5 19L19 5",
  mix: "M5 3v8m0 5v5m7-18v3m0 5v10m7-18v10m0 5v3M2 11h6v5H2zM9 6h6v5H9zM16 13h6v5h-6z",
  library: "M4 4v16M9 4v16M14 5l5 15M3 7h2m3 10h2m5-9 2-.5",
  heart: "M12 21C-7 10 5-2 12 6C19-2 31 10 12 21Z",
  wave: "M2 10v4m4-8v12m4-15v18m4-13v8m4-11v14m4-9v4",
  eq: "M3 9v7m5-13v18m5-14v11m5-13v14m5-10v6",
  search: "M17 10.5a6.8 6.8 0 1 1-13.6 0 6.8 6.8 0 1 1 13.6 0M16 16l5 5",
  plus: "M5 12h14M12 5v14",
  up: "M5 16l7-7 7 7",
  down: "M5 9l7 7 7-7",
  shuffle:
    "M3 6h2c6 0 7 12 12 12h4l-3 3m3-3-3-3M3 18h2q2 0 4-3m6-8q1-1 3-1h3l-3-3m3 3-3 3",
  repeat:
    "M4 11V8a3 3 0 013-3h12l-3-3m3 3-3 3M20 13v3a3 3 0 01-3 3H5l3 3m-3-3 3-3",
  prev: "M5 5h1v14H5zM19 5L8 12l11 7z",
  next: "M19 5h-1v14h1zM5 5l11 7-11 7z",
  play: "M7 4.5Q7 3 8.5 4L21 12 8.5 20Q7 21 7 19z",
  pause: "M6 5h3v14H6zM15 5h3v14h-3z",
  expand: "M4 10V4h6m4 0h6v6m0 4v6h-6m-4 0H4v-6",
  pip: "M10 18H3V5h18v5M13 13h9v7h-9z",
  audio:
    "M9 17V5l11-2v12M9 17a3 3 0 11-6 0 3 3 0 116 0M20 15a3 3 0 11-6 0 3 3 0 116 0",
  video: "M5 5h14q2 0 2 2v10q0 2-2 2H5q-2 0-2-2V7q0-2 2-2M10 9l5 3-5 3z",
  clock: "M21 12a9 9 0 11-18 0 9 9 0 1118 0M12 7v5l3 2",
  sort: "M3 5h12M3 11h8M3 17h4M18 8v12l-3-3m3 3 3-3",
  more: "M5 12h.1M12 12h.1M19 12h.1",
  volume: "M3 9h4l5-5v16l-5-5H3zM16 9q3 3 0 6m3-9q6 6 0 12",
  mute: "M3 9h4l5-5v16l-5-5H3zM16 10l5 5m0-5-5 5",
};
const icon = (k) =>
  `<svg aria-hidden="true" viewBox="0 0 24 24" fill="${["prev", "next", "play", "pause"].includes(k) ? "currentColor" : "none"}" stroke="currentColor" stroke-width="${k === "more" ? 3.7 : k === "eq" ? 2.6 : 1.85}" stroke-linecap="round" stroke-linejoin="round"><path d="${icons[k]}"/></svg>`;
all("[data-i]").forEach((el) =>
  el.insertAdjacentHTML("afterbegin", icon(el.dataset.i)),
);
const media = $("video"),
  dock = $("footer"),
  body = document.body,
  canvas = $("canvas"),
  menu = $("#menu"),
  choices = $("#choices");
const tracks = [
  ["Night Shift", "Kairo", "Hip-Hop", 63],
  ["Overdrive", "Neon District", "Electronic", 45],
  ["Phase Shift", "VØLT", "Techno", 42],
  ["Redline", "Juno West", "Trap", 69],
  ["After Hours", "Aeris", "Ambient", 53],
  ["Off Leash", "Riot Kid", "Bass", 41],
].map(([name, artist, genre, len], id) => ({
  name,
  artist,
  genre,
  len,
  id,
  art: id,
  video: id === 1,
  url: id + (id === 1 ? ".mp4" : ".mp3"),
}));
let manualOrder = JSON.parse(localStorage.hippoOrder || "[]");
let current = tracks[0],
  liked = new Set(JSON.parse(localStorage.hippoLikes || "[]")),
  filter = "All",
  favorites = false,
  sort =
    manualOrder.length && localStorage.hippoManual === "yes"
      ? "Manual"
      : "Default",
  shuffle = false,
  mode = localStorage.scene || "Eclipse",
  queue = [],
  ctx,
  analyser,
  db,
  timer;
const time = (s) =>
  Math.floor(s / 60) + ":" + String(Math.floor(s % 60)).padStart(2, "0");
const art = (t) =>
  t.file
    ? t.poster
      ? "background:center/cover url(" + t.poster + ")"
      : "background:center/cover url(vinyl.svg)"
    : "background-position:" +
      (t.art % 3) * 50 +
      "% " +
      Math.floor(t.art / 3) * 100 +
      "%";
const esc = (s) =>
  s.replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;");
function notify(s) {
  clearTimeout(timer);
  $("#toast").textContent = s;
  $("#toast").hidden = false;
  timer = setTimeout(() => ($("#toast").hidden = true), 3000);
}
function orderedTracks() {
  const a = tracks.slice();
  if (sort === "Manual") {
    const rank = new Map(manualOrder.map((id, i) => [id, i]));
    a.sort(
      (a, b) => (rank.get(a.id) ?? Infinity) - (rank.get(b.id) ?? Infinity),
    );
  }
  if (sort === "Title") a.sort((a, b) => a.name.localeCompare(b.name));
  if (sort === "Duration") a.sort((a, b) => a.len - b.len);
  if (sort === "Newest") a.reverse();
  return a;
}
function list() {
  return orderedTracks().filter(
    (t) =>
      (!favorites || liked.has(t.id)) &&
      (filter === "All" || t.video === (filter === "Video")) &&
      [t.name, t.artist, t.genre]
        .join(" ")
        .toLowerCase()
        .includes($("#search input").value.trim().toLowerCase()),
  );
}
function setSort(value) {
  sort = value;
  $("#sort").innerHTML = icon("sort") + sort;
  $("#sort").title = "Sort · " + sort;
  localStorage.hippoManual = sort === "Manual" ? "yes" : "no";
}
const rows = $("#rows");
let drag = null;
function render() {
  if (drag) cancelMove();
  $("#love").classList.toggle("on", liked.has(current.id));
  $("#rows").replaceChildren();
  list().forEach((t, i) => {
    let el = document.createElement("div"),
      active = t === current;
    el.className = "grid track" + (active ? " selected" : "");
    el.tabIndex = 0;
    el.track = t;
    el.setAttribute("aria-keyshortcuts", "Alt+ArrowUp Alt+ArrowDown");
    el.innerHTML = `<div class="num">${active ? icon("eq") : String(i + 1).padStart(2, "0")}</div><div class="name"><div class="art" style="${art(t)}"></div><div><b>${esc(t.name)}</b><span>${esc(t.artist)}</span></div>${t.video ? icon("video") : ""}</div><div>${esc(t.artist)}</div><div>${t.genre}</div><div>${t.len ? time(t.len) : "–"}</div><button title="Like" class="${liked.has(t.id) ? "on" : ""}">${icon("heart")}</button><button title="More">${icon("more")}</button>`;
    el.onclick = (e) => {
      let btn = e.target.closest("button");
      if (!btn) select(t, el.querySelector(".art"));
      else if (btn.title === "Like") like(t);
      else
        popup(btn, {
          "Play now": () => select(t),
          "Play next": () => {
            queue.unshift(t);
            notify("Playing next • " + t.name);
          },
          [liked.has(t.id) ? "Unlike" : "Like"]: () => like(t),
          ...(t.file ? { "Remove from library": () => remove(t) } : {}),
        });
    };
    el.onkeydown = (e) => {
      if (
        e.target === el &&
        e.altKey &&
        ["ArrowUp", "ArrowDown"].includes(e.key)
      ) {
        e.preventDefault();
        moveTrack(t, i + (e.key === "ArrowUp" ? -1 : 1), true);
        return;
      }
      if (e.target === el && e.key === "Enter") el.click();
    };
    $("#rows").append(el);
  });
  if (!$("#rows").children.length)
    $("#rows").textContent =
      favorites && !liked.size
        ? "Tap a heart to save your first track."
        : "No matching tracks.";
}
function popup(btn, actions) {
  let r = btn.getBoundingClientRect();
  menu.replaceChildren();
  for (let [name, fn] of Object.entries(actions)) {
    let b = document.createElement("button");
    b.textContent = name;
    b.onclick = () => {
      menu.hidden = true;
      fn();
    };
    menu.append(b);
  }
  menu.hidden = false;
  menu.style.right = Math.max(8, innerWidth - r.right) + "px";
  menu.style.top =
    Math.min(innerHeight - menu.offsetHeight - 10, r.bottom + 3) + "px";
}
document.addEventListener("pointerdown", (e) => {
  if (!menu.contains(e.target)) menu.hidden = true;
  if (!$("#mode").contains(e.target)) choices.hidden = true;
});
window.onscroll = () => (menu.hidden = true);
function like(t) {
  if (!liked.delete(t.id)) liked.add(t.id);
  localStorage.hippoLikes = JSON.stringify([...liked]);
  render();
}
$("#love").onclick = () => like(current);
$("#search input").oninput = render;
function tab(l) {
  favorites = l;
  $("#library").classList.toggle("active", !l);
  $("#likes").classList.toggle("active", l);
  $("h2").textContent = l ? "Liked" : "Tracks";
  $("#search input").value = "";
  $("#filters button").click();
}
$("#library").onclick = () => {
  tab(false);
  drawer(true);
};
$("#likes").onclick = () => {
  tab(true);
  drawer(true);
};
all("#filters button").forEach(
  (b) =>
    (b.onclick = () => {
      filter = b.textContent;
      all("#filters button").forEach((c) =>
        c.classList.toggle("active", c === b),
      );
      render();
    }),
);
$("#sort").onclick = () =>
  popup(
    $("#sort"),
    Object.fromEntries(
      ["Default", "Manual", "Title", "Duration", "Newest"].map((s) => [
        s,
        () => {
          setSort(s);
          render();
        },
      ]),
    ),
  );
function sync() {
  const len = media.duration || current.len || 0,
    pos = media.currentTime || 0;
  all(".timeline").forEach((el) => {
    el.firstElementChild.textContent = time(pos);
    el.lastElementChild.textContent = time(Math.round(len));
    let range = el.querySelector("input");
    range.value = len ? (1000 * pos) / len : 0;
    range.style.setProperty("--fill", range.value / 10 + "%");
  });
}
media.ontimeupdate = media.ondurationchange = sync;
all(".timeline input").forEach(
  (r) =>
    (r.oninput = () => {
      if (media.duration) media.currentTime = (media.duration * r.value) / 1000;
    }),
);
function sound() {
  if (!ctx && (location.protocol !== "file:" || window.packed)) {
    ctx = new AudioContext();
    analyser = ctx.createAnalyser();
    analyser.fftSize = 2048;
    analyser.smoothingTimeConstant = 0.52;
    connectMix(ctx.createMediaElementSource(media));
  }
  ctx?.resume();
}
async function play() {
  try {
    sound();
    await media.play();
  } catch (e) {
    if (e.name !== "AbortError")
      notify("Could not play this file. Try MP3 or MP4.");
  }
}
function toggle() {
  media.paused ? play() : media.pause();
}
media.onplay = media.onpause = () =>
  all("[data-i=play]").forEach((b) => {
    b.title = media.paused ? "Play" : "Pause";
    b.innerHTML = icon(b.title.toLowerCase());
  });
async function load(t, start) {
  current = t;
  $("#cover").style.cssText = $("#jump .art").style.cssText = art(t);
  $("h1").textContent = $("#jump b").textContent = t.name;
  $("#artist").textContent = $("#jump span").textContent = t.artist;
  body.classList.toggle("movie", t.video);
  body.classList.remove("mini");
  $("#picture").hidden = !t.video;
  if (!t.video && document.pictureInPictureElement)
    document.exitPictureInPicture();
  body.style.setProperty(
    "--accent",
    ["#ff6026", "#62aaff", "#bb98ff", "#ff5050", "#42e5dc", "#cdea42"][t.art] ||
      "#ff6026",
  );
  choices.hidden = true;
  modes();
  render();
  media.pause();
  if (window.Hippo && !t.file && !t.blob) {
    const data = await (await fetch(t.url)).blob();
    t.blob = URL.createObjectURL(
      data.slice(0, data.size, t.video ? "video/mp4" : "audio/mpeg"),
    );
    if (current !== t) return;
  }
  media.src = t.blob || window.packed?.[t.url] || t.url;
  sync();
  if (start) play();
}
function select(t, from) {
  const r = from?.getBoundingClientRect();
  const opening = body.matches(".drawer");
  drawer(false);
  dock.hidden = false;
  load(t, true);
  if (
    t.video &&
    !body.matches(".full,.pip") &&
    !document.pictureInPictureElement
  )
    scrollTo({ top: 0, behavior: "smooth" });
  if (matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  if (opening)
    dock.animate([{ transform: "translateY(100%)" }, { transform: "none" }], {
      duration: 300,
      easing: "ease-out",
    });
  if (!r) return;
  let dest = $("#jump .art"),
    d = dest.getBoundingClientRect(),
    copy = dest.cloneNode();
  copy.style.cssText +=
    ";position:fixed;z-index:12;pointer-events:none;left:" +
    d.x +
    "px;top:" +
    (innerHeight - dock.offsetHeight / 2 - d.height / 2) +
    "px";
  body.append(copy);
  dest.animate([{ opacity: 0 }, { opacity: 0, offset: 0.75 }, { opacity: 1 }], {
    duration: 510,
  });
  copy.animate(
    [
      {
        transform:
          "translate(" +
          (r.x - d.x) +
          "px," +
          (r.y - innerHeight + dock.offsetHeight / 2 + d.height / 2) +
          "px) rotate(-12deg) scale(1.3)",
      },
      { transform: "translateY(-14px) scale(1.15)", offset: 0.76 },
      { transform: "none" },
    ],
    { duration: 510, easing: "cubic-bezier(.33,.05,.3,1)" },
  ).onfinish = () => copy.remove();
}
function step(dir) {
  if (dir === 1 && queue.length) return select(queue.shift());
  let a = list();
  if (!a.length) a = orderedTracks();
  let i = a.indexOf(current);
  if (i < 0 && dir < 0) i = 0;
  select(
    a[
      (i +
        (shuffle && a.length > 1
          ? 1 + Math.floor(Math.random() * (a.length - 1))
          : dir) +
        a.length) %
        a.length
    ],
  );
}
media.onended = () => {
  if (!recording) step(1);
};
for (let [k, f] of [
  ["prev", () => step(-1)],
  ["play", toggle],
  ["next", () => step(1)],
])
  all("[data-i=" + k + "]").forEach((b) => (b.onclick = f));
$("#repeat").onclick = (e) =>
  e.currentTarget.classList.toggle("on", (media.loop = !media.loop));
$("#shuffle").onclick = (e) =>
  e.currentTarget.classList.toggle("on", (shuffle = !shuffle));
$("#jump").onclick = () => {
  body.classList.remove("mini");
  scrollTo({ top: 0, behavior: "smooth" });
};
const level = $("#level");
level.oninput = () => {
  media.volume = level.value / 100;
  media.muted = !media.volume;
  level.style.setProperty("--fill", level.value + "%");
  $("#volume").innerHTML = icon(media.muted ? "mute" : "volume");
};
level.oninput();
let lastVolume = 85;
$("#volume").onclick = () => {
  if (+level.value) {
    lastVolume = level.value;
    level.value = 0;
  } else level.value = lastVolume;
  level.oninput();
};
function modes() {
  $("#effects").innerHTML = icon("wave") + mode + icon("down");
  choices.replaceChildren();
  for (let s of scenes) {
    let b = document.createElement("button");
    b.textContent = s;
    const preview = document.createElement("canvas");
    preview.width = 128;
    preview.height = 88;
    b.prepend(preview);
    b.classList.toggle("on", s === mode);
    b.onclick = () => {
      mode = localStorage.scene = s;
      resetScene();
      choices.hidden = true;
      modes();
    };
    choices.append(b);
  }
}
$("#effects").onclick = () => {
  choices.hidden = !choices.hidden;
  if (!choices.hidden) previews();
};
function mini() {
  if (body.matches(".full")) back();
  body.classList.add("mini");
}
$("#restore").onclick = () => body.classList.remove("mini");
$("#picture").onclick = async () => {
  if (window.Hippo) return Hippo.pip();
  try {
    if (document.pictureInPictureElement) await document.exitPictureInPicture();
    else await media.requestPictureInPicture();
  } catch {
    mini();
  }
};
$("#visual").onclick = $("#expand").onclick = () => {
  body.classList.remove("mini");
  body.classList.toggle("full");
  window.focusMode?.();
  $("#expand").innerHTML = icon(body.matches(".full") ? "close" : "expand");
  $("#expand").title = body.matches(".full") ? "Exit focus" : "Focus";
};
function back() {
  if (!menu.hidden || !choices.hidden) {
    menu.hidden = choices.hidden = true;
    return true;
  }
  if (body.matches(".drawer")) {
    drawer(false);
    return true;
  }
  if (body.matches(".full,.mini")) {
    body.classList.remove("full", "mini");
    window.focusMode?.();
    $("#expand").innerHTML = icon("expand");
    $("#expand").title = "Focus";
    return true;
  }
  return false;
}
document.onkeydown = (e) => {
  if ($("dialog[open]")) return;
  if (e.key === "Escape") back();
  if (e.code === "Space" && e.target === body) {
    e.preventDefault();
    toggle();
  }
};
function add(t) {
  t.url = URL.createObjectURL(t.file);
  tracks.push(t);
  let probe = document.createElement("video");
  probe.preload = "metadata";
  probe.onloadedmetadata = () => {
    t.len = Math.round(probe.duration);
    render();
  };
  if (t.video) {
    probe.muted = true;
    probe.preload = "auto";
    probe.onloadeddata = () => {
      const c = document.createElement("canvas");
      c.width = c.height = 160;
      const s = Math.min(probe.videoWidth, probe.videoHeight);
      if (!s) return;
      c.getContext("2d").drawImage(
        probe,
        (probe.videoWidth - s) / 2,
        (probe.videoHeight - s) / 2,
        s,
        s,
        0,
        0,
        160,
        160,
      );
      t.poster = c.toDataURL("image/jpeg");
      refreshArt(t);
    };
  } else readCover(t);
  probe.src = t.url;
}
function remove(t) {
  manualOrder = manualOrder.filter((id) => id !== t.id);
  localStorage.hippoOrder = JSON.stringify(manualOrder);
  if (t === current) load(tracks[0], false);
  queue = queue.filter((x) => x !== t);
  tracks.splice(tracks.indexOf(t), 1);
  URL.revokeObjectURL(t.url);
  if (t.poster) URL.revokeObjectURL(t.poster);
  liked.delete(t.id);
  localStorage.hippoLikes = JSON.stringify([...liked]);
  db?.transaction("songs", "readwrite").objectStore("songs").delete(t.id);
  render();
}
const scenes = [
  "Knot",
  "Nova",
  "Terrain",
  "Eclipse",
  "Bloom",
  "Metro",
  "Slipstream",
  "Jelly",
];
const openDB = indexedDB.open("hippo", 1);
openDB.onupgradeneeded = () =>
  openDB.result.createObjectStore("songs", { keyPath: "id" });
openDB.onsuccess = () => {
  db = openDB.result;
  db.transaction("songs").objectStore("songs").getAll().onsuccess = (e) => {
    e.target.result.forEach(add);
    render();
  };
};
$("#import").onclick = () => $("#files").click();
$("#files").onchange = (e) => {
  const files = [...e.target.files].filter((f) =>
    /^(audio|video)\//.test(f.type),
  );
  if (!files.length) return notify("Choose an audio or video file.");
  for (let file of files) {
    const video = file.type.startsWith("video");
    file = new File([file], file.name, { type: file.type });
    const t = {
      id: crypto.randomUUID(),
      file,
      video,
      genre: video ? "Video" : "Audio",
      artist: "Local file",
      name: file.name.replace(/\.[^.]+$/, ""),
      art: 0,
    };
    if (db) {
      const tx = db.transaction("songs", "readwrite");
      tx.objectStore("songs").put(t);
      tx.onabort = () =>
        notify("Storage full. Import available for this session only.");
    } else notify("Import available for this session only.");
    add(t);
  }
  e.target.value = "";
  if (sort === "Manual") {
    manualOrder = [
      ...tracks
        .slice(-files.length)
        .reverse()
        .map((t) => t.id),
      ...manualOrder,
    ];
    localStorage.hippoOrder = JSON.stringify(manualOrder);
  } else setSort("Newest");
  tab(false);
  drawer(true);
};
setSort(sort);
load(current, false);

// Move within the visible slots only. A filtered audio drag leaves hidden videos in place.
function moveTrack(track, to, keyboard = false) {
  const visible = list(),
    from = visible.indexOf(track);
  if (from < 0 || to === from || to < 0 || to >= visible.length) return;
  const slots = new Set(visible);
  visible.splice(from, 1);
  visible.splice(to, 0, track);
  let k = 0;
  manualOrder = orderedTracks().map((t) =>
    slots.has(t) ? visible[k++].id : t.id,
  );
  localStorage.hippoOrder = JSON.stringify(manualOrder);
  setSort("Manual");
  render();
  const row = rows.children[to];
  if (keyboard) row.focus({ preventScroll: true });
  row.scrollIntoView({ block: "nearest" });
  if (!matchMedia("(prefers-reduced-motion: reduce)").matches)
    row.animate(
      [
        { backgroundColor: "color-mix(in srgb,var(--accent) 28%,transparent)" },
        { backgroundColor: getComputedStyle(row).backgroundColor },
      ],
      { duration: 410 },
    );
}
function cancelMove() {
  if (!drag) return;
  cancelAnimationFrame(drag.frame);
  drag.ghost?.remove();
  drag.row.classList.remove("lifted");
  drag.marker?.classList.remove("insert-before", "insert-after");
  body.classList.remove("sorting");
  if (rows.hasPointerCapture(drag.pointer))
    rows.releasePointerCapture(drag.pointer);
  drag = null;
}
function indicate(d) {
  const box = rows.getBoundingClientRect();
  const inside =
    d.x >= box.left &&
    d.x <= box.right &&
    d.y >= box.top - 8 &&
    d.y <= box.bottom + 8;
  const first = rows.firstElementChild.getBoundingClientRect();
  const count = rows.children.length;
  const pos = (d.y - first.top) / first.height;
  // Dropping at a row's centre moves the dragged track into that row's slot.
  const gap = Math.max(
    0,
    Math.min(count, Math.floor(pos + (pos > d.from + 0.5 ? 0.56 : 0.44))),
  );
  const after = gap > d.from;
  const target = inside ? gap - (after ? 1 : 0) : -1;
  if (d.to !== target) {
    d.marker?.classList.remove("insert-before", "insert-after");
    d.to = target;
    d.marker = target >= 0 && target !== d.from ? rows.children[target] : null;
    d.marker?.classList.add(after ? "insert-after" : "insert-before");
  }
  d.ghost.style.opacity = inside ? "0.94" : "0.45";
  d.ghost.style.transform =
    "translate3d(" +
    Math.max(-24, Math.min(24, d.x - d.startX)) +
    "px," +
    (d.y - d.startY) +
    "px,0)";
}
function scrollDrag() {
  const d = drag;
  if (!d?.ghost) return;
  const box = rows.getBoundingClientRect();
  if (
    d.x >= box.left &&
    d.x <= box.right &&
    d.y >= box.top - 8 &&
    d.y <= box.bottom + 8
  ) {
    const speed =
      Math.max(0, 42 - (box.bottom - d.y)) - Math.max(0, 42 - (d.y - box.top));
    if (speed) {
      rows.scrollTop += Math.sign(speed) * Math.ceil(Math.abs(speed) / 4);
      indicate(d);
    }
  }
  d.frame = requestAnimationFrame(scrollDrag);
}
rows.addEventListener("pointerdown", (e) => {
  const row = e.target.closest(".track");
  if (
    !row ||
    e.button !== 0 ||
    !e.isPrimary ||
    e.target.closest("button") ||
    rows.children.length < 2
  )
    return;
  if (e.pointerType === "touch" && !e.target.closest(".num")) return;
  drag = {
    row,
    pointer: e.pointerId,
    startX: e.clientX,
    startY: e.clientY,
    from: [...rows.children].indexOf(row),
  };
});
window.addEventListener("pointermove", (e) => {
  const d = drag;
  if (!d || d.pointer !== e.pointerId) return;
  d.x = e.clientX;
  d.y = e.clientY;
  if (!d.ghost) {
    if (Math.hypot(d.x - d.startX, d.y - d.startY) < 6) return;
    rows.setPointerCapture(d.pointer);
    const r = d.row.getBoundingClientRect();
    d.ghost = d.row.cloneNode(true);
    d.ghost.setAttribute("aria-hidden", "true");
    d.ghost.inert = true;
    d.ghost.classList.add("drag-copy");
    Object.assign(d.ghost.style, {
      top: r.top + "px",
      left: r.left + "px",
      width: r.width + "px",
      height: r.height + "px",
    });
    body.append(d.ghost);
    body.classList.add("sorting");
    d.row.classList.add("lifted");
    d.frame = requestAnimationFrame(scrollDrag);
  }
  indicate(d);
});
window.addEventListener("pointerup", (e) => {
  const d = drag;
  if (!d || d.pointer !== e.pointerId) return;
  if (d.ghost) {
    d.x = e.clientX;
    d.y = e.clientY;
    indicate(d);
  }
  cancelMove();
  if (d.ghost) moveTrack(d.row.track, d.to);
});
window.addEventListener("pointercancel", cancelMove);
window.addEventListener("blur", cancelMove);
rows.addEventListener("lostpointercapture", (e) => {
  if (drag?.ghost && e.target === rows) cancelMove();
});
window.addEventListener(
  "keydown",
  (e) => {
    if (drag && e.key === "Escape") {
      e.stopPropagation();
      e.preventDefault();
      cancelMove();
    }
  },
  true,
);
