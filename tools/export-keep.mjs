#!/usr/bin/env node
/*
 * Content stays Bangla when the app is in English (only buttons, menus, settings… are translated).
 * Writes app/src/main/assets/i18n/keep.json: names and titles that Lang.t() must leave alone
 * (amal, surahs, hadith chapters, duas, names of Allah, mahram relations), and drops them from en.json.
 * Reads ../muhasabah/prisma/amal-catalog.ts (never writes there). Usage: npm run export-keep
 */
import { readFileSync, writeFileSync, readdirSync } from "node:fs";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";
const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const assets = join(root, "app/src/main/assets");
const json = (f) => JSON.parse(readFileSync(join(assets, f), "utf8"));
const oneForm = (s) => s.replace(/\u09DF/g, "\u09AF\u09BC").replace(/\u09DC/g, "\u09A1\u09BC").replace(/\u09DD/g, "\u09A2\u09BC");
const bangla = /[\u0985-\u09b9]/;
const kotlin = (d) => readdirSync(d, { withFileTypes: true }).map((e) => e.isDirectory() ? kotlin(join(d, e.name)) : e.name.endsWith(".kt") ? readFileSync(join(d, e.name), "utf8") : "").join("\n");
const code = oneForm(kotlin(join(root, "app/src/main/java")));
const keep = new Set();
const add = (s) => { if (bangla.test(s) && s.length <= 400) keep.add(oneForm(s.trim())); };
// Words the app itself also uses as a label stay translated.
const label = (s) => code.includes(`"${oneForm(s)}"`);
const walk = (x) => { if (typeof x === "string") { if (!label(x)) add(x); } else if (x && typeof x === "object") Object.values(x).forEach(walk); };
for (const f of ["mahrams", "salat-duas", "surahs", "juz-starts", "hadith-books", "hadith-sections"]) walk(json(`data/${f}.json`));
for (const n of json("data/names.json")) walk([n.bangla, n.meaning]);
for (const b of json("data/duas.json").books) add(b.title);
for (const s of json("data/surahs.json")) add(s.banglaName.replace("সূরা ", ""));
for (const c of json("data/duas.json").chapters) { walk(c.title); for (const d of c.duas) walk([d.title, ...d.segments.map((s) => s.reference ?? "")]); }
// Amal names always, except the units.
const catalog = readFileSync(join(root, "../muhasabah/prisma/amal-catalog.ts"), "utf8");
const units = new Set(["আয়াত", "বার", "১ বার", "মিনিট", "পৃষ্ঠা"].map(oneForm));
for (const m of catalog.matchAll(/["'`]([^"'`\n]+)["'`]/g)) if (!units.has(oneForm(m[1]))) add(m[1]);
writeFileSync(join(assets, "i18n/keep.json"), JSON.stringify([...keep].sort(), null, 0));
const en = json("i18n/en.json");
const left = Object.entries(en).filter(([k]) => !keep.has(oneForm(k)));
writeFileSync(join(assets, "i18n/en.json"), "{\n" + left.map(([k, v]) => JSON.stringify(k) + ":" + JSON.stringify(v)).join(",\n") + "\n}\n");
console.log(`${keep.size} names kept in Bangla; en.json ${Object.keys(en).length} → ${left.length}`);
