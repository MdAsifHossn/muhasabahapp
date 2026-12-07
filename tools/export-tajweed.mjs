#!/usr/bin/env node
/*
 * Adds tajweed colouring to the bundled Quran text (app/src/main/assets/quran/text/NNN.json) WITHOUT changing a
 * single letter of it.
 *
 * Source of the rules: quran.com v4 `uthmani_tajweed` (the same annotation set alquran.cloud serves as
 * `quran-tajweed`): the text with <tajweed class=RULE>…</tajweed> around the letters a rule applies to.
 * That text is written in a slightly different Uthmani orthography (e.g. ٲ for the dagger alef, ْ for ۟), so the
 * rules are moved onto our own text by aligning the two character by character (longest common subsequence).
 *
 * Output: each ayah row gets an 8th element (and a 9th: the same for the Indo-Pak text row[5], see tajweed-indopak.mjs): a flat list [start, end, rule, start, end, rule, …] of UTF-16 ranges in
 * the Uthmani text (row[4]); rule = index in RULES below (same order as the app's TajweedRule enum).
 *
 * Safety checks (the script fails instead of writing if any one breaks):
 *   - the Uthmani text in every file is byte-for-byte what it was before;
 *   - 6236 ayahs, every ayah of the source found;
 *   - almost every coloured letter (not mark) of the source lands on the same letter in our text (reported per rule).
 *
 * Usage: node tools/export-tajweed.mjs
 */
import { readFile, writeFile } from "node:fs/promises";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { indoPakRules, RULES as IP_RULES } from "./tajweed-indopak.mjs";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const textDir = join(root, "app", "src", "main", "assets", "quran", "text");

export const RULES = [
  "ham_wasl", "laam_shamsiyah", "slnt",
  "madda_normal", "madda_permissible", "madda_necessary", "madda_obligatory",
  "qalaqah", "ghunnah", "ikhafa", "ikhafa_shafawi", "iqlab",
  "idgham_ghunnah", "idgham_wo_ghunnah", "idgham_shafawi", "idgham_mutajanisayn", "idgham_mutaqaribayn",
];

const pad = (n) => String(n).padStart(3, "0");

/** Same character for comparison purposes (spelling variants between the two Uthmani texts). */
function key(c) {
  switch (c) {
    case "ٲ": return "ٰ"; // alef with wavy hamza used for the dagger alef
    case "ٮ": return "ى"; // dotless beh used for alef maksura
    case "‌": return " ";
    case "ْ": return "۟"; // sukun forms
    default: return c;
  }
}

const isMark = (c) => /[ً-ٰٟۖ-ۭ]/.test(c);

/** Parse the HTML into [{c, rule}] (innermost tag wins; the ayah-number span is dropped). */
function parseTajweed(html) {
  const s = html.replace(/<span class=end>[^<]*<\/span>/g, "").trim();
  const out = [];
  const stack = [];
  for (let i = 0; i < s.length; ) {
    if (s[i] === "<") {
      const end = s.indexOf(">", i);
      const tag = s.slice(i + 1, end);
      if (tag.startsWith("/")) stack.pop();
      else {
        const m = /class=([a-z_]+)/.exec(tag);
        const r = m ? RULES.indexOf(m[1]) : -1;
        if (m && r < 0) throw new Error(`Unknown tajweed class ${m[1]}`);
        stack.push(r);
      }
      i = end + 1;
    } else {
      const top = stack.length ? stack[stack.length - 1] : -1;
      out.push({ c: s[i], rule: top });
      i++;
    }
  }
  return out;
}

/** LCS alignment: for each char of `a`, the index of the matched char in `b`, or -1. */
function align(a, b) {
  const n = a.length, m = b.length;
  const dp = new Uint16Array((n + 1) * (m + 1));
  const W = m + 1;
  for (let i = n - 1; i >= 0; i--) {
    for (let j = m - 1; j >= 0; j--) {
      dp[i * W + j] = a[i] === b[j] ? dp[(i + 1) * W + j + 1] + 1 : Math.max(dp[(i + 1) * W + j], dp[i * W + j + 1]);
    }
  }
  const match = new Int32Array(n).fill(-1);
  let i = 0, j = 0;
  while (i < n && j < m) {
    if (a[i] === b[j]) { match[i] = j; i++; j++; }
    else if (dp[(i + 1) * W + j] >= dp[i * W + j + 1]) i++;
    else j++;
  }
  return match;
}

console.log("Downloading quran.com uthmani_tajweed …");
const res = await fetch("https://api.quran.com/api/v4/quran/verses/uthmani_tajweed", { signal: AbortSignal.timeout(180000) });
if (!res.ok) throw new Error(`HTTP ${res.status}`);
const verses = (await res.json()).verses;
if (verses.length !== 6236) throw new Error(`Expected 6236 verses, got ${verses.length}`);
const byKey = new Map(verses.map((v) => [v.verse_key, v.text_uthmani_tajweed]));

