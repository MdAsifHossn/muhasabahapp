#!/usr/bin/env node
/*
 * Exports the whole Quran text for the app's offline reader into app/src/main/assets/quran/.
 *
 * Same public sources as the website's /api/quran/[mode]/[id] route:
 *   - alquran.cloud  quran-uthmani  (Uthmani text, page, juz)
 *   - alquran.cloud  bn.bengali     (Bangla translation)
 *   - quran.com v4   indopak_nastaleeq (Indo-Pak text for the IndoPak Nastaleeq font)
 * and the same cleaning (src/lib/quran.ts cleanIndoPakAyahEnd / stripBismillah).
 *
 * Output:
 *   quran/text/NNN.json  {"s":n,"e":"Al-Baqara","a":[[number, numberInSurah, page, juz, uthmani, indopak, bangla], …]}
 *   quran/meta.json      {"version":…, "ayahs":6236, "counts":[7,286,…], "audio":{reciter: "https://…/{n}.mp3"}}
 *   quran/tafsir/<id>/NNN.json  (only with --tafsir=<id>[,<id>]) {"<ayah>": "<sanitised html>", …}
 *
 * Usage: node tools/export-quran.mjs [--tafsir=166]   (the app bundles tafsir 166)
 * Requests are sequential with retries (be polite to the free APIs).
 */
import { mkdir, writeFile, rm } from "node:fs/promises";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const out = join(root, "app", "src", "main", "assets", "quran");

const RECITERS = ["ar.alafasy", "ar.abdurrahmaansudais", "ar.abdulbasitmurattal", "ar.husary", "ar.mahermuaiqly", "ar.minshawi"];

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function getJson(url, tries = 5) {
  for (let attempt = 1; ; attempt++) {
    try {
      const response = await fetch(url, { headers: { Accept: "application/json" }, signal: AbortSignal.timeout(120000) });
      if (!response.ok) throw new Error(`HTTP ${response.status}`);
      return await response.json();
    } catch (error) {
      if (attempt >= tries) throw new Error(`${url}: ${error.message}`);
      console.warn(`  retry ${attempt} ${url}: ${error.message}`);
      await sleep(1500 * attempt);
    }
  }
}

// ── website src/lib/quran.ts (kept identical) ─────────────────────────────
const BISMILLAH_PLAIN = "بسم الله الرحمن الرحيم";

function plainArabic(text) {
  return text
    .replace(/[﻿ـً-ٰٟۖ-ۭ]/g, "")
    .replace(/ٱ/g, "ا")
    .replace(/\s+/g, " ")
    .trim();
}

function hasBismillahHeader(surahNumber) {
  return surahNumber !== 1 && surahNumber !== 9;
}

function cleanIndoPakAyahEnd(text) {
  return text
    .replace(/[\s-]+$/u, "")
    .replace(/\s*۟([ؐ-ًؚ-ٟۖ-ۭ]*)$/u, "$1")
    .trim();
}

function stripBismillah(text, surahNumber, numberInSurah) {
  const clean = text.replace(/^﻿/, "");
  if (numberInSurah !== 1 || !hasBismillahHeader(surahNumber)) return clean;
  const words = clean.trim().split(/\s+/);
  if (words.length < 4 || plainArabic(words.slice(0, 4).join(" ")) !== BISMILLAH_PLAIN) return clean;
  return words.slice(4).join(" ");
}

// ── website src/app/api/quran/tafsir/route.ts (kept identical) ────────────
function sanitizeTafsirHtml(html) {
  return html
    .replace(/<(script|style|iframe|object|embed|link|meta)\b[\s\S]*?(<\/\1>|$)/gi, "")
    .replace(/<\/?(?!\/?(?:p|br|b|strong|i|em|u|h[1-6]|ul|ol|li|span|div|blockquote|sup|sub)\b)[a-z][^>]*>/gi, "")
    .replace(/<([a-z][a-z0-9]*)\b[^>]*>/gi, "<$1>");
}

const pad = (n) => String(n).padStart(3, "0");

const counts = [];

