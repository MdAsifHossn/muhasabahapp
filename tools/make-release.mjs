// Packs a release for sideloading (no Play Store): copies the signed release APK to
// release/muhasabah.apk and writes release/version.json, the two files to attach to a
// GitHub release of the public "muhasabahapp" repo (the app reads
// .../releases/latest/download/version.json to offer updates).
//
//   npm run release -- --notes="কী নতুন" [--min=3]
//
// Build first: .\gradlew.bat assembleRelease  (needs keystore.properties for your own key).
import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";

const root = path.dirname(path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, "$1")));
const args = Object.fromEntries(process.argv.slice(2).map((a) => a.replace(/^--/, "").split(/=(.*)/s).slice(0, 2)));

const gradle = fs.readFileSync(path.join(root, "app", "build.gradle.kts"), "utf8");
// --code / --name: the numbers CI passed to Gradle (-PversionCode / -PversionName); else the defaults in build.gradle.kts.
const versionCode = Number(args.code ?? gradle.match(/\?: (\d+)\s*$/m)?.[1] ?? gradle.match(/versionCode\s*=\s*(\d+)/)?.[1]);
const versionName = args.name ?? gradle.match(/versionName = .*\?: "([^"]+)"/)?.[1] ?? gradle.match(/versionName\s*=\s*"([^"]+)"/)?.[1] ?? String(versionCode);
if (!versionCode) throw new Error("versionCode not found in app/build.gradle.kts");

const apk = path.join(root, "app", "build", "outputs", "apk", "release", "app-release.apk");
if (!fs.existsSync(apk)) throw new Error("Build the release APK first: .\\gradlew.bat assembleRelease");
if (!fs.existsSync(path.join(root, "keystore.properties"))) {
  console.warn("WARNING: keystore.properties is missing — this APK is signed with the DEBUG key.\n" +
    "Phones that install it cannot later update to an APK signed with your own key (they must uninstall first).");
}

const out = path.join(root, "release");
fs.mkdirSync(out, { recursive: true });
fs.copyFileSync(apk, path.join(out, "muhasabah.apk"));
const sha256 = crypto.createHash("sha256").update(fs.readFileSync(apk)).digest("hex");
const info = {
  versionCode,
  versionName,
  apk: "muhasabah.apk",
  notes: args.notes ?? "",
  minVersionCode: Number(args.min ?? 0),
  sha256,
  date: new Date().toISOString().slice(0, 10),
};
fs.writeFileSync(path.join(out, "version.json"), JSON.stringify(info, null, 2) + "\n");
const mb = (fs.statSync(apk).size / 1048576).toFixed(1);
console.log(`release/muhasabah.apk (${mb} MB) + release/version.json — v${versionName} (${versionCode})`);
console.log(`Upload both to a new GitHub release, tag v${versionName}.`);
