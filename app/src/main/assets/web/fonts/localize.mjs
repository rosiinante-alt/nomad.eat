// Filters the downloaded Google Fonts CSS to latin + latin-ext subsets and
// rewrites font URLs to local ./files/<name>.woff2 so the app works offline.
import { readFileSync, writeFileSync, mkdirSync, existsSync } from "node:fs";
import { execSync } from "node:child_process";

const dir = new URL(".", import.meta.url).pathname;
const css = readFileSync(`${dir}/fonts.css`, "utf8");

const subsets = ["latin", "latin-ext"];
const re = /\/\*\s*([\w-]+)\s*\*\/\s*(@font-face\s*\{[^}]+\})/g;
const out = [];
const downloads = [];
for (const m of css.matchAll(re)) {
  const [, subset, block] = m;
  if (!subsets.includes(subset)) continue;
  const url = /url\((https:[^)]+)\)/.exec(block)?.[1];
  if (!url) continue;
  const file = url.split("/").pop();
  out.push(`/* ${subset} */\n${block.replace(url, `./files/${file}`)}`);
  downloads.push([url, file]);
}

mkdirSync(`${dir}/files`, { recursive: true });
for (const [url, file] of downloads) {
  const dest = `${dir}/files/${file}`;
  if (!existsSync(dest)) execSync(`curl -sL -o "${dest}" "${url}"`);
}
writeFileSync(`${dir}/fonts.css`, `${out.join("\n")}\n`);
console.log(`kept ${downloads.length} font files, ${out.length} blocks`);
