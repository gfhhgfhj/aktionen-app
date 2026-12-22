// Writes /data: products.json, offers.json, penny.json, meta.json and history.json.
import { mkdir, readFile, writeFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import { parseHistory, pruneHistory, recordPrices, type History } from "./history.js";
import { parsePenny, updatePenny } from "./known.js";
import { viennaToday } from "./normalize.js";
import { isOffer, type Meta, type PennyFile, type Product, type StoreId, type StoreStatus } from "./types.js";

export const DATA_DIR = fileURLToPath(new URL("../../data/", import.meta.url));

/** One entry per line: small git diffs, still valid JSON. */
const toJsonLines = (items: unknown[]): string =>
  items.length === 0 ? "[]\n" : `[\n${items.map((i) => JSON.stringify(i)).join(",\n")}\n]\n`;

const toJsonObjectLines = (obj: Record<string, unknown>): string => {
  const keys = Object.keys(obj).sort();
  return keys.length === 0
    ? "{}\n"
    : `{\n${keys.map((k) => `${JSON.stringify(k)}:${JSON.stringify(obj[k])}`).join(",\n")}\n}\n`;
};

async function readHistory(): Promise<History> {
  try {
    return parseHistory(await readFile(`${DATA_DIR}history.json`, "utf8"));
  } catch (err) {
    if ((err as NodeJS.ErrnoException).code === "ENOENT") return {};
    throw err;
  }
}

async function readPenny(): Promise<PennyFile> {
  try {
    return parsePenny(await readFile(`${DATA_DIR}penny.json`, "utf8"));
  } catch (err) {
    if ((err as NodeJS.ErrnoException).code === "ENOENT") return { upcoming: [], known: [] };
    throw err;
  }
}

const pennyJson = (file: PennyFile): string =>
  `{"upcoming":${toJsonLines(file.upcoming).trimEnd()},\n"known":${toJsonLines(file.known).trimEnd()}}\n`;

export async function writeData(
  products: Product[],
  stores: Partial<Record<StoreId, StoreStatus>>,
  options: { today?: string; generatedAt?: string; upcoming?: Product[] } = {},
): Promise<{ products: number; offers: number; tracked: number }> {
  const today = options.today ?? viennaToday();
  const history = pruneHistory(recordPrices(await readHistory(), products, today), today);

  const sorted = [...products].sort((a, b) => a.store.localeCompare(b.store) || a.name.localeCompare(b.name, "de"));
  // products.json carries the history (for the detail screen); offers.json
  // stays small without it, because the app downloads it every day.
  const withHistory = sorted.map((p) => {
    const points = history[p.id]?.points;
    return points && points.length > 0 ? { ...p, history: points } : p;
  });
  const offers = sorted.filter(isOffer);
  const meta: Meta = { generatedAt: options.generatedAt ?? new Date().toISOString(), stores };

  await mkdir(DATA_DIR, { recursive: true });
  await writeFile(`${DATA_DIR}products.json`, toJsonLines(withHistory));
  await writeFile(`${DATA_DIR}offers.json`, toJsonLines(offers));
  // If PENNY failed today, the file stays as it is.
  if (stores.penny?.status === "ok") {
    const running = sorted.filter((p) => p.store === "penny");
    const penny = updatePenny(await readPenny(), running, options.upcoming ?? [], today);
    await writeFile(`${DATA_DIR}penny.json`, pennyJson(penny));
  }
  await writeFile(`${DATA_DIR}history.json`, toJsonObjectLines(history));
  await writeFile(`${DATA_DIR}meta.json`, `${JSON.stringify(meta, null, 2)}\n`);
  return { products: sorted.length, offers: offers.length, tracked: Object.keys(history).length };
}
