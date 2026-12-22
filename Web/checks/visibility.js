require('./setup');
// Dedicated test browser. No Playwright focus emulation.
const fs = require("fs"),
  path = require("path"),
  { spawn } = require("child_process");
const profile = fs.mkdtempSync(
  path.join(require("os").tmpdir(), "hippo-check-"),
);
const chrome = spawn(
  "C:/Program Files/Google/Chrome/Application/chrome.exe",
  [
    "--user-data-dir=" + profile,
    "--mute-audio",
    "--no-first-run",
    "--no-default-browser-check",
    "--remote-debugging-pipe",
    "about:blank",
  ],
  { stdio: ["ignore", "ignore", "ignore", "pipe", "pipe"] },
);
let buf = "",
  id = 0;
const pending = new Map();
chrome.stdio[4].setEncoding("utf8").on("data", (data) => {
  buf += data;
  const messages = buf.split("\0");
  buf = messages.pop();
  for (const m of messages) {
    const r = JSON.parse(m);
    pending.get(r.id)?.(r);
    pending.delete(r.id);
  }
});
function send(method, params = {}, sessionId) {
  return new Promise((resolve, reject) => {
    pending.set(++id, (r) => (r.error ? reject(r.error) : resolve(r.result)));
    chrome.stdio[3].write(
      JSON.stringify({ method, params, id, sessionId }) + "\0",
    );
  });
}
const delay = (ms) => new Promise((r) => setTimeout(r, ms));
async function main() {
  const { targetId } = await send("Target.createTarget", {
    url: "http://127.0.0.1:5188",
  });
  const { sessionId } = await send("Target.attachToTarget", {
    targetId,
    flatten: true,
  });
  const run = async (expression) =>
    (
      await send(
        "Runtime.evaluate",
        { expression, userGesture: true, returnByValue: true },
        sessionId,
      )
    ).result.value;
  const { windowId } = await send("Browser.getWindowForTarget", { targetId });
  const read = () =>
    run(
      "[document.visibilityState,media.paused,media.currentTime,media.webkitAudioDecodedByteCount,current.id]",
    );
  async function pair(name) {
    await delay(650);
    let a = await read();
    await delay(1600);
    console.log(name, a, await read());
  }
  await delay(1600);
  await run('document.querySelector("#controls [data-i=play]").click()');
  await pair("active");
  const other = await send("Target.createTarget", { url: "about:blank" });
  await send("Target.activateTarget", other);
  await pair("tab");
  await run("media.pause()");
  await pair("paused");
  await send("Target.activateTarget", { targetId });
  await run("media.play();true");
  await send("Browser.setWindowBounds", {
    windowId,
    bounds: { windowState: "minimized" },
  });
  await pair("minimized");
  await send("Browser.setWindowBounds", {
    windowId,
    bounds: { windowState: "normal" },
  });
  await pair("restore");
  await run("media.currentTime=media.duration-1");
  await send("Target.activateTarget", other);
  await pair("auto next");
}
main().finally(() => send("Browser.close"));
