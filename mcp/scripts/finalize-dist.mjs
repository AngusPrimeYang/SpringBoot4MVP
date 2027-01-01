// Skill stage 7: dist/*.mjs + dist/package.json with dependencies.
import { readFileSync, writeFileSync, readdirSync, renameSync } from "node:fs";
const dist = new URL("../dist/", import.meta.url);
for (const f of readdirSync(dist)) {
  if (!f.endsWith(".js")) continue;
  const src = readFileSync(new URL(f, dist), "utf8").replace(/from "(\.\/[^"]+)\.js"/g, 'from "$1.mjs"');
  writeFileSync(new URL(f.replace(/\.js$/, ".mjs"), dist), src);
  renameSync(new URL(f, dist), new URL(f + ".tmp-remove", dist));
}
import { rmSync } from "node:fs";
for (const f of readdirSync(dist)) if (f.endsWith(".tmp-remove")) rmSync(new URL(f, dist));
const pkg = JSON.parse(readFileSync(new URL("../package.json", import.meta.url), "utf8"));
writeFileSync(
  new URL("package.json", dist),
  JSON.stringify({ name: pkg.name, version: pkg.version, type: "module", main: "index.mjs", dependencies: pkg.dependencies }, null, 2) + "\n",
);
