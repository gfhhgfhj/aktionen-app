# Decisions

Short log of non-obvious choices. Newest at the bottom.

## 2026-12-13: Repo layout and scraper tooling
- Monorepo: `/scraper` (Node + TS), `/data` (generated JSON), `/android` (app, later).
- Scraper is ESM TypeScript run directly with `tsx` (no build step); `tsc --noEmit`
  only for type checking. Strict mode plus `noUncheckedIndexedAccess` and
  `exactOptionalPropertyTypes`, because scraped JSON is full of missing fields.
- Tests with vitest, in `scraper/test/`.
- Uses Node's built-in `fetch`, so there is no HTTP library dependency.
- Shared types in `scraper/src/types.ts` mirror `docs/SPEC.md`. `Offer` is just a
  `Product` with `onOffer: true`, so `offers.json` is a filtered `products.json`.
- `meta.json` stores the status of each store (ok + count / failed + error), so one
  broken store never blocks the others.

## 2026-12-13: Data sources, tested live

Started from Heisse Preise (`badlogic/heissepreise`, last push 2026-02-17; the
`zickb` fork has not changed since 2023 and is not useful). Heisse Preise only
stores one price per product and ignores promotions, so we reuse its endpoints
and pagination ideas, not its normalizers. Two of its three fetchers no longer
work for us (see below).

### BILLA: works (same API as Heisse Preise)
- `GET https://shop.billa.at/api/product-discovery/products?pageSize=500&page=N`
  lists the whole catalogue without categories: 12,202 items, so about 25
  requests (about 1 MB and 8 s each). Heisse Preise crawls per category; the flat
  list is simpler. The `q=` parameter is ignored. Do not send `storeId`: Heisse
  Preise found it returns 0 items outside Austria (GitHub runners are in the US).
- Detail: `GET .../api/product-discovery/products/{sku}` (e.g. `00-13851`).
- Fields per item: `sku`, `name`, `brand.name`, `amount` + `volumeLabelShort`
  (quantity/unit), `images`, `slug`, `inPromotion` (offer flag),
  `price.regular.value` (current price, cents), `price.standard.value` (normal
  price, only when on offer), `price.crossed`, `price.discountPercentage` (e.g. -25),
  `price.regular.promotionText` ("ab 2 Packungen"), `promotionType` ("FROM"),
  `promotionQuantity`, `tags` (`pt-aktion`, `pt-multi`, `pt-2plus1`, `pt-3plus1`,
  `pt-tiefpreis`, `pt-abverkauf`, ...), `price.lowestPrice`.
- Not available: GTIN/EAN (not in the list or the detail endpoint) and the offer
  end date.
- "ab 2 Packungen" offers: `regular.value` is the price per item when you buy
  the promo quantity, so the app must show the condition (`offerText`) and not
  only the price.

### SPAR: the Heisse Preise endpoint is dead, a new one works
- The old FactFinder channel `search-spar.spar-ics.com/.../products_lmos_at` returns
  400 "Channel does not exist". The INTERSPAR online shop returns 410 Gone. SPAR now
  has a "SPAR-Produktwelt" catalogue instead (spar.at/produktwelt).
- New API, found from the Produktwelt page's network requests, which works with
  plain HTTP (no cookies, no token):
  `GET https://api-scp.spar-ics.com/ecom/pw/v1/search/v1/search?query=*&sort=Relevancy:asc&page=N&hitsPerPage=32&marketId=8999&filter=inAngebot:true`
  - 43,529 products in total; 1,664 on offer today with `filter=inAngebot:true`.
  - At most 32 hits per page, whatever you ask for. Offers alone take about 52
    requests. The full catalogue would take about 1,361.
  - `marketId=8999` is what the site sends before you pick a market. We assume
    it gives the national prices. Regional offers need a real market (not used).
