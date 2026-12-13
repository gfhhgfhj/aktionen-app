// SPAR (incl. EUROSPAR, INTERSPAR): offers only (owner's decision), ~1,700
// items, ~52 requests of 32 hits. Uses the SPAR-Produktwelt search API.
//
// NOT part of the daily GitHub run: SPAR answers GitHub's servers with 403.
// The Android app fetches SPAR itself from the phone; this file (and its
// tests in test/stores.test.ts) is the reference for that Kotlin port.
// Local test: npm run scrape -- spar
// See docs/DECISIONS.md "Data sources, tested live" and "offers-only".
import { getJson, expectArray } from "../http.js";
import { makeProduct, parseQuantity } from "../normalize.js";
import type { Product, StoreFetcher } from "../types.js";

const SEARCH_URL = "https://api-scp.spar-ics.com/ecom/pw/v1/search/v1/search";
/** The market the website uses before you pick one; national prices. */
const MARKET_ID = "8999";
/** The API never returns more than 32 hits per page. */
const HITS_PER_PAGE = 32;
const MAX_PAGES = 150;

export type SparGeoValues = {
  calculatedPrice?: number;
  basePrice?: number;
  stattPrice?: number | null;
  inAngebot?: boolean;
  promotionBadgeText?: string | null;
};

export type SparHit = {
  masterValues: {
    productId: string;
    name1?: string;
    name2?: string;
    name3?: string;
    slug?: string;
    productImage_assetUrl?: string;
    geoInformation?: { market?: string; geoValues: SparGeoValues }[];
  };
};

export function mapSparHit(hit: SparHit): Product | undefined {
  const m = hit.masterValues;
  const geo = (m.geoInformation?.find((g) => g.market === MARKET_ID) ?? m.geoInformation?.[0])?.geoValues;
  const price = geo?.calculatedPrice;
  if (!geo || !price || price <= 0) return undefined;

  const regularPrice = geo.stattPrice ?? geo.basePrice;
  const badge = geo.promotionBadgeText?.trim() || undefined;
  // Some "inAngebot" items are coupon-only in the SPAR app with no visible
  // price change; those are no real offer for us (see DECISIONS.md).
  const cheaper = regularPrice !== undefined && regularPrice > price;
  const onOffer = geo.inAngebot === true && (cheaper || badge !== undefined);

  // name1 is usually the brand ("SPAR"), name2 the product. Some items only
  // have name1 ("Coca-Cola zero 0,33l Dose").
  const name1 = m.name1?.trim() ?? "";
  const name2 = m.name2?.trim() ?? "";
  const name = name2 ? `${name1} ${name2}` : name1;

  return makeProduct({
    store: "spar",
    storeProductId: m.productId,
    name,
    brand: name2 ? name1 : undefined,
    quantity: parseQuantity(m.name3) ?? parseQuantity(name),
    price,
    regularPrice,
    onOffer,
    offerText: badge,
    url: m.slug ? `https://www.spar.at/produktwelt/${m.slug}` : undefined,
    imageUrl: m.productImage_assetUrl?.replace("{size}", "500").replace("{ext}", "jpg"),
  });
}

export const spar: StoreFetcher = {
  id: "spar",
  async fetchProducts() {
    const hits: SparHit[] = [];
    let pageCount = 1;
    for (let page = 1; page <= pageCount && page <= MAX_PAGES; page++) {
      const params = new URLSearchParams({
        query: "*",
        sort: "Relevancy:asc",
        page: String(page),
        hitsPerPage: String(HITS_PER_PAGE),
        marketId: MARKET_ID,
        showPermutedSearchParams: "false",
        filter: "inAngebot:true",
      });
      const data = (await getJson(`${SEARCH_URL}?${params}`, { Referer: "https://www.spar.at/produktwelt/" })) as {
        hits?: unknown;
        totalHits?: number;
        paging?: { pageCount?: number };
      };
      hits.push(...(expectArray(data.hits, "hits") as SparHit[]));
      pageCount = data.paging?.pageCount ?? page;
      if (page % 10 === 0 || page === pageCount) console.log(`  spar page ${page}/${pageCount}: ${hits.length}/${data.totalHits ?? "?"}`);
    }
    return hits.map(mapSparHit).filter((p): p is Product => p !== undefined);
  },
};
