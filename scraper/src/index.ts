// Daily run: fetch BILLA and PENNY one after another, write /data.
// Usage: npm run scrape            (BILLA + PENNY, writes /data)
//        npm run scrape -- spar    (any single store, for testing; does not write files)
// SPAR is not part of the daily run: the app fetches it (docs/DECISIONS.md).
import { DATA_DIR, writeData } from "./output.js";
import { billa } from "./stores/billa.js";
import { penny } from "./stores/penny.js";
import { spar } from "./stores/spar.js";
import { isOffer, SCRAPED_STORES, STORE_IDS, type Product, type StoreFetcher, type StoreId, type StoreStatus } from "./types.js";

const FETCHERS: Record<StoreId, StoreFetcher> = { billa, spar, penny };

async function runStore(fetcher: StoreFetcher): Promise<{ products: Product[]; status: StoreStatus }> {
  const started = Date.now();
  console.log(`${fetcher.id}: fetching…`);
  try {
    const products = await fetcher.fetchProducts();
    if (products.length === 0) throw new Error("0 products returned (API changed or blocked?)");
    const seconds = Math.round((Date.now() - started) / 1000);
    console.log(`${fetcher.id}: ok, ${products.length} products, ${products.filter(isOffer).length} offers (${seconds}s)`);
    return { products, status: { status: "ok", count: products.length } };
  } catch (err) {
    const error = err instanceof Error ? err.message : String(err);
    console.error(`${fetcher.id}: FAILED: ${error}`);
    return { products: [], status: { status: "failed", error } };
  }
}

async function main() {
  const args = process.argv.slice(2);
  const selected: StoreId[] = args.length > 0 ? STORE_IDS.filter((id) => args.includes(id)) : [...SCRAPED_STORES];
  const isDailyRun = selected.length === SCRAPED_STORES.length && SCRAPED_STORES.every((id) => selected.includes(id));

  const stores: Partial<Record<StoreId, StoreStatus>> = {};
  const byId = new Map<string, Product>();
  for (const id of selected) {
    const { products, status } = await runStore(FETCHERS[id]);
    stores[id] = status;
    for (const p of products) if (!byId.has(p.id)) byId.set(p.id, p);
  }
  const products = [...byId.values()];

  if (!isDailyRun) {
    console.log(`Partial run (${selected.join(", ")}): ${products.length} products. No files written.`);
    return;
  }

  // If every store failed, keep yesterday's files untouched and fail the job.
  if (Object.values(stores).every((s) => s.status === "failed")) {
    console.error("All stores failed. Nothing written.");
    process.exitCode = 1;
    return;
  }

  const result = await writeData(products, stores);
  console.log(
    `Wrote ${result.products} products, ${result.offers} offers, history for ${result.tracked} products to ${DATA_DIR}`,
  );
}

await main();