- Fields: `masterValues.productId` (SPAR article number, not an EAN), `name1`
  (name), `name2`, `name3` (size, e.g. "330 ML", "0,5 L"), `slug`,
  `productImage_assetUrl` (`{size}`/`{ext}` template), and in
  `geoInformation[0].geoValues`: `calculatedPrice` (price you pay), `basePrice`,
  `stattPrice` (normal price when on offer), `inAngebot`, `promotionBadgeText`
  ("12 + 12 GRATIS - ab 24 Stk. je"), `mengenRabatt`, `prozentRabatt`,
  `isPreisGesenkt`, `immerBillig`, `comparisonPrice_*` (unit price),
  `last_imported_price`.
- Not available in the API: offer end date. GTIN (`mainGtin`) is only on the
  product web page, which sits behind a Cloudflare JavaScript challenge (403 for
  scripts). We do not try to get around that, so the scraper has no SPAR GTIN.
- spar.at web pages in general return a Cloudflare challenge to scripts; only
  `api-scp.spar-ics.com` is reachable. If that changes, SPAR breaks.

### PENNY: the Heisse Preise endpoint is dead, the new one has offers only
- The old `www.penny.at/api/products` returns 404 (Heisse Preise disabled PENNY on
  2025-10-14). PENNY now uses the same REWE `product-discovery` API as BILLA:
  `GET https://www.penny.at/api/product-discovery/products?pageSize=500&page=N`
- Only 504 items: the weekly offers ("Wochenangebote", `parentCategories` like
  "Alle Angebote > Angebote ab 10.12."). PENNY's normal range is not online. So
  PENNY offers work, but PENNY regular prices only exist while an item is on offer.
- Fields: like BILLA, **plus `price.validityStart` / `price.validityEnd`** (ISO
  dates). `inPromotion` is always `false` here, so treat every item as an offer.
- The list already contains next week's offers (start 17.12.), so use
  `validityStart <= today <= validityEnd`; future offers could be shown as "ab Do".
- Names are flyer-style and combine products: "Coca-Cola Original*, Zero* od.
  Fanta*¹" covers 1 l bottles. Matching by name tokens still works ("coca",
  "cola", "zero"), but one PENNY entry can match several watch items.
- Some items (tags `IO`, `SO`) have no `standard`/`crossed` normal price, only
  a quantity condition (`promotionQuantity` 24, `promotionType` FROM).
- No GTIN.

### Consequences for the data model
- `offerValidUntil` is only filled for PENNY. For BILLA and SPAR the app shows no
  "bis ..." date; an offer counts as running while the daily scrape still sees it.
  `SeenOffer` must not depend on `validUntil` for these two stores: use
  (productId, offer price, first-seen date) instead.
- `gtin` stays optional and will be empty for all three stores, so matching across
  stores is by normalized name and size, as the spec already allows.
- Suggested request budget per day: BILLA about 25, SPAR offers about 52, PENNY 2,
  with about 1.5 s between requests (under 3 minutes in total). The full SPAR
  catalogue (about 1,361 requests, about 35 min) for `products.json` and the add
  flow: run it once a week, not daily. Decide in step 2.

## 2026-12-13: SPAR is fetched offers-only
- Decided by the owner: the scraper fetches only SPAR's current offers
  (`filter=inAngebot:true`, about 52 requests a day). No full SPAR catalogue,
  not even weekly.
- Effect: like PENNY, SPAR items appear in `products.json` only while they are on
  offer. The "Nicht in Aktion" section shows regular prices from BILLA only.
  In the add flow you can only pick a SPAR or PENNY item while it is on offer, so
  watch items should use auto-match (query tokens) to catch later SPAR/PENNY
  offers. Turn auto-match on by default.

## 2026-12-13: Normalizer rules (scraper/src/normalize.ts)
- **Canonical units:** `quantity`/`unit` use only `l`, `kg`, `stk` ("500 g" → 0.5 kg,
  "330 ML" → 0.33 l). That makes "1,5l" == "1.5 l" == "1500ml" a plain comparison.
  The app shows small values as ml/g again. `ml` and `g` stay in the `Unit` type
  but the scraper never writes them.
