#!/usr/bin/env node
/*
 * Lists every Bangla text literal of the app's Kotlin code (comments skipped), with "${…}" / "$x" turned into {}.
 * Compares with app/src/main/assets/i18n/en.json and prints what still has no English.
 * Usage: node tools/i18n-extract.mjs            → number missing, per file
 *        node tools/i18n-extract.mjs --list      → the missing texts as JSON
 */
import { readFileSync, readdirSync, existsSync } from "node:fs";
import { join, dirname, relative } from "node:path";
import { fileURLToPath } from "node:url";
const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const src = join(root, "app/src/main/java");
const dict = join(root, "app/src/main/assets/i18n/en.json");
const files = (d) => readdirSync(d, { withFileTypes: true }).flatMap((e) => e.isDirectory() ? files(join(d, e.name)) : e.name.endsWith(".kt") ? [join(d, e.name)] : []);

/** String literals of Kotlin source; nested literals inside ${…} are returned as their own entries. */
export function literals(s) {
  const out = [];
  let i = 0;
  const code = (stop) => { // scan code until the closing brace (stop) or the end
    let depth = 0;
    while (i < s.length) {
      const c = s[i];
      if (s.startsWith("//", i)) { while (i < s.length && s[i] !== "\n") i++; continue; }
      if (s.startsWith("/*", i)) { i = s.indexOf("*/", i) + 2; continue; }
      if (c === "'") { i += s[i + 1] === "\\" ? (s[i + 2] === "u" ? 8 : 4) : 3; continue; }
      if (c === '"') { str(); continue; }
      if (c === "{") depth++;
      if (c === "}") { if (stop && depth === 0) { i++; return; } depth--; }
      i++;
    }
  };
  const str = () => {
    const raw = s.startsWith('"""', i);
    i += raw ? 3 : 1;
    let t = "";
    while (i < s.length) {
      if (raw ? s.startsWith('"""', i) : s[i] === '"') { i += raw ? 3 : 1; break; }
      if (!raw && s[i] === "\\") { const n = s[i + 1]; if (n === "u") { t += String.fromCharCode(parseInt(s.slice(i + 2, i + 6), 16)); i += 6; } else { t += n === "n" ? "\n" : n === "t" ? "\t" : n; i += 2; } continue; }
      if (s[i] === "$" && s[i + 1] === "{") { i += 2; t += "{}"; code(true); continue; }
      const v = s[i] === "$" && /^\$[A-Za-z_]\w*/.exec(s.slice(i, i + 60));
      if (v) { t += "{}"; i += v[0].length; continue; }
      t += s[i++];
    }
    out.push(t);
  };
  code(false);
  return out;
}
const known = existsSync(dict) ? JSON.parse(readFileSync(dict, "utf8")) : {};
const all = new Map();
for (const f of files(src)) for (const t of literals(readFileSync(f, "utf8"))) if (/[\u0980-\u09FF]/.test(t)) { const k = t.trim(); if (!all.has(k)) all.set(k, relative(src, f).replace(/\\/g, "/").replace("com/muhasabah/app/", "")); }
const missing = [...all].filter(([t]) => !(t in known));
if (process.argv.includes("--list")) console.log(JSON.stringify(missing));
else {
  const by = {}; for (const [, f] of missing) by[f] = (by[f] ?? 0) + 1;
  console.log(`${all.size} texts, ${missing.length} without English`);
  console.log(Object.entries(by).sort((a, b) => b[1] - a[1]).map(([f, n]) => `${n} ${f}`).join("\n"));
}
