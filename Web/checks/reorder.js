require('./setup');
const { chromium } = require("playwright-core"),
  assert = require("node:assert/strict");
(async () => {
  const browser = await chromium.launch({ channel: "chrome" });
  try {
    const p = await browser.newPage({ viewport: { width: 1366, height: 900 } });
    const errors = [];
    p.on("pageerror", (e) => errors.push(e.message));
    p.setDefaultTimeout(5000);
    await p.goto(
      process.argv[2] ||
        require("url").pathToFileURL(require("path").resolve("Hippo.html"))
          .href,
    );
    const rows = p.locator("#rows .track");
    const ids = () => rows.evaluateAll((rs) => rs.map((r) => r.track.id));
    async function drag(i, j, action) {
      const a = await rows.nth(i).boundingBox(),
        b = await rows.nth(j).boundingBox();
      await p.mouse.move(a.x + 102, a.y + a.height / 2);
      assert.equal(
        await rows.nth(i).evaluate((r) => getComputedStyle(r).cursor),
        "grab",
      );
      await p.mouse.down();
      await p.mouse.move(b.x + 133, b.y + b.height / 2, { steps: 14 });
      await p.waitForSelector(".drag-copy");
      if (action === "capture")
        await p.screenshot({ path: "build/reorder.png" });
      if (action === "cancel") await p.keyboard.press("Escape");
      if (action === "outside") await p.mouse.move(12, 300);
      await p.mouse.up();
    }
    await drag(1, 4, "capture");
    assert.deepEqual(await ids(), [0, 2, 3, 4, 1, 5]);
    assert(await p.evaluate(() => media.paused && current.id === 0));
    await drag(5, 0);
    assert.deepEqual(await ids(), [5, 0, 2, 3, 4, 1]);
    await drag(0, 4, "cancel");
    await drag(2, 5, "outside");
    assert.deepEqual(await ids(), [5, 0, 2, 3, 4, 1]);
    await p.reload();
    assert.deepEqual(await ids(), [5, 0, 2, 3, 4, 1]);
    await p.click("#controls [data-i=next]");
    await p.waitForFunction(() => media.currentTime > 0.2 && current.id === 2);
    await drag(2, 4);
    assert(
      await p.evaluate(
        () => current.id === 2 && !media.paused && media.currentTime > 0.2,
      ),
    );
    await p.click("#controls [data-i=play]");
    await drag(5, 2);
    await p.click("#filters button:nth-child(2)");
    await drag(0, 4);
    await p.click("#filters button");
    assert.deepEqual(await ids(), [0, 3, 1, 4, 2, 5]);
    await rows.nth(1).press("Alt+ArrowUp");
    assert.deepEqual(await ids(), [3, 0, 1, 4, 2, 5]);
    await rows.nth(0).locator('[title="Like"]').click();
    assert(await p.evaluate(() => liked.has(3) && media.paused));
    await p.click("#sort");
    await p.click('#menu button:text-is("Default")');
    assert.deepEqual(await ids(), [0, 1, 2, 3, 4, 5]);
    await p.click("#sort");
    await p.click('#menu button:text-is("Manual")');
    assert.deepEqual(await ids(), [3, 0, 1, 4, 2, 5]);
    await rows.nth(2).click();
    await p.waitForFunction(() => current.id === 1 && media.currentTime > 0);
    assert.deepEqual(errors, []);
    console.log("Reorder checks passed");
  } finally {
    await browser.close();
  }
})();
