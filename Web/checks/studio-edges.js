require('./setup');
const { chromium } = require("playwright-core"),
  assert = require("node:assert"),
  { pathToFileURL } = require("node:url"),
  path = require("node:path");
(async () => {
  const browser = await chromium.launch({ channel: "chrome" });
  try {
    const p = await browser.newPage();
    p.setDefaultTimeout(7000);
    p.on("pageerror", console.error);
    await p.goto(pathToFileURL(path.resolve("Hippo.html")).href);
    await p.click("#studio");
    await p.click("#labTabs button:nth-child(3)");
    await p.waitForSelector(".decks section:nth-child(2) .signal");
    await p.click(".run");
    await p.click("#syncDecks");
    await p.click(".loop");
    await p.waitForTimeout(3650);
    let positions = await p.locator(".position").allTextContents();
    console.log(positions);
    assert(parseInt(positions[0].slice(2, 4)) < 3);
    assert(parseInt(positions[1].slice(2, 4)) >= 2);
    await p.click("#labTabs button:nth-child(4)");
    await p.click("#record");
    await p.waitForTimeout(700);
    await p.click("#record");
    assert(
      await p.evaluate(
        () => !recording && media.paused && media.currentTime < 0.1,
      ),
    );
    await p.click(".labHead button");
    await p.click(".track:nth-child(2)");
    await p.waitForFunction(() => media.currentTime > 0.2);
    await p.click("#studio");
    await p.click("#labTabs button");
    assert(await p.isVisible(".audioOnly"));
    await p.click(".audioOnly button");
    assert.equal(await p.locator(".track").count(), 5);
    console.log(
      "Deck loop, beat sync playback, clip cancellation and audio filter passed",
    );
  } finally {
    await browser.close();
  }
})();