async function exportText() {
  console.log("Uthmani (alquran.cloud) …");
  const uthmani = (await getJson("https://api.alquran.cloud/v1/quran/quran-uthmani")).data.surahs;
  console.log("Bangla (alquran.cloud) …");
  const bangla = (await getJson("https://api.alquran.cloud/v1/quran/bn.bengali")).data.surahs;
  console.log("Indo-Pak nastaleeq (quran.com) …");
  const indopakVerses = (await getJson("https://api.quran.com/api/v4/quran/verses/indopak_nastaleeq")).verses ?? [];
  const indopak = new Map();
  for (const verse of indopakVerses) {
    if (verse.text_indopak_nastaleeq) indopak.set(verse.verse_key, cleanIndoPakAyahEnd(verse.text_indopak_nastaleeq.replace(/[‎‏]/g, "")));
  }
  if (uthmani.length !== 114 || bangla.length !== 114) throw new Error("Expected 114 surahs");

  await rm(join(out, "text"), { recursive: true, force: true });
  await mkdir(join(out, "text"), { recursive: true });
  let total = 0;
  let missingIndoPak = 0;
  for (let i = 0; i < 114; i++) {
    const s = uthmani[i];
    const bnByNumber = new Map(bangla[i].ayahs.map((a) => [a.number, a.text]));
    const rows = s.ayahs.map((a) => {
      const key = `${s.number}:${a.numberInSurah}`;
      const ip = indopak.get(key);
      if (!ip) missingIndoPak++;
      return [
        a.number,
        a.numberInSurah,
        a.page ?? 1,
        a.juz ?? 1,
        stripBismillah(a.text, s.number, a.numberInSurah),
        ip ? stripBismillah(ip, s.number, a.numberInSurah) : "",
        bnByNumber.get(a.number) ?? "",
      ];
    });
    total += rows.length;
    counts.push(rows.length);
    await writeFile(join(out, "text", `${pad(s.number)}.json`), JSON.stringify({ s: s.number, e: s.englishName, a: rows }));
  }
  if (total !== 6236) throw new Error(`Expected 6236 ayahs, got ${total}`);
  console.log(`  ${total} ayahs, ${missingIndoPak} without Indo-Pak text`);
}

async function exportMeta() {
  const audio = {};
  for (const reciter of RECITERS) {
    // Ayah 262 → ".../<bitrate>/<reciter>/262.mp3": keep the URL as a template.
    const data = (await getJson(`https://api.alquran.cloud/v1/ayah/262/${reciter}`)).data;
    if (!data?.audio?.endsWith("/262.mp3")) throw new Error(`Unexpected audio URL for ${reciter}: ${data?.audio}`);
    audio[reciter] = data.audio.replace(/\/262\.mp3$/, "/{n}.mp3");
    await sleep(300);
  }
  await writeFile(join(out, "meta.json"), JSON.stringify({ version: new Date().toISOString().slice(0, 10), ayahs: 6236, counts, audio }, null, 1));
  console.log("  audio:", audio);
}

async function exportTafsir(id) {
  console.log(`Tafsir ${id} (quran.com) …`);
  const dir = join(out, "tafsir", String(id));
  await rm(dir, { recursive: true, force: true });
  await mkdir(dir, { recursive: true });
  for (let n = 1; n <= 114; n++) {
    const json = await getJson(`https://api.quran.com/api/v4/tafsirs/${id}/by_chapter/${n}?per_page=300`);
    const map = {};
    for (const t of json.tafsirs ?? []) {
      const ayah = Number(String(t.verse_key).split(":")[1]);
      map[ayah] = sanitizeTafsirHtml((t.text ?? "").trim());
    }
    await writeFile(join(dir, `${pad(n)}.json`), JSON.stringify(map));
    await sleep(250);
  }
}

const tafsirArg = process.argv.find((a) => a.startsWith("--tafsir="));
await mkdir(out, { recursive: true });
await exportText();
await exportMeta();
if (tafsirArg) {
  for (const id of tafsirArg.slice("--tafsir=".length).split(",").map(Number).filter(Boolean)) await exportTafsir(id);
}
console.log("Done →", out);
