// Analyse decoded PCM locally. Return only a small feature set, never retain the samples.
const measurements = new WeakMap();
function mediaURL(t) {
  return t.blob || window.packed?.[t.url] || t.url;
}
function features(x, sr) {
  const wave = [],
    env = [],
    chroma = new Float64Array(12);
  let total = 0,
    bass = 0,
    low = 0,
    peak = 0;
  const step = Math.round(sr / 200),
    a = 1 - Math.exp((-2 * Math.PI * 150) / sr);
  for (let i = 0; i < x.length; i += step) {
    let power = 0;
    for (let j = i; j < Math.min(x.length, i + step); j++) {
      low += a * (x[j] - low);
      bass += low * low;
      power += x[j] * x[j];
    }
    total += power;
    env.push(power / step);
  }
  for (let i = 0; i < 150; i++) {
    let v = 0;
    for (
      let j = Math.floor((i * env.length) / 150);
      j < ((i + 1) * env.length) / 150;
      j++
    )
      v = Math.max(v, env[j] || 0);
    wave.push(Math.sqrt(v));
    peak = Math.max(peak, Math.sqrt(v));
  }
  const pulse = env.map((v, i) => Math.max(0, v - (env[i - 2] || 0)));
  let best = 0,
    bpm = 0,
    offset = 0;
  const rate = sr / step;
  // Search inter-onset periodicity, scoring several beats to reduce octave errors.
  for (let b = 70; b <= 180; b++) {
    let sum = 0;
    for (let k = 1; k <= 4; k++) {
      const lag = Math.round((60 * rate * k) / b);
      for (let i = lag; i < pulse.length; i++)
        sum += pulse[i] * pulse[i - lag] * (k === 4 ? 3 : 1);
    }
    if (sum > best) {
      bpm = b;
      best = sum;
    }
  }
  if (bpm) {
    let max = 0;
    for (let i = 0; i < (60 * rate) / bpm; i++) {
      let sum = 0;
      for (let j = i; j < pulse.length; j += (60 * rate) / bpm)
        sum += pulse[Math.round(j)] || 0;
      if (sum > max) {
        max = sum;
        offset = i / rate;
      }
    }
  }
  // Sample harmonic energy at semitone centres using Goertzel filters.
  const n = 2048,
    windowed = new Float32Array(n),
    weights = new Float32Array(n);
  for (let j = 0; j < n; j++)
    weights[j] = 0.5 - 0.5 * Math.cos((2 * Math.PI * j) / n);
  for (let i = 0; i + n < x.length; i += Math.floor(sr * 0.33)) {
    for (let j = 0; j < n; j++) windowed[j] = x[i + j] * weights[j];
    for (let note = 36; note < 84; note++) {
      const c =
        2 * Math.cos((2 * Math.PI * 440 * 2 ** ((note - 69) / 12)) / sr);
      let u = 0,
        v = 0;
      for (let j = 0; j < n; j++) {
        const z = windowed[j] + c * u - v;
        v = u;
        u = z;
      }
      chroma[note % 12] += Math.sqrt(Math.max(0, u * u + v * v - c * u * v));
    }
  }
  let key = "—",
    score = 0;
  const names = "C C♯ D E♭ E F F♯ G A♭ A B♭ B".split(" ");
  for (let i = 0; i < 12; i++)
    for (const minor of [false, true]) {
      const scale = minor ? [0, 2, 3, 5, 7, 8, 10] : [0, 2, 4, 5, 7, 9, 11];
      const s = scale.reduce(
        (v, k) => v + chroma[(i + k) % 12] * (k === 0 ? 2 : k === 7 ? 1.5 : 1),
        0,
      );
      if (s > score) {
        score = s;
        key = names[i] + (minor ? " minor" : " major");
      }
    }
  const energy = Math.max(
    0,
    Math.min(100, Math.round(100 + 50 * Math.log10(total / x.length || 1e-8))),
  );
  const lowShare = Math.min(100, Math.round((100 * bass) / (total || 1)));
  return {
    wave: wave.map((v) => v / (peak || 1)),
    bpm: env.length < rate * 4 ? 0 : bpm,
    offset,
    key,
    energy,
    bass: lowShare,
    mood: !peak
      ? "—"
      : bpm >= 125 && energy > 52
        ? "Driving"
        : lowShare > 55
          ? "Bass heavy"
          : energy < 45
            ? "Mellow"
            : "Steady",
  };
}
function measure(t) {
  if (measurements.has(t)) return measurements.get(t);
  const work = (async () => {
    const sr = 11025;
    if (t.file?.size > 120 * 1024 * 1024)
      throw Error("Analysis supports files up to 120 MB.");
    const bytes = t.file
      ? await t.file.arrayBuffer()
      : await (await fetch(mediaURL(t))).arrayBuffer();
    const decoder = new OfflineAudioContext(1, 1, sr);
    const data = await decoder.decodeAudioData(bytes);
    const samples = new Float32Array(Math.min(data.length, 60 * sr));
    for (let i = 0; i < data.numberOfChannels; i++) {
      const channel = data.getChannelData(i);
      for (let j = 0; j < samples.length; j++)
        samples[j] += channel[j] / data.numberOfChannels;
    }
    const url = URL.createObjectURL(
      new Blob(
        [
          "onmessage=e=>postMessage((" +
            features.toString() +
            ")(e.data,11025))",
        ],
        { type: "text/javascript" },
      ),
    );
    const worker = new Worker(url);
    try {
      return await new Promise((resolve, reject) => {
        worker.onmessage = (e) => resolve(e.data);
        worker.onerror = () => reject(Error("Could not analyse this track."));
        worker.postMessage(samples, [samples.buffer]);
      });
    } finally {
      worker.terminate();
      URL.revokeObjectURL(url);
    }
  })();
  measurements.set(t, work);
  work.catch(() => measurements.delete(t));
  return work;
}
