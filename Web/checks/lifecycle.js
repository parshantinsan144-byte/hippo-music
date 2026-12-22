require('./setup');
const { chromium } = require("playwright-core"),
  { pathToFileURL } = require("node:url"),
  path = require("node:path"),
  fs = require("node:fs");
const url = process.argv[2] || pathToFileURL(path.resolve("Hippo.html")).href;
const delay = (ms) => new Promise((r) => setTimeout(r, ms));
const log = [];
async function test() {
  const server = await chromium.launchServer({
    channel: "chrome",
    headless: !process.env.TEST_WINDOW,
    args: ["--mute-audio"],
  });
  const browser = await chromium.connect(server.wsEndpoint());
  try {
    const context = await browser.newContext();
    context.setDefaultTimeout(5500);
    const open = async () => {
      let page = await context.newPage();
      await page.goto(url);
      await page.bringToFront();
      return page;
    };
    let p = await open();
    const start = async () => {
      await p.click("#controls [data-i=play]");
      await p.waitForFunction(() => !media.paused && media.currentTime > 0.2);
    };
    const sample = () =>
      p.evaluate(() => [
        document.visibilityState,
        current.id,
        +media.currentTime.toFixed(2),
        media.paused,
        ctx?.state,
        media.webkitAudioDecodedByteCount,
      ]);
    const check = async (label) => {
      const a = await sample();
      await delay(1300);
      const b = await sample();
      log.push({ label, a, b });
      console.log(label, JSON.stringify([a, b]));
    };
    await check("cold");
    await start();
    await check("active");
    const other = await context.newPage();
    await other.bringToFront();
    await check("tab switch");
    await p.bringToFront();
    await check("return");
    await p.click("#controls [data-i=play]");
    await other.bringToFront();
    await check("paused switch");
    await p.bringToFront();
    await p.click(".track:nth-child(3)");
    await delay(800);
    await check("different track");
    await p.reload();
    await check("reload");
    await start();
    await p.goto("about:blank");
    await p.goBack();
    await check("navigate back");
    if ((await sample())[3]) await start();
    let second = await open();
    await second.click("#controls [data-i=play]");
    await delay(600);
    await check("two players first");
    console.log(
      "second",
      await second.evaluate(() => [media.paused, media.currentTime]),
    );
    await second.close();
    await p.bringToFront();
    await check("after closing second");
    await p.close();
    console.log("closed", p.isClosed());
    p = await open();
    await check("new tab");
    await start();
    const cdp = await context.newCDPSession(p);
    const crash = p.waitForEvent("crash");
    cdp.send("Page.crash").catch(() => {});
    await crash;
    console.log("renderer crashed");
    await p.close();
    p = await open();
    await check("after crash");
    await start();
    await check("before browser kill");
    await server.kill();
    await delay(500);
    console.log(
      "test Chrome terminated",
      !browser.isConnected(),
      server.process().exitCode,
    );
  } finally {
    if (browser.isConnected()) await server.close();
    fs.writeFileSync("build/web-lifecycle.json", JSON.stringify(log, null, 2));
  }
}
test().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
