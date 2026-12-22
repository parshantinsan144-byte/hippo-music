require("./setup");
const { chromium } = require("playwright-core"),
  assert = require("node:assert");
(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  try {
    const p = await browser.newPage({
      viewport: { width: 1366, height: 900 },
      hasTouch: true,
    });
    p.setDefaultTimeout(6500);
    const errors = [];
    p.on("pageerror", (e) => {
      errors.push(e.message);
      console.error(e.message);
    });
    const shot = async (name) => {
      await p.waitForTimeout(320);
      await p.screenshot({ path: name + ".png" });
    };
    await p.goto(process.argv[2] || "http://127.0.0.1:5188");
    await shot("build/desktop");
    await p.setViewportSize({ width: 390, height: 844 });
    await shot("build/mobile");
    await p.click("#effects");
    await shot("build/modes");
    assert(await p.evaluate(() => choices.scrollWidth <= choices.clientWidth));
    assert.equal(await p.locator("#choices button").count(), 8);
    await p.click("#choices button:nth-child(5)");
    await p.click("#controls [data-i=play]");
    await p.waitForFunction(() => media.currentTime > 0.2 && levels[1] > 0.01);
    await p.click("#mix");
    await p.click("#presets button:nth-child(2)");
    await p.click("#curve");
    await p.click("#save");
    assert(
      await p.evaluate(
        () =>
          filters.length === 11 &&
          mixState.enabled &&
          mixState.name === "My mix",
      ),
    );
    await shot("build/mobileEQ");
    await p.click("#close");
    await p.click("#up");
    await shot("build/library");
    await p.click(".track:nth-child(2)");
    assert(
      await p.evaluate(
        () =>
          document.querySelector("body > .art")?.getAnimations().length === 1,
      ),
    );
    await p.waitForFunction(
      () => media.videoWidth > 0 && media.currentTime > 0.1,
    );
    assert(!(await p.isVisible("#screen canvas")));
    await p.click("#expand");
    await p.setViewportSize({ width: 844, height: 390 });
    await p.click("#expand");
    assert((await p.locator("video").boundingBox()).width >= 840);
    await p.setViewportSize({ width: 1280, height: 768 });
    await p.click("#picture");
    await p.waitForFunction(
      () => document.pictureInPictureElement || body.matches(".mini"),
    );
    await p.click(".track:nth-child(3)");
    await p.waitForFunction(() => media.currentTime > 0.1 && !current.video);
    await p.click("#controls [data-i=play]");
    await p.click("#effects");
    await p.click("#choices button:nth-child(4)");
    await shot("build/laptop");
    await p.click("#mix");
    await shot("build/equalizer");
    await p.click("#close");
    await p.click("#love");
    await p.click("#likes");
    assert.equal(await p.locator(".track").count(), 1);
    await p.setInputFiles("#files", "../Shared/assets/0.mp3");
    await p.waitForFunction(() => tracks.length === 7);
    await p.reload();
    await p.waitForFunction(() => tracks.length === 7);
    assert(await p.evaluate(() => mixState.name === "My mix" && liked.has(2)));
    assert.deepEqual(errors, []);
    console.log("Hippo browser tests passed");
  } finally {
    await browser.close();
  }
})();
