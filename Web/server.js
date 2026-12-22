const http = require("node:http"),
  fs = require("node:fs"),
  path = require("node:path");
const { asset, shaderScript } = require("./assets");
http
  .createServer((req, res) => {
    const name = path.basename(req.url.split("?")[0]) || "index.html";
    if (!/^[\w-]+\.[\w]+$/.test(name)) return res.writeHead(404).end();
    if (name === "shaders.js") {
      res.writeHead(200, { "Content-Type": "application/javascript" });
      return res.end(shaderScript());
    }
    const file = asset(name);
    if (!fs.existsSync(file) || !fs.statSync(file).isFile())
      return res.writeHead(404).end();
    const size = fs.statSync(file).size,
      range = req.headers.range?.match(/^bytes=(\d+)-(\d*)$/);
    let start = range ? +range[1] : 0,
      end = Math.min(size - 1, Number(range?.[2] || size - 1));
    if (start > end) return res.writeHead(416).end();
    const mime = {
      html: "text/html; charset=utf-8",
      js: "application/javascript",
      css: "text/css",
      mp3: "audio/mpeg",
      mp4: "video/mp4",
      woff2: "font/woff2",
      png: "image/png",
      svg: "image/svg+xml",
    };
    res.setHeader("Content-Type", mime[file.split(".").pop()] || "text/plain");
    res.setHeader("Accept-Ranges", "bytes");
    if (range)
      res.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + size);
    res.writeHead(range ? 206 : 200, { "Content-Length": end - start + 1 });
    fs.createReadStream(file, { start, end }).pipe(res);
  })
  .listen(5188, "127.0.0.1", () =>
    console.log("Hippo • http://127.0.0.1:5188"),
  );
