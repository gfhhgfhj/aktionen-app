// Shared normalizers: turn store-specific raw values into the Product shape.
// Pure functions only, so they are easy to unit test.
import type { Product, StoreId, Unit } from "./types.js";

export type Quantity = { quantity: number; unit: Unit };

/**
 * Units are stored in canonical form: liquids in "l", weights in "kg",
 * countable items in "stk". So "1,5l", "1.5 l" and "1500ml" all become
 * { quantity: 1.5, unit: "l" }. The app formats small values back to ml/g.
 */
const UNIT_ALIASES: Record<string, { unit: Unit; factor: number }> = {
  l: { unit: "l", factor: 1 },
  lt: { unit: "l", factor: 1 },
  ltr: { unit: "l", factor: 1 },
  liter: { unit: "l", factor: 1 },
  cl: { unit: "l", factor: 0.01 },
  ml: { unit: "l", factor: 0.001 },
  kg: { unit: "kg", factor: 1 },
  g: { unit: "kg", factor: 0.001 },
  gr: { unit: "kg", factor: 0.001 },
  gramm: { unit: "kg", factor: 0.001 },
  dag: { unit: "kg", factor: 0.01 },
  stk: { unit: "stk", factor: 1 },
  st: { unit: "stk", factor: 1 },
  "stück": { unit: "stk", factor: 1 },
  stueck: { unit: "stk", factor: 1 },
  // REWE (BILLA/PENNY) unit keys for countable packaging
  pk: { unit: "stk", factor: 1 }, // Packung
  pa: { unit: "stk", factor: 1 }, // Packung/Paar
  tb: { unit: "stk", factor: 1 }, // Tabs/Teebeutel
  bl: { unit: "stk", factor: 1 }, // Blatt
  rl: { unit: "stk", factor: 1 }, // Rolle
  bd: { unit: "stk", factor: 1 }, // Bund
};

/** Rounds to 3 decimals to avoid 6 * 0.33 = 1.9800000000000002. */
const round3 = (n: number): number => Math.round(n * 1000) / 1000;

/** Parses a German/Austrian number: "1,5" → 1.5, "1.000" (with g/ml) → 1000. */
function parseNumber(raw: string, unitKey: string): number {
  const isThousands = /^\d{1,3}(\.\d{3})+$/.test(raw) && (unitKey === "g" || unitKey === "ml");
  const cleaned = isThousands ? raw.replace(/\./g, "") : raw.replace(",", ".");
  return Number.parseFloat(cleaned);
}

/** Converts an amount in a store's unit (e.g. 500 + "g") to canonical form. */
export function toCanonical(amount: number, unitKey: string): Quantity | undefined {
  const alias = UNIT_ALIASES[unitKey.trim().toLowerCase().replace(/\.$/, "")];
  if (!alias || !Number.isFinite(amount) || amount <= 0) return undefined;
  return { quantity: round3(amount * alias.factor), unit: alias.unit };
}

const UNIT_PATTERN = "kg|dag|gramm|gr|g|ml|cl|liter|ltr|lt|l|stück|stueck|stk|st";
const NUM = "\\d+(?:[.,]\\d+)*";
const QUANTITY_RE = new RegExp(
  `(?:(\\d+)\\s*[x×]\\s*)?(${NUM})\\s*(${UNIT_PATTERN})\\.?(?![a-zäöüß])`,
  "giu",
);

/**
 * Finds a quantity in free text such as "1,5l", "6x0,5l", "500 g", "330 ML",
 * "Coca-Cola zero 0,33l Dose" or "10 Stück". Multipacks are multiplied out:
 * "6x0,5l" → 3 l. If the text has several quantities, the last one wins
 * (sizes are usually at the end of product names).
 */
export function parseQuantity(text: string | undefined | null): Quantity | undefined {
  if (!text) return undefined;
  let last: Quantity | undefined;
  for (const m of text.matchAll(QUANTITY_RE)) {
    const [, packRaw, numRaw, unitRaw] = m;
    if (!numRaw || !unitRaw) continue;
    const unitKey = unitRaw.toLowerCase();
    const pack = packRaw ? Number.parseInt(packRaw, 10) : 1;
    const q = toCanonical(pack * parseNumber(numRaw, unitKey), unitKey);
    if (q) last = q;
  }
  return last;
}

/** Cents (integer) → euros, e.g. 189 → 1.89. */
export const centsToEur = (cents: number): number => Math.round(cents) / 100;

/** Rounds a euro value to whole cents. */
export const roundEur = (eur: number): number => Math.round(eur * 100) / 100;

/** "-25%" when the regular price is known and higher than the price. */
export function discountText(price: number, regularPrice: number | undefined): string | undefined {
  if (regularPrice === undefined || regularPrice <= price) return undefined;
  const pct = Math.round((1 - price / regularPrice) * 100);
  return pct > 0 ? `-${pct}%` : undefined;
}

/** Collapses whitespace and removes footnote markers such as "*", "¹", "²". */
export function cleanName(name: string): string {
  return name
    .replace(/[*¹²³⁴⁵⁶⁷⁸⁹⁰]+/g, "")
    .replace(/\s+/g, " ")
    .replace(/\s+([,.])/g, "$1")
    .trim();
}

/** Today's date in Vienna as YYYY-MM-DD (the scraper runs on UTC machines). */
export function viennaToday(now: Date = new Date()): string {
  return new Intl.DateTimeFormat("en-CA", {
    timeZone: "Europe/Vienna",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(now);
}

export type ProductInput = {
  store: StoreId;
  storeProductId: string;
  name: string;
  brand?: string | undefined;
  quantity?: Quantity | undefined;
  gtin?: string | undefined;
  price: number;
  regularPrice?: number | undefined;
  onOffer: boolean;
  offerText?: string | undefined;
  offerValidFrom?: string | undefined;
  offerValidUntil?: string | undefined;
  url?: string | undefined;
  imageUrl?: string | undefined;
};

/**
 * Builds a Product and drops every empty optional field, so the JSON stays
 * small and matches the spec exactly (no `"brand": null` etc.).
 */
export function makeProduct(input: ProductInput): Product {
  const regularPrice =
    input.regularPrice !== undefined && input.regularPrice > input.price ? input.regularPrice : undefined;
  const offerText = input.onOffer
    ? (input.offerText?.trim() || discountText(input.price, regularPrice))
    : undefined;
  const fields: Record<string, unknown> = {
    id: `${input.store}:${input.storeProductId}`,
    store: input.store,
    name: cleanName(input.name),
    brand: input.brand?.trim() || undefined,
    quantity: input.quantity?.quantity,
    unit: input.quantity?.unit,
    gtin: input.gtin,
    price: roundEur(input.price),
    regularPrice: input.onOffer && regularPrice !== undefined ? roundEur(regularPrice) : undefined,
    onOffer: input.onOffer,
    offerText,
    offerValidFrom: input.onOffer ? input.offerValidFrom : undefined,
    offerValidUntil: input.onOffer ? input.offerValidUntil : undefined,
    url: input.url,
    imageUrl: input.imageUrl,
  };
  for (const key of Object.keys(fields)) {
    if (fields[key] === undefined || fields[key] === "") delete fields[key];
  }
  return fields as Product;
}
