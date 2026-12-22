// Studio panels share the player canvas, library and audio graph.
const lab = document.createElement("dialog");
lab.id = "lab";
const tabs = ["Visualizer", "Music DNA", "DJ Mode", "Clips"];
lab.innerHTML =
  '<div class="labHead"><strong>' +
  icon("studio") +
  ' Studio</strong><button title="Close studio">' +
  icon("close") +
  '</button></div><div id="labTabs">' +
  tabs.map((t) => "<button>" + t + "</button>").join("") +
  '</div><div id="workspace"></div><div id="labStatus" role="status"></div>';
body.append(lab);
const area = $("#workspace"),
  statusText = (s) => ($("#labStatus").textContent = s);
let cleanup = () => {},
  pageId = 0,
  recording = false;
function fillRange(el) {
  el.style.setProperty(
    "--fill",
    (100 * (el.value - (el.min || 0))) / ((el.max || 100) - (el.min || 0)) +
      "%",
  );
}
lab.oninput = (e) => {
  if (e.target.type === "range") fillRange(e.target);
};
function clearPanel() {
  pageId++;
  cleanup();
  cleanup = () => {};
  window.paintStudio = null;
  area.replaceChildren();
  statusText("");
}
function showPanel(i) {
  if (recording) return;
  clearPanel();
  lab.dataset.panel = i;
  all("#labTabs button").forEach((b, n) => {
    b.classList.toggle("selected", n === i);
    b.setAttribute("aria-pressed", n === i);
  });
  if (current.video && i !== 2) {
    area.innerHTML =
      '<div class="audioOnly">' +
      icon("audio") +
      '<h3>Choose an audio track</h3><p>Visuals, Music DNA and Clips are available for audio.</p><button class="hot">Browse audio</button></div>';
    $(".audioOnly button").onclick = () => {
      lab.close();
      tab(false);
      all("#filters button")[1].click();
      drawer(true);
    };
  } else [visualPanel, dnaPanel, djPanel, clipsPanel][i]();
  all("#lab input[type=range]").forEach(fillRange);
  lab.scrollTop = 0;
}
$("#studio").onclick = () => {
  lab.showModal();
  showPanel(current.video ? 2 : 0);
};
all("#labTabs button").forEach((b, i) => (b.onclick = () => showPanel(i)));
$(".labHead button").onclick = () => lab.close();
lab.onclose = clearPanel;
media.addEventListener("loadstart", () => {
  if (lab.open && !recording && lab.dataset.panel !== "2")
    showPanel(+lab.dataset.panel);
});
function trackBlock(t) {
  return (
    '<div class="labSong"><div class="art" style="' +
    art(t) +
    '"></div><div><b>' +
    esc(t.name) +
    "</b><span>" +
    esc(t.artist) +
    '</span></div><button title="Play or pause" class="labToggle"></button></div>'
  );
}
function attachPlay() {
  const button = $(".labToggle");
  const syncButton = () =>
    (button.innerHTML = icon(media.paused ? "play" : "pause"));
  syncButton();
  button.onclick = toggle;
  media.addEventListener("play", syncButton);
  media.addEventListener("pause", syncButton);
  cleanup = () => {
    media.removeEventListener("play", syncButton);
    media.removeEventListener("pause", syncButton);
  };
}
function mirror(dest) {
  const c = dest.getContext("2d");
  window.paintStudio = () => {
    const w = dest.width,
      h = dest.height,
      ratio = Math.min(w, h) / Math.min(canvas.width, canvas.height);
    c.fillStyle = "#0c0c0e";
    c.fillRect(0, 0, w, h);
    c.drawImage(
      canvas,
      (w - canvas.width * ratio) / 2,
      (h - canvas.height * ratio) / 2,
      canvas.width * ratio,
      canvas.height * ratio,
    );
  };
  requestDraw();
}
function visualPanel() {
  area.innerHTML =
    '<div class="labGrid"><section><canvas id="mirror" width="720" height="650" aria-label="Drag to rotate"></canvas>' +
    trackBlock(current) +
    '</section><section class="settings"><h3>Visualizer Studio</h3><div class="scenes">' +
    scenes.map((s) => "<button>" + s + "</button>").join("") +
    '</div><div class="swatches"><button>Auto</button>' +
    ["#ff6026", "#ff52bc", "#ad85ff", "#65e3f9", "#c6ed40"]
      .map(
        (c) =>
          '<button aria-label="' +
          c +
          '" style="background:' +
          c +
          '"></button>',
      )
      .join("") +
    '<input type="color" title="Custom color"></div>' +
    [
      ["speed", "Speed", 0.2, 2, 0.1],
      ["density", "Particles", 5, 100, 1],
      ["bass", "Bass response", 0, 2, 0.1],
      ["angle", "Rotation", -180, 180, 1],
      ["tilt", "Tilt", -90, 90, 1],
    ]
      .map(
        ([id, label, min, max, step]) =>
          "<label>" +
          label +
          '<input aria-label="' +
          label +
          '" data-property="' +
          id +
          '" id="' +
          (id === "bass" ? "sensitivity" : id) +
          '" type="range" min="' +
          min +
          '" max="' +
          max +
          '" step="' +
          step +
          '"><output></output></label>',
      )
      .join("") +
    '<div class="actions"><button id="resetLook">Reset</button><button id="restoreLook">My preset</button><button id="saveLook" class="hot">Save preset</button></div></section></div>';
  attachPlay();
  const mirrorCanvas = $("#mirror");
  mirror(mirrorCanvas);
  function syncLook() {
    all(".scenes button").forEach((b) =>
      b.classList.toggle("selected", b.textContent === mode),
    );
    all(".swatches button").forEach((b) =>
      b.classList.toggle("picked", (b.ariaLabel || "") === look.color),
    );
    $(".swatches input").value =
      look.color || body.style.getPropertyValue("--accent");
    all(".settings label input").forEach((r) => {
      r.value =
        r.id === "angle"
          ? (yaw * 180) / Math.PI
          : r.id === "tilt"
            ? (pitch * 180) / Math.PI
            : look[r.dataset.property];
      r.nextElementSibling.textContent =
        r.value + ({ density: "%", angle: "°", tilt: "°" }[r.id] || "×");
      fillRange(r);
    });
    requestDraw();
  }
  all(".scenes button").forEach(
    (b) =>
      (b.onclick = () => {
        localStorage.scene = mode = b.textContent;
        modes();
        resetScene();
        syncLook();
      }),
  );
  all(".swatches button").forEach(
    (b) =>
      (b.onclick = () => {
        look.color = b.ariaLabel || "";
        syncLook();
      }),
  );
  $(".swatches input").oninput = (e) => {
    look.color = e.target.value;
    syncLook();
  };
  all(".settings label input").forEach(
    (r) =>
      (r.oninput = () => {
        if (r.id === "angle") yaw = (r.value * Math.PI) / 180;
        else if (r.id === "tilt") pitch = (r.value * Math.PI) / 180;
        else look[r.dataset.property] = +r.value;
        syncLook();
      }),
  );
  mirrorCanvas.onpointerdown = (e) =>
    mirrorCanvas.setPointerCapture(e.pointerId);
  mirrorCanvas.onpointermove = (e) => {
    if (mirrorCanvas.hasPointerCapture(e.pointerId)) {
      yaw = Math.atan2(
        Math.sin(yaw + e.movementX * 0.01),
        Math.cos(yaw + e.movementX * 0.01),
      );
      pitch = Math.max(
        -Math.PI / 2,
        Math.min(Math.PI / 2, pitch + e.movementY * 0.01),
      );
      syncLook();
    }
  };
  $("#resetLook").onclick = () => {
    look = { ...defaults };
    resetScene();
    syncLook();
  };
  $("#saveLook").onclick = () => {
    localStorage.hippoLook = JSON.stringify(look);
    localStorage.visualPreset = JSON.stringify({ look, mode, yaw, pitch });
    statusText("Preset saved on this device.");
  };
  $("#restoreLook").onclick = () => {
    if (!localStorage.visualPreset) return statusText("Save a preset first.");
    const v = JSON.parse(localStorage.visualPreset);
    look = v.look;
    mode = localStorage.scene = v.mode;
    yaw = v.yaw;
    pitch = v.pitch;
    modes();
    syncLook();
    statusText("Preset applied.");
  };
  syncLook();
}
function waveHTML(data) {
  return (
    '<div class="signal">' +
    data.wave
      .map((n) => '<i style="height:' + Math.max(3, n * 100) + '%"></i>')
      .join("") +
    "</div>"
  );
}
function dnaPanel() {
  const id = pageId;
  area.innerHTML =
    '<div class="analysis">' +
    trackBlock(current) +
    '<h3>Music DNA</h3><div id="numbers">Listening to the audio…</div></div>';
  attachPlay();
  measure(current)
    .then((d) => {
      if (pageId !== id) return;
      $("#numbers").innerHTML =
        waveHTML(d) +
        '<div class="metrics">' +
        [
          ["Tempo", d.bpm ? d.bpm + " BPM" : "—"],
          ["Key", d.key],
          ["Energy", d.energy + "%"],
          ["Bass", d.bass + "%"],
          ["Mood", d.mood],
        ]
          .map(([k, v]) => "<div><span>" + k + "</span><b>" + v + "</b></div>")
          .join("") +
        "</div><p>Estimated from the first minute or less. Energy uses average loudness, bass measures low-frequency power and mood combines tempo, bass and energy.</p>";
    })
    .catch(() => {
      if (pageId === id)
        $("#numbers").textContent =
          "Analysis unavailable. Try a shorter MP3 or WAV file.";
    });
}
let idle;
function wake() {
  clearTimeout(idle);
  body.classList.remove("quiet");
  if (body.matches(".full"))
    idle = setTimeout(() => {
      if (choices.hidden && body.matches(".full") && !media.paused)
        body.classList.add("quiet");
    }, 2400);
}
window.focusMode = () => {
  wake();
  if (body.matches(".full")) body.requestFullscreen?.().catch(() => {});
  else if (document.fullscreenElement === body)
    document.exitFullscreen().catch(() => {});
};
document.addEventListener("fullscreenchange", () => {
  if (!document.fullscreenElement && body.matches(".full")) {
    choices.hidden = true;
    back();
  }
});
for (const k of ["pointermove", "pointerdown", "keydown", "focusin"])
  document.addEventListener(k, wake);
