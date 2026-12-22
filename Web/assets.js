const fs = require("node:fs");
const path = require("node:path");
const shared = path.resolve(__dirname, "../Shared/assets");
const source = path.join(__dirname, "src");

function asset(name) {
  const local = path.join(source, name);
  return fs.existsSync(local) ? local : path.join(shared, name);
}

function shaderScript() {
  const dir = path.join(shared, "shaders");
  const shaders = Object.fromEntries(
    fs
      .readdirSync(dir)
      .filter((f) => f.endsWith(".glsl"))
      .sort()
      .map((f) => [
        path.basename(f, ".glsl"),
        fs.readFileSync(path.join(dir, f), "utf8").trim() + "\n",
      ]),
  );
  return "const shaders=" + JSON.stringify(shaders) + ";";
}

module.exports = { asset, shaderScript };
