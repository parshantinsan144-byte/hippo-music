const path = require("node:path");
process.chdir(path.join(__dirname, ".."));
require("node:fs").mkdirSync("build", { recursive: true });
