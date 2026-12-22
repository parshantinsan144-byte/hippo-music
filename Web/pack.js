// Build the offline browser edition from the same assets as the APK.
const fs = require("node:fs");
const { asset, shaderScript } = require("./assets");
const data = (name, type) =>
  "data:" + type + ";base64," + fs.readFileSync(asset(name)).toString("base64");
const read = (name) =>
  name === "shaders.js" ? shaderScript() : fs.readFileSync(asset(name), "utf8");
const css = (read("style.css") + "\n" + read("studio.css"))
  .replace("art.png", data("art.png", "image/png"))
  .replace(/(title|body)\.woff2/g, (s) => data(s, "font/woff2"));
const media = Object.fromEntries(
  ["0.mp3", "1.mp4", "2.mp3", "3.mp3", "4.mp3", "5.mp3"].map((s) => [
    s,
    data(s, s.endsWith("4") ? "video/mp4" : "audio/mpeg"),
  ]),
);
let html = read("index.html")
  .replace('<link rel="stylesheet" href="studio.css">', "")
  .replace(
    '<link rel="stylesheet" href="style.css">',
    () => "<style>" + css + "</style>",
  );
html = html.replace(
  /<script src="([\w.]+)"><\/script>/g,
  (_, file) =>
    "<script>" +
    (file === "app.js" ? "window.packed=" + JSON.stringify(media) + ";" : "") +
    read(file).replace("vinyl.svg", data("vinyl.svg", "image/svg+xml")) +
    "</script>",
);
fs.writeFileSync(
  require("node:path").join(__dirname, "Hippo.html"),
  html + "\n<!--\n" + read("Space.txt") + read("Barlow.txt") + "-->",
);
