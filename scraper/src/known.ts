// data/penny.json: PENNY products beyond today's offers.
//
// PENNY only publishes its offers, so products.json (what runs today) misses
// two things the app needs: offers that start later, and products that were
// on offer before. Both live in this extra file, so app versions that don't
// know it never mistake them for running offers.
import { addDays } from "./history.js";
import type { PennyFile, Product } from "./types.js";

/** A product that has not been on offer for this long is dropped. */
export const KNOWN_KEEP_DAYS = 180;

const compact = (text: string | undefined): string =>
  (text ?? "")
    .toLowerCase()
    .replace(/ß/g, "ss")
    .normalize("NFD")
    .replace(/\p{Mn}+/gu, "")
    .replace(/[^a-z0-9]+/g, "");

/**
 * What stays the same when PENNY offers a product again: brand, name and size.
 * The item number doesn't (of 248 items, 13 kept theirs the week after).
 * Ported to Kotlin in android/…/data/match/ProductKey.kt; keep both in sync.
 */
export function productKey(p: Pick<Product, "brand" | "name" | "quantity" | "unit">): string {
  const brand = compact(p.brand);
  const name = compact(p.name);
  const full = name.includes(brand) ? name : brand + name;
  return `${full}|${p.quantity ?? ""}${p.unit ?? ""}`;
}

export const isUpcoming = (p: Product, today: string): boolean =>
  p.offerValidFrom !== undefined && p.offerValidFrom > today;

/** Adds today's PENNY offers to the known products; the newest offer wins. */
export function updatePenny(previous: PennyFile, running: Product[], upcoming: Product[], today: string): PennyFile {
  const byKey = new Map(previous.known.map((p) => [productKey(p), p]));
  for (const p of running) {
    byKey.set(productKey(p), { ...p, offerValidUntil: p.offerValidUntil ?? today });
  }
  const cutoff = addDays(today, -KNOWN_KEEP_DAYS);
  const byName = (a: Product, b: Product) => a.name.localeCompare(b.name, "de") || a.id.localeCompare(b.id);
  return {
    upcoming: [...upcoming].sort(byName),
    known: [...byKey.values()].filter((p) => (p.offerValidUntil ?? "") >= cutoff).sort(byName),
  };
}

export function parsePenny(text: string): PennyFile {
  const data = JSON.parse(text) as Partial<PennyFile>;
  if (!Array.isArray(data.upcoming) || !Array.isArray(data.known)) throw new Error("penny.json has the wrong shape");
  return { upcoming: data.upcoming, known: data.known };
}
