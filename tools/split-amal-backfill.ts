/**
 * One-time fix after splitting two amals (2026-12-13):
 *   "যুহরের আগের ও পরের সুন্নাত" → renamed "যুহরের আগের সুন্নাত" + new "যুহরের পরের সুন্নাত"
 *   "ইশার সুন্নাত ও বিতর"       → renamed "ইশার সুন্নাত"        + new "বিতরের নামাজ"
 * Old days only have an answer for the renamed item, so the new item shows as unticked there.
 * The old answer covered both, so this copies it to the new item and adds its points to that day's totals.
 *
 * Only touches entries last saved BEFORE the new item was created (later entries already have their own
 * answer) and never overwrites an existing answer. Safe to run twice.
 *
 * Run from the website folder (uses its .env DATABASE_URL and Prisma client; nothing in it is changed):
 *   cd D:/Asif/muhasabah
 *   node_modules/.bin/tsx --tsconfig tsconfig.json D:/Asif/muhasabahapp/tools/split-amal-backfill.ts          # DRY RUN: reads only
 *   node_modules/.bin/tsx --tsconfig tsconfig.json D:/Asif/muhasabahapp/tools/split-amal-backfill.ts --apply  # writes
 */
import { createRequire } from "node:module";

// This file lives in the app repo; load Prisma from the website folder (the current directory).
const { PrismaClient } = createRequire(`${process.cwd()}/package.json`)("@prisma/client");

// Same order as Next.js: .env.local wins over .env (loadEnvFile never overrides a value already set).
for (const file of [".env.local", ".env"]) {
  try {
    process.loadEnvFile(file);
  } catch {
    /* file missing */
  }
}

const PAIRS: Array<[from: string, to: string]> = [
  ["যুহরের আগের সুন্নাত", "যুহরের পরের সুন্নাত"],
  ["ইশার সুন্নাত", "বিতরের নামাজ"],
];

const apply = process.argv.includes("--apply");
const prisma = new PrismaClient();
const norm = (s: string) => s.normalize("NFC").trim();
const pct = (score: number, max: number) => (max <= 0 ? 0 : Math.round(Math.min(Math.max(score / max, 0), 1) * 10000) / 100);
const round2 = (n: number) => Math.round(n * 100) / 100;

async function main() {
  if (!process.env.DATABASE_URL) throw new Error("DATABASE_URL is not set.");
  const items = await prisma.amalItem.findMany({ select: { id: true, titleBn: true, points: true, createdAt: true } });
  const find = (title: string) => {
    const hits = items.filter((i) => norm(i.titleBn) === norm(title));
    if (hits.length !== 1) throw new Error(`"${title}": expected 1 amal item, found ${hits.length}`);
    return hits[0];
  };

  // entryId → pending change (both pairs can touch the same entry)
  const changes = new Map<string, { responses: any[]; totalScore: number; maxPossibleScore: number; added: string[] }>();

  for (const [fromTitle, toTitle] of PAIRS) {
    const from = find(fromTitle);
    const to = find(toTitle);
    const entries = await prisma.dailyAmalEntry.findMany({
      where: { updatedAt: { lt: to.createdAt }, responses: { some: { amalItemId: from.id } } },
      select: { id: true, userId: true, date: true, responses: true, totalScore: true, maxPossibleScore: true },
    });
    let copied = 0;
    let ticked = 0;
    for (const entry of entries) {
      const change = changes.get(entry.id) ?? { responses: [...entry.responses], totalScore: entry.totalScore, maxPossibleScore: entry.maxPossibleScore, added: [] };
      if (change.responses.some((r) => r.amalItemId === to.id)) continue;
      const old = change.responses.find((r) => r.amalItemId === from.id);
      if (!old) continue;
      const ratio = old.maxScore > 0 ? old.score / old.maxScore : 0;
      const score = round2(ratio * to.points);
      change.responses.push({ amalItemId: to.id, valueBoolean: old.valueBoolean ?? null, valueNumber: old.valueNumber ?? null, valueText: old.valueText ?? null, score, maxScore: to.points });
      change.totalScore = round2(change.totalScore + score);
      change.maxPossibleScore = round2(change.maxPossibleScore + to.points);
      change.added.push(toTitle);
      changes.set(entry.id, change);
      copied += 1;
      if (old.valueBoolean === true) ticked += 1;
    }
    console.log(`${fromTitle} → ${toTitle}: ${entries.length} days have the old answer, ${copied} to copy (${ticked} of them ticked ✓).`);
  }

  console.log(`Entries to update: ${changes.size}`);
  if (!apply) {
    console.log("DRY RUN — nothing written. Run again with --apply to write.");
    return;
  }
  let done = 0;
  for (const [id, c] of changes) {
    await prisma.dailyAmalEntry.update({
      where: { id },
      data: { responses: c.responses, totalScore: c.totalScore, maxPossibleScore: c.maxPossibleScore, completionPercentage: pct(c.totalScore, c.maxPossibleScore) },
    });
    done += 1;
  }
  console.log(`Updated ${done} entries.`);
}

main()
  .catch((e) => {
    console.error(e);
    process.exitCode = 1;
  })
  .finally(() => prisma.$disconnect());
