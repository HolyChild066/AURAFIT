import fs from "node:fs";
import path from "node:path";

const ROOT = process.cwd();
const EXERCISES_DIR = path.join(ROOT, "catalogue", "exercises");
const STILL_DIR = path.join(ROOT, "catalogue", "media", "still");
const CLIP_DIR = path.join(ROOT, "catalogue", "media", "clip");
const OUT_FILE = path.join(ROOT, "app", "src", "main", "assets", "exercises.json");

function titleCaseName(raw) {
  if (!raw || typeof raw !== "string") return "";
  return raw
    .trim()
    .split(/\s+/)
    .map((word) => {
      if (!word) return word;
      if (word.startsWith("(") && word.length > 1) {
        return "(" + word.slice(1).charAt(0).toUpperCase() + word.slice(2);
      }
      return word.charAt(0).toUpperCase() + word.slice(1);
    })
    .join(" ");
}

const files = fs
  .readdirSync(EXERCISES_DIR)
  .filter((f) => f.endsWith(".json"))
  .sort();

const byId = new Map();
for (const file of files) {
  const full = path.join(EXERCISES_DIR, file);
  const parsed = JSON.parse(fs.readFileSync(full, "utf8"));
  if (!parsed.id) {
    throw new Error(`Missing id in ${file}`);
  }
  byId.set(String(parsed.id), parsed);
}

function resolveBase(entry) {
  let curr = entry;
  const seen = new Set();
  while (curr && curr.variantOf) {
    if (seen.has(curr.id)) {
      throw new Error(`Cycle detected in variantOf at ${curr.id}`);
    }
    seen.add(curr.id);
    const parent = byId.get(String(curr.variantOf));
    if (!parent) {
      throw new Error(`Missing parent ${curr.variantOf} for variant ${curr.id}`);
    }
    curr = parent;
  }
  return curr;
}

const output = [];
let variantCount = 0;
let canonicalCount = 0;
let missingStill = 0;
let missingClip = 0;

for (const [id, entry] of [...byId.entries()].sort((a, b) => a[0].localeCompare(b[0]))) {
  const isVariant = Boolean(entry.variantOf);
  const base = isVariant ? resolveBase(entry) : entry;
  const baseName = titleCaseName(entry.name || base.name || "");
  if (!baseName) {
    throw new Error(`Empty name after resolution for ${id}`);
  }
  const displayName = isVariant ? `${baseName} (Female Variant)` : baseName;

  if (isVariant) variantCount++;
  else canonicalCount++;

  if (!fs.existsSync(path.join(STILL_DIR, `${id}.webp`))) missingStill++;
  if (!fs.existsSync(path.join(CLIP_DIR, `${id}.mp4`))) missingClip++;

  output.push({
    id,
    name: displayName,
    bodyPart: entry.bodyPart || base.bodyPart || "",
    target: entry.target || base.target || "",
    secondaryMuscles: Array.isArray(entry.secondaryMuscles)
      ? entry.secondaryMuscles
      : Array.isArray(base.secondaryMuscles)
        ? base.secondaryMuscles
        : [],
    equipment: entry.equipment || base.equipment || "",
    needs: Array.isArray(entry.needs)
      ? entry.needs
      : Array.isArray(base.needs)
        ? base.needs
        : [],
    category: entry.category || base.category || "strength",
    hold: Boolean(entry.hold ?? base.hold ?? false),
    assisted: Boolean(entry.assisted ?? base.assisted ?? false),
    track: entry.track || base.track || "",
    machineKind: entry.machineKind || base.machineKind || "",
    variantOf: entry.variantOf ? String(entry.variantOf) : "",
    femaleVariant: entry.femaleVariant ? String(entry.femaleVariant) : "",
    description: entry.description || base.description || "",
    instructions: Array.isArray(entry.instructions)
      ? entry.instructions
      : Array.isArray(base.instructions)
        ? base.instructions
        : [],
    source: entry.textSource || base.textSource || "opengym",
  });
}

fs.mkdirSync(path.dirname(OUT_FILE), { recursive: true });
fs.writeFileSync(OUT_FILE, JSON.stringify(output), "utf8");

const templateIds = [
  "0025", "0047", "0405", "0334", "0201", "0027", "0652", "0198",
  "0294", "0043", "0085", "0739", "1060", "0463", "1162", "0032",
];
const outIds = new Set(output.map((e) => e.id));
const missingTemplates = templateIds.filter((id) => !outIds.has(id));
const sizeMB = (fs.statSync(OUT_FILE).size / 1048576).toFixed(2);

console.log(
  JSON.stringify(
    {
      total: output.length,
      canonicalCount,
      variantCount,
      missingStill,
      missingClip,
      missingTemplates,
      outSizeMB: sizeMB,
      sampleCanonical: output[0]?.name,
      sampleVariant: output.find((e) => e.variantOf)?.name,
    },
    null,
    2
  )
);
