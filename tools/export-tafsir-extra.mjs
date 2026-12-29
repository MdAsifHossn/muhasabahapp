#!/usr/bin/env node
/*
 * Exports the two tafsir books that do not come from quran.com into app/src/main/assets/quran/tafsir/<id>/NNN.json
 * ({"<ayah>": "<html>"}, the same shape as tools/export-quran.mjs --tafsir=…):
 *
 *   267  আল-মুখতাসার (short Bangla tafsir, every one of the 6236 ayahs), QuranEnc.com "bengali_mokhtasar" V1.0.0.
 *        Terms: free to re-publish unchanged, naming the source and version (the app shows both).
 *        The source file has letters lost in an old Bijoy-font conversion ("কর্মকাÐ", "¯্রষ্টা"); only those
 *        letters are put back (repair() below). No word is added, removed or reworded.
 *   514  তাফসীরে নাসাফী (Madarik at-Tanzil, Imam an-Nasafi, Hanafi, d. 710 AH), Arabic, via github.com/spa5k/tafsir_api.
 *        Page marks "(p-٣٥)" of the printed edition are dropped.
 *
 * Usage: node tools/export-tafsir-extra.mjs [folder with d_mok/ and d_nas/ to read instead of the network]
 */
import { mkdir, readFile, writeFile } from "node:fs/promises";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const assets = join(dirname(fileURLToPath(import.meta.url)), "..", "app", "src", "main", "assets", "quran");
const local = process.argv[2];
const { counts } = JSON.parse(await readFile(join(assets, "meta.json"), "utf8"));

async function load(dir, n, url) {
  if (local) return JSON.parse(await readFile(join(local, dir, `${n}.json`), "utf8"));
  const r = await fetch(url, { signal: AbortSignal.timeout(60000) });
  if (!r.ok) throw new Error(`${url}: HTTP ${r.status}`);
  return r.json();
}

// ── Bijoy letters left in the Bangla text → Unicode ───────────────────────
const LEFT = "æÐ‚Ÿ¡¯›ƒ¤²œ¦øÍñ\u200e";
const WORD = new RegExp(`[\\u0980-\\u09FF\\u200c\\u200d${LEFT}]*[${LEFT}][\\u0980-\\u09FF\\u200c\\u200d${LEFT}]*`, "g");
const WHOLE = [
  [/ভর্‚/g, "র্ভূ"], // আবিভর্‚ত
  [/তী²/g, "তীক্ষ্ণ"],
  [/্ব¡/g, "্ব"], // সমুজ্জ্ব¡ল
  [/ল্লিø/g, "ল্লি"], // পূর্বোল্লিøখিত
  [/স্তিÍ/g, "স্তি"], // শাস্তিÍ
  [/›েদ্ব/g, "ন্দ্বে"],
];
const LETTER = { "æ": "ু", "Ð": "ণ্ড", "‚": "ূ", "Ÿ": "্ব", "¡": "্ব", "¯": "স", "›": "ন্", "ƒ": "ূ", "¤": "ম", "²": "ক্ষ্ম", "œ": "্ন", "¦": "্ব", "ø": "্ল", "Í": "্ত", "ñ": "শ্ছ", "\u200e": "" };
export function repairWord(word) {
  let w = word;
  for (const [from, to] of WHOLE) w = w.replace(from, to);
  w = [...w].map((c) => LETTER[c] ?? c).join("");
  return w
    .replace(/([েি])((?:্[ক-হ])+)/g, "$2$1") // ¯িœ → স্নি, ত্তে¡ → ত্ত্বে
    .replace(/\u09be\u09c7|\u09c7\u09be/g, "\u09cb"); // ¯্রােত → স্রোত
}
const repaired = new Map();
const repair = (text) => text.replace(WORD, (w) => {
  const to = repairWord(w);
  repaired.set(w, to);
  return to;
});

const html = (text) => text
  .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
  .split(/\n+/).map((p) => p.trim()).filter(Boolean).map((p) => `<p>${p}</p>`).join("");

const books = [
  { id: 267, dir: "d_mok", url: (n) => `https://quranenc.com/api/v1/translation/sura/bengali_mokhtasar/${n}`,
    rows: (j) => j.result.map((x) => [Number(x.aya), html(repair(x.translation.trim()))]) },
  { id: 514, dir: "d_nas", url: (n) => `https://cdn.jsdelivr.net/gh/spa5k/tafsir_api@main/tafsir/tafsir-al-nasafi/${n}.json`,
    rows: (j) => (Array.isArray(j) ? j : j.ayahs).map((x, i) => [Number(x.ayah ?? i + 1), html((x.text ?? "").replace(/\(p-[٠-٩0-9]+\)/g, "").trim())]) },
];
for (const book of books) {
  const out = join(assets, "tafsir", String(book.id));
  await mkdir(out, { recursive: true });
  let blank = 0;
  for (let n = 1; n <= 114; n++) {
    const map = Object.fromEntries(book.rows(await load(book.dir, n, book.url(n))));
    for (let a = 1; a <= counts[n - 1]; a++) if (!map[a]) { blank++; delete map[a]; }
    await writeFile(join(out, `${String(n).padStart(3, "0")}.json`), JSON.stringify(map));
  }
  console.log(`${book.id}: ${blank} ayahs without text`);
  if (book.id === 267 && blank) throw new Error("the short tafsir must cover every ayah");
}
const odd = [...repaired].filter(([, to]) => new RegExp(`[${LEFT}]|্[া-ৌ]|[া-ৌ]্|্$|[া-ৌ][া-ৌ]`).test(to));
console.log(`${repaired.size} words repaired, ${odd.length} still odd`, odd);
if (process.env.LIST) console.log([...repaired].map(([a, b]) => `${a}→${b}`).join("  "));