const stats = RULES.map(() => ({ src: 0, hit: 0 }));
if (IP_RULES.join() !== RULES.join()) throw new Error("rule lists differ");
let ipSpans = 0, ipFound = 0;
let ayahs = 0;
const files = [];
for (let s = 1; s <= 114; s++) {
  const file = join(textDir, `${pad(s)}.json`);
  const raw = await readFile(file, "utf8");
  const data = JSON.parse(raw);
  const before = data.a.map((row) => row[4]);
  for (const row of data.a) {
    const ours = row[4];
    const html = byKey.get(`${s}:${row[1]}`);
    if (html == null) throw new Error(`No tajweed for ${s}:${row[1]}`);
    const src = parseTajweed(html);
    const a = [...ours].length === ours.length ? ours.split("") : null;
    if (!a) throw new Error(`Unexpected surrogate pair in ${s}:${row[1]}`);
    const match = align(a.map(key), src.map((x) => key(x.c)));
    const rule = Array.from(match, (j) => (j >= 0 ? src[j].rule : -1));
    // Characters only our text has (e.g. ۭ, ۢ marks): take the rule when both sides of them agree,
    // or a trailing mark takes its letter's rule.
    for (let i = 0; i < a.length; i++) {
      if (match[i] >= 0 || a[i] === " ") continue;
      let p = i - 1; while (p >= 0 && match[p] < 0 && a[p] !== " ") p--;
      let q = i + 1; while (q < a.length && match[q] < 0 && a[q] !== " ") q++;
      const left = p >= 0 && a[p] !== " " ? rule[p] : -1;
      const right = q < a.length && a[q] !== " " ? rule[q] : -1;
      if (left >= 0 && left === right) rule[i] = left;
      else if (isMark(a[i]) && left >= 0 && (q >= a.length || a[q] === " ")) rule[i] = left;
    }
    // Quality: every coloured letter of the source should land on our text (marks may be spelled differently,
    // e.g. iqlab tanween ُۢ there vs ٌۢ here — those take their rule from the letters around them).
    const hitSrc = new Set(Array.from(match).filter((j) => j >= 0));
    src.forEach((x, j) => {
      if (x.rule < 0 || isMark(x.c) || /[ـ‌ ]/.test(x.c)) return;
      stats[x.rule].src++;
      if (hitSrc.has(j)) stats[x.rule].hit++;
    });
    const spans = [];
    for (let i = 0; i < rule.length; ) {
      if (rule[i] < 0) { i++; continue; }
      let e = i + 1;
      while (e < rule.length && rule[e] === rule[i]) e++;
      spans.push(i, e, rule[i]);
      i = e;
    }
    // The same rules on the Indo-Pak text (row[5]) -> row[8].
    const ipSpans8 = [];
    if (row[5]) {
      const { rule: ipRule, src: ipSrc, origin } = indoPakRules(row[5], html);
      const got = new Set(origin.filter((o, i) => o >= 0 && ipRule[i] >= 0));
      for (let q = 0; q < ipSrc.length; q++) {
        if (ipSrc[q].rule < 0 || (q > 0 && ipSrc[q - 1].rule === ipSrc[q].rule)) continue;
        let e = q; while (e < ipSrc.length && ipSrc[e].rule === ipSrc[q].rule) e++;
        ipSpans++;
        for (let z = q; z < e; z++) if (got.has(z)) { ipFound++; break; }
      }
      for (let i = 0; i < ipRule.length; ) {
        if (ipRule[i] < 0) { i++; continue; }
        let e = i + 1;
        while (e < ipRule.length && ipRule[e] === ipRule[i]) e++;
        ipSpans8.push(i, e, ipRule[i]);
        i = e;
      }
    }
    row.length = 7;
    row.push(spans, ipSpans8);
    ayahs++;
  }
  data.a.forEach((row, i) => { if (row[4] !== before[i]) throw new Error(`Text changed in ${s}:${row[1]}`); });
  files.push([file, JSON.stringify(data)]);
}
if (ayahs !== 6236) throw new Error(`Expected 6236 ayahs, got ${ayahs}`);

let worst = 1;
RULES.forEach((r, i) => {
  const { src, hit } = stats[i];
  const rate = src ? hit / src : 1;
  worst = Math.min(worst, rate);
  console.log(`  ${r.padEnd(22)} ${hit}/${src}  ${(rate * 100).toFixed(2)}%`);
});
console.log(`  Indo-Pak: ${ipFound}/${ipSpans} rule spans placed (${(ipFound / ipSpans * 100).toFixed(2)}%)`);
if (worst < 0.97 || ipFound / ipSpans < 0.99) throw new Error("Alignment too weak — not writing.");
for (const [file, json] of files) await writeFile(file, json);
console.log(`Done: ${ayahs} ayahs coloured.`);
