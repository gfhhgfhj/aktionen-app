// BILLA (incl. BILLA PLUS): full online range, ~12,000 items, ~25 requests.
// See docs/DECISIONS.md "Data sources, tested live".
import { makeProduct } from "../normalize.js";
import type { Product, StoreFetcher } from "../types.js";
import { fetchReweItems, mapReweItem, type ReweItem } from "./rewe.js";

const BASE_URL = "https://shop.billa.at";

export function mapBillaItem(item: ReweItem): Product | undefined {
  const input = mapReweItem(item, "billa", `${BASE_URL}/produkte`, item.inPromotion === true);
  return input && makeProduct(input);
}

export const billa: StoreFetcher = {
  id: "billa",
  async fetchProducts() {
    const items = await fetchReweItems(BASE_URL, (m) => console.log(`  billa ${m}`));
    return items.map(mapBillaItem).filter((p): p is Product => p !== undefined);
  },
};
