/**
 * Exports the website's static catalogs as JSON for the app (read-only use of D:\Asif\muhasabah).
 * Run: npm run export-data   (uses the website's tsx + tsconfig paths; writes app/src/main/assets/data)
 */
import { writeFileSync, copyFileSync, mkdirSync } from "node:fs";
import { join } from "node:path";
import { pathToFileURL } from "node:url";
const load = (p: string) => import(pathToFileURL(p).href);

const WEB = process.env.WEB_SRC ?? "D:/Asif/muhasabah/src";
const OUT = process.env.OUT_DIR ?? "D:/Asif/muhasabahapp/app/src/main/assets/data";
mkdirSync(OUT, { recursive: true });

const { SURAH_LIST } = await load(`${WEB}/lib/quran.ts`);
const { HADITH_BOOKS, BOOK_GROUPS, getSections } = await load(`${WEB}/lib/hadith.ts`);
const { ASMAUL_HUSNA } = await load(`${WEB}/lib/asmaul-husna.ts`);
const { getNameDetails } = await load(`${WEB}/lib/asmaul-husna-details.ts`);

const write = (name: string, data: unknown) => {
  writeFileSync(join(OUT, name), JSON.stringify(data));
  console.log("wrote", name);
};

write("surahs.json", SURAH_LIST);
write("hadith-books.json", {
  groups: BOOK_GROUPS,
  books: HADITH_BOOKS.map((b: any) => ({ id: b.id, nameBn: b.nameBn, nameAr: b.nameAr, nameEn: b.nameEn, compilerBn: b.compilerBn, description: b.description, group: b.group, language: b.language, allSahih: !!b.allSahih })),
});
write("hadith-sections.json", Object.fromEntries(HADITH_BOOKS.map((b: any) => [b.id, getSections(b.id)])));
write("names.json", ASMAUL_HUSNA.map((n: any) => {
  const d = getNameDetails(n.id);
  return { ...n, transliteration: d.transliteration, reflection: d.reflection, evidence: d.evidence };
}));
copyFileSync(`${WEB}/data/dua-catalog.json`, join(OUT, "duas.json"));
console.log("copied duas.json");
