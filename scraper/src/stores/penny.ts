// PENNY: only the weekly offers are online (~500 items, 2 requests). Every
// item is an offer; the list also contains next week's offers, which get an
// offerValidFrom and end up in data/penny.json instead of products.json.
// See docs/DECISIONS.md "Data sources, tested live".
import { makeProduct, viennaToday } from "../normalize.js";
import type { Product, StoreFetcher } from "../types.js";
import { fetchReweItems, mapReweItem, type ReweItem } from "./rewe.js";

const BASE_URL = "https://www.penny.at";

/** Note shown with the offer when it only works with a coupon in the PENNY app. */
const APP_COUPON_RE = /penny app/i;

/** True if the offer runs today (inclusive). Items without dates are kept. */
export function isRunning(item: ReweItem, today: string): boolean {
  const start = item.price?.validityStart;
  const end = item.price?.validityEnd;
  return (!start || start <= today) && (!end || end >= today);
}

/** True if the offer starts after today. */
export function startsLater(item: ReweItem, today: string): boolean {
  const start = item.price?.validityStart;
  return start !== undefined && start > today;
}

export function mapPennyItem(item: ReweItem, today: string): Product | undefined {
  const later = startsLater(item, today);
  if (!later && !isRunning(item, today)) return undefined;
  const input = mapReweItem(item, "penny", `${BASE_URL}/produkte`, true);
  if (!input) return undefined;
  if (APP_COUPON_RE.test(item.descriptionShort ?? "")) {
    input.offerText = [input.offerText, "mit PENNY App"].filter(Boolean).join(", ");
  }
  if (later) input.offerValidFrom = item.price?.validityStart;
  return makeProduct(input);
}

export const penny: StoreFetcher = {
  id: "penny",
  async fetchProducts() {
    const today = viennaToday();
    const items = await fetchReweItems(BASE_URL, (m) => console.log(`  penny ${m}`));
    return items.map((i) => mapPennyItem(i, today)).filter((p): p is Product => p !== undefined);
  },
};
