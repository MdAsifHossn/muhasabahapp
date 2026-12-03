/**
 * Exports the static data of the website's public pages (/mahram, /prayer/duas, Quran para list)
 * as JSON for the app. Read-only use of D:\Asif\muhasabah.
 * Run (from the website folder, with its tsx + tsconfig paths):
 *   cd D:/Asif/muhasabah && node_modules/.bin/tsx --tsconfig tsconfig.json <app repo>/tools/export-pages-data.ts
 * OUT_DIR defaults to <app repo>/app/src/main/assets/data (next to this script).
 */
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";
const load = (p: string) => import(pathToFileURL(p).href);

const WEB = process.env.WEB_SRC ?? "D:/Asif/muhasabah/src";
const HERE = dirname(fileURLToPath(import.meta.url));
const OUT = process.env.OUT_DIR ?? join(HERE, "../app/src/main/assets/data");
mkdirSync(OUT, { recursive: true });

const { MAHRAM_RELATIONS, MAHRAM_SOURCES } = await load(`${WEB}/lib/mahrams.ts`);
const { SALAT_DUAS, SALAT_STAGES } = await load(`${WEB}/lib/salat-duas.ts`);
const { JUZ_STARTS } = await load(`${WEB}/lib/quran.ts`);

const write = (name: string, data: unknown) => {
  writeFileSync(join(OUT, name), JSON.stringify(data));
  console.log("wrote", name);
};

write("mahrams.json", { sources: MAHRAM_SOURCES, relations: MAHRAM_RELATIONS });
write("salat-duas.json", { stages: SALAT_STAGES, duas: SALAT_DUAS });
write("juz-starts.json", JUZ_STARTS);
