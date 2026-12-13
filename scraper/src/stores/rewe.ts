// BILLA and PENNY (both REWE group) share the same "product-discovery" API and
// item shape. Store-specific rules live in billa.ts and penny.ts.
import { getJson, expectArray } from "../http.js";
import { centsToEur, toCanonical, type ProductInput } from "../normalize.js";
import type { StoreId } from "../types.js";

export type RewePrice = {
  value?: number;
  promotionText?: string;
  promotionType?: string;
  promotionQuantity?: number;
  tags?: string[];
};

export type ReweItem = {
  sku: string;
  name: string;
  brand?: { name?: string } | null;
  amount?: string | number;
  volumeLabelKey?: string;
  volumeLabelShort?: string;
  descriptionShort?: string;
  inPromotion?: boolean;
  images?: string[];
  slug?: string;
  price?: {
    regular?: RewePrice;
    standard?: { value?: number };
    crossed?: number;
    discountPercentage?: number;
    validityStart?: string;
    validityEnd?: string;
  };
};

const PAGE_SIZE = 500;
/** Safety stop in case the API keeps returning pages. */
const MAX_PAGES = 60;

/** Fetches all items from a product-discovery listing, page by page. */
export async function fetchReweItems(baseUrl: string, log: (msg: string) => void): Promise<ReweItem[]> {
  const items: ReweItem[] = [];
  for (let page = 0; page < MAX_PAGES; page++) {
    const data = (await getJson(`${baseUrl}/api/product-discovery/products?pageSize=${PAGE_SIZE}&page=${page}`)) as {
      results?: unknown;
      total?: number;
    };
    const results = expectArray(data.results, "results") as ReweItem[];
    items.push(...results);
    log(`page ${page + 1}: ${items.length}/${data.total ?? "?"}`);
    if (results.length < PAGE_SIZE || (data.total !== undefined && items.length >= data.total)) break;
  }
  return items;
}

/** Offer condition such as "ab 2 Packungen"; built from the quantity if no text. */
function promotionCondition(regular: RewePrice | undefined): string | undefined {
  if (!regular) return undefined;
  if (regular.promotionText?.trim()) return regular.promotionText.trim();
  if (regular.promotionType === "FROM" && regular.promotionQuantity && regular.promotionQuantity > 1) {
    return `ab ${regular.promotionQuantity} Stk.`;
  }
  return undefined;
}

/**
 * Maps a REWE item to a ProductInput. Returns undefined for items without a
 * price (e.g. not sold online right now).
 */
export function mapReweItem(
  item: ReweItem,
  store: StoreId,
  productUrlBase: string,
  onOffer: boolean,
): ProductInput | undefined {
  const cents = item.price?.regular?.value;
  if (!cents || cents <= 0) return undefined;
  const price = centsToEur(cents);

  const standard = item.price?.standard?.value ?? item.price?.crossed;
  const regularPrice = standard ? centsToEur(standard) : undefined;

  const condition = promotionCondition(item.price?.regular);
  const pct = item.price?.discountPercentage;
  const pctText = pct && pct < 0 ? `${pct}%` : undefined;
  const offerText = [pctText, condition].filter(Boolean).join(" ") || undefined;

  const amount = typeof item.amount === "number" ? item.amount : Number.parseFloat(item.amount ?? "");
  const unitKey = item.volumeLabelKey || item.volumeLabelShort || "";

  return {
    store,
    storeProductId: item.sku,
    name: item.name,
    brand: item.brand?.name,
    quantity: toCanonical(amount, unitKey),
    price,
    regularPrice,
    onOffer,
    offerText,
    offerValidUntil: item.price?.validityEnd,
    url: item.slug ? `${productUrlBase}/${item.slug}` : undefined,
    imageUrl: item.images?.[0],
  };
}
