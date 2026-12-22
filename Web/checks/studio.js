require('./setup');
const { chromium } = require("playwright-core"),
  assert = require("node:assert"),
  path = require("node:path");
(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  try {
    const p = await browser.newPage({ viewport: { width: 1366, height: 900 } });
    const errors = [];
    p.on("pageerror", (e) => {
      console.log(e.message);
      errors.push(e.message);
    });
    p.setDefaultTimeout(6500);
    await p.goto(
      process.argv[2] ||
        require("node:url").pathToFileURL(path.resolve("Hippo.html")).href,
    );
    const shot = async (name) => {
      await p.waitForTimeout(400);
      await p.screenshot({ path: "build/" + name + ".png" });
    };
    const click = (s) => p.click(s);
    const tab = (n) => click("#labTabs button:nth-child(" + n + ")");
    await shot("homeNew");
    await click("#studio");
    await shot("visualizer");
    await click(".scenes button:nth-child(5)");
    await click(".swatches button:nth-child(4)");
    await click("#angle");
    await click("#saveLook");
    await click("#resetLook");
    await click("#restoreLook");
    assert(
      await p.evaluate(() => look.color === "#ad85ff" && mode === "Bloom"),
    );
    await tab(2);
    await p.waitForSelector(".metrics");
    await shot("dna");
    console.log(await p.locator(".metrics").innerText());
    assert((await p.locator(".metrics").innerText()).includes("92 BPM"));
    console.log(
      await p.evaluate(async () =>
        Promise.all(
          tracks
            .filter((t) => !t.video)
            .map(async (t) => (await measure(t)).bpm),
        ),
      ),
    );
    await tab(3);
    await p.waitForSelector(".decks section:nth-child(2) .signal");
    await click(".run");
    await click("#syncDecks");
    await p.waitForSelector(".decks section:nth-child(2) .run.selected");
    await click(".setcue");
    await click(".loop");
    await click("#drop");
    await click("#crossfade");
    await shot("decks");
    console.log(await p.locator(".position").allTextContents());
    await tab(4);
    await shot("clips");
    if (process.env.SQUARE) {
      await click("#format");
      await click(".lengths button:nth-child(2)");
      await click("#clipStart");
    }
    await click("#record");
    await p.waitForSelector("#download:visible", { timeout: 42000 });
    const file = p.waitForEvent("download");
    await click("#download");
    await (
      await file
    ).saveAs(process.env.SQUARE ? "build/square.webm" : "build/sample.webm");
    console.log("clip saved");
    await p.setViewportSize({ width: 390, height: 844 });
    await tab(1);
    await shot("mobStudio");
    for (let n = 1; n <= 4; n++) {
      await tab(n);
      assert(
        await p.evaluate(() => lab.scrollWidth <= lab.clientWidth + 1),
        "overflow panel " + n,
      );
    }
    await click(".labHead button");
    await click("#controls [data-i=play]");
    await click("#expand");
    await p.waitForSelector("body.quiet");
    await p.mouse.move(57, 320);
    assert(await p.evaluate(() => !body.matches(".quiet")));
    await p.keyboard.press("Escape");
    assert.deepEqual(errors, []);
    console.log("Studio passed");
  } finally {
    await browser.close();
  }
})();