media.addEventListener("play", wake);
media.addEventListener("pause", wake);

function djPanel() {
  const resume = !media.paused;
  media.pause();
  sound();
  if (!ctx) {
    statusText("Open the offline Hippo.html file or use the local server.");
    return;
  }
  const pool = tracks.filter((t) => !t.video);
  area.innerHTML =
    '<div class="decks">' +
    ["A", "B"]
      .map(
        (letter) =>
          '<section><div class="deckHead"><h3>Deck ' +
          letter +
          '</h3><b>… BPM</b></div><select aria-label="Deck ' +
          letter +
          ' track"></select><div class="shape"></div><input type="range" aria-label="Seek deck ' +
          letter +
          '" min="0" max="1000" value="0"><div class="actions"><button class="run" title="Play deck ' +
          letter +
          '">' +
          icon("play") +
          '</button><button class="setcue">Set cue</button><button class="cue">Cue</button><button class="loop">Loop 4</button></div><label>Tempo<input type="range" min=".5" max="2" step=".001" value="1"><output>1×</output></label><label>Bass<input type="range" min="-18" max="9" value="0"><output>0 dB</output></label><span class="position"></span></section>',
      )
      .join("") +
    '</div><div class="cross"><b>A</b><input id="crossfade" type="range" aria-label="Crossfader" value="50"><b>B</b></div><div class="actions center"><button id="syncDecks" class="hot">Sync B to A</button><button id="drop">Bass drop</button></div>';
  const bus = ctx.createDynamicsCompressor();
  bus.connect(ctx.destination);
  let dropTimer;
  const decks = all(".decks section").map((el, index) => {
    const q = (s) => el.querySelector(s),
      audio = new Audio(),
      source = ctx.createMediaElementSource(audio),
      gain = ctx.createGain(),
      bass = ctx.createBiquadFilter();
    audio.volume = media.volume;
    audio.preload = "auto";
    bass.type = "lowshelf";
    bass.frequency.value = 145;
    source.connect(bass).connect(gain).connect(bus);
    let loop = null,
      cue = 0;
    const select = q("select"),
      [seek, speed, low] = el.querySelectorAll("input");
    pool.forEach((t, i) =>
      select.add(new Option(t.name + " · " + t.artist, i)),
    );
    const first = Math.max(0, pool.indexOf(current));
    select.selectedIndex = (first + index) % pool.length;
    const deck = { audio, gain, bass, low, speed, el };
    const loopBtn = q(".loop");
    function resetLoop() {
      loop = null;
      loopBtn.classList.remove("selected");
    }
    select.onchange = () => {
      const t = pool[select.selectedIndex];
      deck.track = t;
      deck.data = null;
      audio.pause();
      audio.src = mediaURL(t);
      audio.playbackRate = 1;
      speed.value = 1;
      speed.oninput();
      cue = 0;
      resetLoop();
      q(".deckHead b").textContent = "… BPM";
      q(".shape").textContent = "Analysing…";
      q(".cue").textContent = "Cue";
      measure(t)
        .then((d) => {
          if (deck.track !== t) return;
          deck.data = d;
          q(".deckHead b").textContent = (d.bpm || "—") + " BPM";
          q(".shape").innerHTML = waveHTML(d);
        })
        .catch(() => {
          if (deck.track === t) q(".shape").textContent = "Tempo unavailable";
        });
    };
    speed.oninput = () => {
      audio.playbackRate = +speed.value;
      speed.nextElementSibling.textContent = (+speed.value).toFixed(2) + "×";
      fillRange(speed);
    };
    low.oninput = () => {
      bass.gain.setTargetAtTime(+low.value, ctx.currentTime, 0.02);
      low.nextElementSibling.textContent = low.value + " dB";
    };
    deck.start = () => {
      ctx.resume();
      audio.play().catch(() => {
        if (el.isConnected) statusText("Could not play this deck.");
      });
    };
    q(".run").onclick = () => (audio.paused ? deck.start() : audio.pause());
    audio.onpause = audio.onplay = () => {
      q(".run").innerHTML = icon(audio.paused ? "play" : "pause");
      q(".run").classList.toggle("selected", !audio.paused);
    };
    q(".setcue").onclick = () => {
      cue = audio.currentTime;
      q(".cue").textContent = "Cue " + time(cue);
    };
    q(".cue").onclick = () => {
      resetLoop();
      audio.currentTime = cue;
      deck.start();
    };
    loopBtn.onclick = () => {
      if (loop) return resetLoop();
      if (!deck.data?.bpm)
        return statusText("Wait for a tempo estimate before looping.");
      const length = 240 / deck.data.bpm;
      if (audio.duration - audio.currentTime <= length)
        return statusText("Move back at least four beats.");
      loop = { start: audio.currentTime, end: audio.currentTime + length };
      loopBtn.classList.add("selected");
      deck.start();
    };
    seek.oninput = () => {
      resetLoop();
      if (audio.duration)
        audio.currentTime = (audio.duration * seek.value) / 1000;
    };
    deck.resetLoop = resetLoop;
    deck.tick = () => {
      if (loop && audio.currentTime >= loop.end) audio.currentTime = loop.start;
      seek.value = (audio.currentTime / (audio.duration || 1)) * 1000;
      fillRange(seek);
      q(".position").textContent =
        time(audio.currentTime) + " / " + time(audio.duration || 0);
    };
    select.onchange();
    deck.destroy = () => {
      audio.pause();
      audio.removeAttribute("src");
      audio.load();
      for (const n of [source, bass, gain]) n.disconnect();
    };
    return deck;
  });
  const [a, b] = decks,
    cross = $("#crossfade");
  cross.oninput = () => {
    const x = (cross.value * Math.PI) / 200;
    a.gain.gain.setTargetAtTime(Math.cos(x), ctx.currentTime, 0.01);
    b.gain.gain.setTargetAtTime(Math.sin(x), ctx.currentTime, 0.01);
  };
  cross.oninput();
  $("#syncDecks").onclick = () => {
    if (!a.data?.bpm || !b.data?.bpm)
      return statusText("Both decks need an estimated BPM.");
    const rate = (a.data.bpm * a.audio.playbackRate) / b.data.bpm;
    if (rate < 0.5 || rate > 2)
      return statusText("Bring the tempos closer first.");
    b.speed.value = rate;
    b.speed.oninput();
    b.resetLoop();
    const beats = ((a.audio.currentTime - a.data.offset) * a.data.bpm) / 60;
    const pos = ((b.audio.currentTime - b.data.offset) * b.data.bpm) / 60;
    b.audio.currentTime = Math.max(
      0,
      b.data.offset + ((Math.round(pos - beats) + beats) * 60) / b.data.bpm,
    );
    if (!a.audio.paused) b.start();
    statusText("Deck B matched to A’s estimated beat grid.");
  };
  $("#drop").onclick = () => {
    clearTimeout(dropTimer);
    for (const d of decks)
      d.bass.gain.setTargetAtTime(-30, ctx.currentTime, 0.03);
    $("#drop").classList.add("selected");
    dropTimer = setTimeout(() => {
      for (const d of decks) d.low.oninput();
      $("#drop")?.classList.remove("selected");
    }, 900);
  };
  const tick = setInterval(() => decks.forEach((d) => d.tick()), 35);
  cleanup = () => {
    clearInterval(tick);
    clearTimeout(dropTimer);
    decks.forEach((d) => d.destroy());
    bus.disconnect();
    if (resume) play();
  };
}
function clipsPanel() {
  area.innerHTML =
    '<div class="labGrid clips"><section><canvas id="reel" width="540" height="960"></canvas></section><section class="settings">' +
    trackBlock(current) +
    '<h3>Hippo Clips</h3><p>Choose a section of this track. Keep this tab visible while it records in real time.</p><div class="actions lengths"><button>15 sec</button><button>30 sec</button></div><label>Start<input type="range" min="0" step=".1" id="clipStart"><output></output></label><div class="actions"><button id="fromHere">Use current time</button><button id="format">9:16</button></div><button class="hot" id="record">Record clip</button><progress hidden></progress><a id="download" hidden>Download clip</a></section></div>';
  attachPlay();
  const detach = cleanup,
    dest = $("#reel"),
    c = dest.getContext("2d"),
    start = $("#clipStart"),
    button = $("#record"),
    save = $("#download"),
    meter = $("#lab progress");
  let length = 15,
    objectURL,
    stop;
  function range() {
    const duration = media.duration || current.len || 0;
    start.max = Math.max(0, duration - length - 0.1);
    start.oninput();
    all(".lengths button").forEach((b, i) => {
      b.disabled = duration < (i + 1) * 15;
      b.classList.toggle("selected", length === (i + 1) * 15);
    });
    button.disabled = duration < length;
    if (duration < 15) statusText("Choose a track at least 15 seconds long.");
  }
  start.oninput = () => {
    start.nextElementSibling.textContent = time(+start.value);
    fillRange(start);
  };
  all(".lengths button").forEach(
    (b, i) =>
      (b.onclick = () => {
        length = (i + 1) * 15;
        range();
      }),
  );
  $("#fromHere").onclick = () => {
    start.value = media.currentTime;
    start.oninput();
  };
  $("#format").onclick = (e) => {
    dest.height = dest.height === 540 ? 960 : 540;
    e.target.textContent = dest.height === 540 ? "1:1" : "9:16";
    requestDraw();
  };
  range();
  $("#fromHere").click();
  media.addEventListener("loadedmetadata", range);
  const emblem = new Path2D($("header strong path").getAttribute("d"));
  window.paintStudio = () => {
    const h = dest.height;
    c.fillStyle = "#0c0c0e";
    c.fillRect(0, 0, 540, h);
    const scale = 540 / Math.min(canvas.width, canvas.height);
    const w = canvas.width * scale,
      v = canvas.height * scale;
    c.drawImage(canvas, (540 - w) / 2, (h - v) / 2, w, v);
    const shade = c.createLinearGradient(0, h - 156, 0, h);
    shade.addColorStop(0, "transparent");
    shade.addColorStop(1, "#0c0c0e");
    c.fillStyle = shade;
    c.fillRect(0, h - 156, 540, 156);
    c.fillStyle = body.style.getPropertyValue("--accent");
    c.save();
    c.translate(24, 18);
    c.fill(emblem);
    c.restore();
    c.fillStyle = "white";
    c.font = "44px Title";
    c.fillText(current.name.toUpperCase(), 30, h - 58, 475);
    c.font = "20px Space";
    c.fillText(current.artist, 32, h - 26, 470);
  };
  requestDraw();
  const lock = (value) => {
    recording = value;
    meter.hidden = !value;
    for (const el of all("#lab button, #lab input"))
      if (el !== button) el.disabled = value;
    if (!value) range();
    button.textContent = value ? "Cancel recording" : "Record clip";
  };
  button.onclick = async () => {
    if (recording) return stop?.(false);
    if (!window.MediaRecorder || !dest.captureStream)
      return statusText(
        "Recording is unavailable in this browser. Try Chrome.",
      );
    sound();
    if (!ctx || !media.duration || media.muted || !media.volume)
      return statusText("Load the track and turn up the player volume first.");
    const before = media.currentTime,
      paused = media.paused,
      repeat = media.loop;
    let recorder,
      stream,
      sink,
      timer,
      finished = false;
    const chunks = [];
    const finish = (ok) => {
      if (finished) return;
      finished = true;
      clearInterval(timer);
      document.removeEventListener("visibilitychange", hidden);
      if (recorder?.state === "recording") recorder.stop();
      if (sink) analyser.disconnect(sink);
      stream?.getTracks().forEach((t) => t.stop());
      media.pause();
      media.loop = repeat;
      media.currentTime = before;
      if (!paused) play();
      lock(false);
      statusText(ok ? "Finishing clip…" : "Recording cancelled.");
      if (ok)
        recorder.onstop = () => {
          if (!save.isConnected) return;
          const data = new Blob(chunks, { type: recorder.mimeType });
          if (!data.size)
            return statusText("No frames recorded. Please retry.");
          if (objectURL) URL.revokeObjectURL(objectURL);
          save.href = objectURL = URL.createObjectURL(data);
          save.download =
            "Hippo-" +
            current.name.replace(/[^a-z0-9_-]/gi, "_") +
            (data.type.includes("mp4") ? ".mp4" : ".webm");
          save.hidden = false;
          statusText(
            "Clip ready · " + (data.size / 1048576).toFixed(1) + " MB",
          );
        };
    };
    const hidden = () => {
      if (document.hidden) finish(false);
    };
    stop = finish;
    try {
      lock(true);
      save.hidden = true;
      meter.value = 0;
      meter.max = length;
      media.pause();
      media.loop = false;
      media.currentTime = +start.value;
      document.addEventListener("visibilitychange", hidden);
      if (media.seeking)
        await new Promise((resolve) =>
          media.addEventListener("seeked", resolve, { once: true }),
        );
      if (finished) return;
      stream = dest.captureStream(30);
      sink = ctx.createMediaStreamDestination();
      analyser.connect(sink);
      stream.addTrack(sink.stream.getAudioTracks()[0]);
      const mimeType = [
        "video/webm;codecs=vp8,opus",
        "video/mp4",
        "video/webm",
      ].find((m) => MediaRecorder.isTypeSupported(m));
      recorder = new MediaRecorder(
        stream,
        mimeType ? { mimeType, videoBitsPerSecond: 3500000 } : {},
      );
      recorder.ondataavailable = (e) => {
        if (e.data.size) chunks.push(e.data);
      };
      recorder.onerror = () => finish(false);
      requestDraw();
      await media.play();
      if (finished) return;
      recorder.start();
      statusText("Recording · keep this tab visible");
      timer = setInterval(() => {
        meter.value = media.currentTime - +start.value;
        if (meter.value >= length - 0.02 || media.ended) finish(true);
        else if (media.paused) finish(false);
      }, 30);
    } catch {
      finish(false);
      statusText("Recording failed. Try Chrome with a playable audio file.");
    }
  };
  cleanup = () => {
    if (recording) stop(false);
    detach();
    media.removeEventListener("loadedmetadata", range);
    if (objectURL) URL.revokeObjectURL(objectURL);
  };
}
