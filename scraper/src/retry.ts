// Afternoon retry of the daily scrape (see .github/workflows/scrape.yml).
// The stores sometimes block single GitHub servers for a while, so a second
// run later in the day fixes most one-off failures.
//
//   npm run retry -- check     prints run=true|false (for $GITHUB_OUTPUT)
//   npm run retry -- guard <previous meta.json>
//                              exits 1 if the new data covers fewer stores
//                              than the morning run did (then the workflow
//                              throws the new data away)
import { readFile } from "node:fs/promises";
import { DATA_DIR } from "./output.js";
import { viennaToday } from "./normalize.js";
import { SCRAPED_STORES, type Meta, type StoreId } from "./types.js";

const okStores = (meta: Meta): StoreId[] =>
  SCRAPED_STORES.filter((id) => meta.stores[id]?.status === "ok");

/** Retry unless today's data is there and every store worked. */
export function needsRetry(meta: Meta | null, today: string): boolean {
  if (!meta) return true;
  if (viennaToday(new Date(meta.generatedAt)) !== today) return true;
  return okStores(meta).length < SCRAPED_STORES.length;
}

/**
 * The retry may only replace the data if it lost nothing: every store that
 * worked this morning must have worked again. Data from an earlier day is
 * always worth replacing.
 */
export function retryKeepsStores(before: Meta | null, after: Meta, today: string): boolean {
  if (!before || viennaToday(new Date(before.generatedAt)) !== today) return true;
  const now = okStores(after);
  return okStores(before).every((id) => now.includes(id));
}

async function readMeta(path: string): Promise<Meta | null> {
  try {
    return JSON.parse(await readFile(path, "utf8")) as Meta;
  } catch (err) {
    if ((err as NodeJS.ErrnoException).code === "ENOENT") return null;
    throw err;
  }
}

async function main() {
  const [command, previousPath] = process.argv.slice(2);
  const today = viennaToday();
  const current = await readMeta(`${DATA_DIR}meta.json`);

  if (command === "check") {
    const run = needsRetry(current, today);
    console.log(run ? "Today's data is missing or incomplete: retrying." : "Today's data is complete: nothing to do.");
    console.log(`run=${run}`);
    return;
  }
  if (command === "guard" && previousPath) {
    if (!current) throw new Error("No meta.json after the scrape.");
    if (retryKeepsStores(await readMeta(previousPath), current, today)) {
      console.log("Retry data is at least as complete as before: keeping it.");
    } else {
      console.error("Retry got fewer stores than this morning: keeping the morning data.");
      process.exitCode = 1;
    }
    return;
  }
  console.error("Usage: retry check | retry guard <previous meta.json>");
  process.exitCode = 2;
}

// Only run the command line part when started directly, not in tests.
if (process.argv[1]?.endsWith("retry.ts")) await main();