- **Multipacks are multiplied out:** "6x0,5l" → 3 l. The pack size is not kept.
- **Names:** kept as the store writes them, except footnote markers (`*`, `¹`,
  `²`) and double spaces are removed (PENNY: "Zero* od. Fanta*¹").
- **offerText:** the store's own text first (BILLA "ab 2 Packungen", SPAR
  "12 + 12 GRATIS - ab 24 Stk. je"). BILLA/PENNY prefix the store's percentage
  ("-25% ab 2 Packungen"). If there is no text, it is computed from price and
  regularPrice ("-30%"). PENNY app-coupon offers get ", mit PENNY App" added.
- **price** is what you pay per item under the offer condition (e.g. when buying
  2). **regularPrice** is only written for offers, and only if higher than price.
- **SPAR coupon-only items:** `inAngebot` items with no lower price and no badge
  text (coupon only in the SPAR app) are written with `onOffer: false`.
- **PENNY dates** are compared with today's date in Europe/Vienna, because the
  GitHub runner uses UTC.
- **A failed store** is listed as failed in `meta.json` and has no products that
  day; we don't carry yesterday's data forward. 0 products counts as a failure.
  The run only exits with an error if every store fails.
- **products.json** has one product per line, which keeps git diffs small.

## 2026-12-13: Price history and daily automation
- **`data/history.json` is the source of truth** for history: `{ id: { lastSeen,
  points } }`. It is kept separately because SPAR/PENNY items vanish from
  `products.json` when their offer ends (and any store can fail for a day),
  and their history must survive that.
- **Change points only:** a point is added when the price differs from the last
  one, not every day. This keeps the file small (~1.3 MB for 14k products) and
  is enough for a step chart. Running twice on the same day overwrites that
  day's point.
- **90-day window:** points older than 90 days are dropped. The last older
  point is kept with its date moved to the window start (that was still the
  price then). Products not seen for 90 days are removed.
- `products.json` has `history` on each product (for the detail screen).
  `offers.json` has no history, so the daily download stays small.
- **Known limit:** SPAR/PENNY history only covers days on offer. A product
  that comes back at the same price shows no gap. Revisit in phase 4 if the
  chart looks misleading.
- **If every store fails,** nothing is written and the job fails (so yesterday's
  data stays). If some fail, the data is written and `meta.json` shows which
  ones.
- **Workflow:** `.github/workflows/scrape.yml`, daily 05:00 UTC plus a manual
  "Run workflow" button. It runs the unit tests first, so a broken normalizer
  never overwrites good data, then commits `/data` as github-actions[bot].
- **Hosting:** the app reads raw.githubusercontent.com URLs from the public repo
  (no setup, no token in the APK). A private repo would need a token in the
  app, so the repo must be public. GitHub Pages is the alternative.
- **Untested until the first Actions run:** whether the stores answer GitHub's
  US datacenter IPs. Locally (Austria) all three work. If one blocks, meta.json
  will say so.

## 2026-12-13: SPAR is fetched by the app, not by GitHub Actions
- First Actions run: BILLA and PENNY ok, SPAR failed with HTTP 403 and a
  Cloudflare block page. The same request works from a home connection in
  Austria, so SPAR blocks datacenter IPs. We don't try to get around that
  (no proxies).
- Decided by the owner: the Android app fetches SPAR offers itself from the
  phone (a normal Austrian connection), during its daily WorkManager job.
  About 52 requests of 32 hits, with the same 1.5 s pause between requests
  (about 80 s in the background).
- The daily scraper (`SCRAPED_STORES`) only runs BILLA and PENNY; `meta.json`
  only lists those two. `scraper/src/stores/spar.ts` and its tests stay as the
  reference for the Kotlin port (same URL, filter, field mapping, offer rules).
  `npm run scrape -- spar` still works locally for checking the API.
- SPAR entries in `history.json` from 2026-12-13 expire after 90 days. SPAR
  price history, if wanted, has to be kept by the app (phase 4).
- Not yet verified: that SPAR also answers mobile-network IPs (carrier NAT).
  Test on the phone early in phase 3.
