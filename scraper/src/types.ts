// Shared data model, mirrors docs/SPEC.md ("Data model").

export const STORE_IDS = ["billa", "spar", "penny"] as const;
export type StoreId = (typeof STORE_IDS)[number];

/**
 * Stores the daily GitHub job scrapes. SPAR blocks datacenter IPs (HTTP 403
 * from GitHub's runners), so the Android app fetches SPAR offers itself; see
 * docs/DECISIONS.md. src/stores/spar.ts stays as the reference for that port.
 */
export const SCRAPED_STORES = ["billa", "penny"] as const satisfies readonly StoreId[];

export type Unit = "l" | "ml" | "kg" | "g" | "stk";

export type PricePoint = { date: string; price: number };

export type Product = {
  /** `${store}:${storeProductId}` */
  id: string;
  store: StoreId;
  /** As written by the store. */
  name: string;
  brand?: string;
  quantity?: number;
  unit?: Unit;
  /** EAN if available, used to match across stores. */
  gtin?: string;
  /** Current price in EUR. */
  price: number;
  regularPrice?: number;
  onOffer: boolean;
  /** e.g. "-25%", "1+1 gratis", "ab 2 Stk." */
  offerText?: string;
  /** ISO date; only set while the offer has not started yet (data/penny.json). */
  offerValidFrom?: string;
  /** ISO date (YYYY-MM-DD). */
  offerValidUntil?: string;
  url?: string;
  imageUrl?: string;
  /** Last 90 days, trimmed. */
  history?: PricePoint[];
};

/** A product that is currently on offer (entries of data/offers.json). */
export type Offer = Product & { onOffer: true };

export type StoreStatus =
  | { status: "ok"; count: number }
  | { status: "failed"; error: string };

/** data/meta.json. Only lists the stores the scraper fetches (not SPAR). */
export type Meta = {
  generatedAt: string;
  stores: Partial<Record<StoreId, StoreStatus>>;
};

/** data/penny.json, see src/known.ts. */
export type PennyFile = {
  /** Offers that start later, with offerValidFrom. */
  upcoming: Product[];
  /** Every product as it was last on offer. */
  known: Product[];
};

/** Every store module in src/stores/ implements this. */
export type StoreFetcher = {
  id: StoreId;
  /** Today's products; PENNY also returns upcoming offers (offerValidFrom set). */
  fetchProducts(): Promise<Product[]>;
};

export const isOffer = (p: Product): p is Offer => p.onOffer;
