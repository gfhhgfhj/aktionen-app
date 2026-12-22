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

## 2026-12-13: Android app skeleton
- **Toolchain:** AGP 9.5.3 with built-in Kotlin (Kotlin 2.5.0 pinned in the root
  build file), Gradle 9.9.4 (wrapper jar checked against Gradle's published
  SHA-256, distribution pinned by `distributionSha256Sum`), compileSdk/targetSdk
  37, minSdk 26, Java 17 bytecode. Builds with the JDK bundled with Android Studio.
- **Libraries:** Compose BOM 2026.09.00 (Compose 1.12.1) + Material 3, Navigation Compose with
  type-safe `@Serializable` routes, Room 2.8 (KSP, schemas exported to
  `android/app/schemas/` and committed for later migrations), kotlinx.serialization
  for the JSON models and Room's list converter. No Hilt: one small
  `AppContainer` built in `AktionenApp` does the dependency injection.
- **Per-app language:** AppCompat's `AppCompatDelegate.setApplicationLocales`
  (so `MainActivity` is an `AppCompatActivity`, with an AppCompat window theme).
  On Android 13+ it's stored by the system, which also shows the app in
  "App languages". Below 13, `AppLocalesMetadataHolderService` with
  `autoStoreLocales` stores it. There is no preference of our own.
  `generateLocaleConfig` builds the locale list from `values` (en) and
  `values-de`.
- **Readable by default:** fixed high-contrast colors (red = Aktion), no dynamic
  wallpaper colors; typography raised so body text is 18sp and buttons 18sp
  (first 20sp, lowered after testing: search results did not fit with the keyboard open);
  all in sp, so the phone's font size setting scales it further. Touch targets
  ≥ 64dp for the main actions.
- **German copy** uses "du" (like the Austrian chains' own apps). Settings say
  "Wie am Handy" instead of "System", which is clearer for non-technical users.
- **Room entities:** `WatchItem` gets `autoMatch` (default on, see the SPAR
  offers-only decision). `SeenOffer` is keyed by (productId, price) because BILLA
  and SPAR have no end dates.
- **App id** `at.aktionen.app` (sideloaded only, never published). Changed in
  1.5.0, see below.
- **Compose was pinned to 1.12.1** (BOM 2026.09.00) until the redesign (see below): Compose 1.13 requires
  compileSdk 37.1 (`minCompileMinorSdk=1` in its AAR metadata), and only the
  android-37.0 platform is installed. To upgrade, install "Android 37.1" (or newer)
  in Android Studio's SDK Manager, then raise `composeBom` and set the minor
  compileSdk.

## 2026-12-13: Watchlist add flow and home screen
- **The app downloads `products.json` + `meta.json`** (not `offers.json`): the
  add flow searches the whole range and "Nicht in Aktion" needs BILLA's regular
  prices. It's cached in `filesDir/data`, re-checked when older than 3 hours or
  on pull-to-refresh, with ETags so an unchanged 5 MB file costs one 304
  request. Plain `HttpURLConnection`, no HTTP library. `offers.json` is for the
  daily background check (step 6).
- **SPAR is not in the app yet.** Fetching SPAR on the phone comes with the
  WorkManager job (step 6). Until then the add flow shows BILLA and PENNY only.
- **Matching** (`data/match/Matching.kt`, unit tested): lowercase, accents
  stripped (ä→a, ß→ss), punctuation to spaces; every query word must occur in
  brand + name (substring, so "milch" finds "Vollmilch"; also checked without
  spaces, so "cocacola" works). A size in the query ("1,5l", "1500ml") must
  equal the product's size; the quantity parser is a port of the scraper's.
- **Saving a search:** ticked products always count. If some are ticked, the
  shown but unticked results are stored as `excludedProductIds` (Room v2,
  auto-migration) so other sizes don't creep in. Auto-match stays on, so new
  products that fit the words (next week's PENNY/SPAR offers) count. If nothing
  is ticked, every match counts.
- **Delete** is a trash button on each row with "Rückgängig" in a snackbar,
  instead of swipe/long-press: visible and easy to hit for non-technical users.
- **Home cards** are one per offer product (deduplicated across watch items),
  best percentage first; offers without a percentage ("1+1 gratis") last. The
  store's condition text is shown without its leading "-25%". PENNY offers past
  their end date are hidden even if the cached file is old. "Zuletzt
  aktualisiert" uses `meta.generatedAt` (when the data was scraped).
- **Formatting:** German UI uses de-AT ("€ 1,29", "Sa, 19.12."), English uses
  en-GB ("€1.29", "Sat, 19 Dec"), via `NumberFormat`/`java.time`.
- No product images yet (would need an image library); store badges in the
  chains' colors instead.
- **Add screen while typing:** the Save button hides while the keyboard is open,
  and the search box uses a placeholder instead of a floating label, so the
  results get the room.

## 2026-12-13: Daily job, notifications, SPAR on the phone
- **SPAR works from the phone** (home Wi-Fi in Austria): 52 pages, 1,664 items,
  about 90 s. Fetched at most every 12 h when the app opens, every hour at
  most on pull-to-refresh, and by the daily job. Kept in `files/data/spar.json`;
  dropped from the screens after 3 days without a successful fetch. The very
  first try on the phone failed without a logged reason; the fetcher now
  decodes item by item (one odd item can't break a run) and logs the error.
  Still untested: mobile data (carrier NAT).
- **The daily job downloads products.json, not offers.json** (the prompt said
  offers.json): GitHub serves it gzipped (~0.7 MB), and one data source keeps
  the home screen and the notifications in agreement.
- **WorkManager:** one unique periodic job, every 24 h, first run at the next
  chosen full hour (default 08:00; choices 07, 08, 09, 12, 17, 19 in Settings),
  needs a network connection. Android may start it later, never earlier.
  Turning messages off cancels it; changing the time reschedules it.
- **Once per offer:** `SeenOffer` (product + price). Nothing is marked seen
  while notifications are blocked, so the first allowed run tells about the
  current offers. Seen entries are kept 60 days.
- **One new offer → one notification with details; several → one summary**
  ("3 Produkte deiner Liste sind in Aktion", inbox style, up to 6 lines).
  Tapping opens the app on "Aktionen" (no product detail screen yet; step 7).
- **Permission (Android 13+):** a card on "Aktionen" explains first, then
  Android's dialog. "Nein, danke" turns messages off and hides the card for
  good; Settings can turn them back on, and if the phone blocks them, Settings
  shows a button to the system's notification page.
- **Language in the background:** Android 13+ gives the job the per-app
  language. For older phones the app keeps its own copy of the choice
  (`AppSettings.languageTag`), because AppCompat only knows it once an
  activity runs.

## 2026-12-13: Watch exactly the ticked products (replaces auto-match)
- **Decided by the owner:** a list item watches only the products ticked in
  the add flow, e.g. BILLA's Coca-Cola Zero 1,5 l, and nothing else. Auto-match
  had pulled in every SPAR Coca-Cola (SPAR wasn't loaded when the item was
  saved, so all of them counted as "new"). Save needs at least one tick.
  Room v3 migration turns auto-match off for every item that has ticks; the
  `autoMatch`/`excludedProductIds` columns stay for old items without ticks.
- **Trade-off:** SPAR and PENNY only publish products while they are on offer,
  so a SPAR/PENNY product can only be ticked while it is on offer. Their
  product ids stay the same, so a ticked one is recognised the next time it
  is on offer.
- **SPAR runs as WorkManager work** (`SparRefreshWorker`, unique, needs a
  network, retries twice after 10/20 min), not in the app's own coroutine:
  tested on the phone with the app sent to the background after 5 s; all 52
  pages came through. The very first failure was most likely the app being
  backgrounded mid-fetch.
- **Daily job and SPAR:** the job waits for BILLA/PENNY and SPAR before it
  notifies. If SPAR fails, BILLA/PENNY offers are notified and the job retries
  after 15, 30 and 60 min; those runs notify only the SPAR offers.
- **Settings:** messages are the first section. The switch shows the real
  state (on in the app and allowed by the phone); turning it on asks Android
  for permission, or opens the phone's notification settings if needed.

## 2026-12-13: SPAR's whole range in the add flow; PENNY stays offers-only
- SPAR's search API (`query=<words>` without the `inAngebot` filter) covers
  the full range (~43,500 products, with normal prices). The add screen asks
  it live, 600 ms after typing stops, at most 2 pages (64 hits), so any SPAR
  product can be ticked, on offer or not. A size in the search ("1,5l") is
  filtered on the phone, since SPAR's search ignores it.
- Ticked SPAR products are stored in `spar_picked.json` and shown as "not on
  offer" until the daily offers fetch finds the same id on offer.
- No full download of SPAR's range: 1,361 pages would be far from polite.
- PENNY: its API only lists the ~500 current offers and has no search, so
  PENNY products can only be ticked while on offer. Owner decided to leave
  PENNY like that.

## 2026-12-13: Product detail (step 7)
- The detail page is per list item (what the user thinks of as "a product"):
  every ticked product, grouped BILLA → SPAR → PENNY, cheapest marked. Opened
  from a deal card, a "not on offer" row, a list row, or a notification for
  a single offer (summary notifications still open the offers).
- Chart: a hand-drawn step line (Compose Canvas, no chart library) for one
  product at a time, chosen by tapping its row; one line per product would
  be unreadable on a small phone. Highest/lowest price on the left, first
  date and "Today" underneath, a spoken summary for TalkBack.
- Under 7 days of data and a single price, only a short "the chart fills up"
  text is shown instead of an empty chart.
- History: BILLA/PENNY from the scraper's history in products.json. SPAR has
  none there, so the phone records it (`spar_history.json`, change points,
  90 days, same rules as scraper/src/history.ts) at every SPAR fetch and
  when a SPAR product is ticked.
- Ticked PENNY products are now remembered like SPAR ones (`picked.json`),
  so they stay on the detail page with their last normal price when PENNY
  stops listing them.

## 2026-12-13: Upcoming offers via marktguru (flyers)
- BILLA's shop and SPAR's search have no offer dates and nothing about next
  week; BILLA's site only has its current flyer as PDF, SPAR's flyer page
  refuses automated requests. marktguru.at (flyer app) lists BILLA, SPAR and
  PENNY flyer offers with start/end dates, so the owner chose it.
- Not an official API: the app reads the website's public keys from its home
  page on every run (nothing stored in the repo) and calls the same search
  the website uses. If it breaks, flyer data is simply missing; nothing else
  depends on it.
- Runs on the phone (`FlyerRepository`, `FlyerRefreshWorker`), not in the
  scraper: only the brands of ticked products are searched (one request per
  brand, max 15, 1.5 s apart), so the list stays private. At most every 12 h,
  plus the daily job; zip code 1010 (Vienna).
- Matching (`FlyerMatcher`): same store chain (BILLA PLUS → BILLA, EUROSPAR/
  INTERSPAR/SPAR-Gourmet → SPAR), same brand, same size, and "div. Sorten" or
  one of the product's own words. A BILLA flyer link to the exact shop
  product counts directly. "div. Sorten" can flag a flavour not bought.
- Uses: "Bald in Aktion" section on Deals, end dates on BILLA/SPAR cards,
  and upcoming offers in the daily notification (once; same seen key as the
  later live offer, so it isn't announced twice).
- Lead time: PENNY's own data has next week's offers ~4 days early, but
  marktguru only gets a chain's flyer once the chain publishes it (BILLA/SPAR
  likely Tue/Wed for Thursday). On 13 Dec only Lidl's 16 Dec offers were
  already in. Not yet seen live for BILLA/SPAR.

## 2026-12-13: Step 8, release
- German copy reviewed: no technical hints (pull-to-refresh hint removed),
  every sentence with a subject, concrete help on errors ("WLAN oder mobile
  Daten"). Font sizes stay as settled earlier.
- Release signing key lives outside the repo in `~/aktionen-app-signing/`
  (keystore + `keystore.properties`); Gradle reads it from there or from
  `-PaktionenSigning=<path>`. Without it, release builds are unsigned. Losing
  the key means updates can't be installed over the app, so it must be
  backed up. Install steps: docs/INSTALL.md.
- No R8/minify: the APK is ~10 MB, and kotlinx.serialization + Room would
  need keep rules for little gain on a sideloaded family app.

## 2026-12-13: Redesign, price search

- **compileSdk 37.2** (platform installed via Android Studio): unlocks Compose
  BOM 2026.12.00, Material 3's expressive components (wavy `LoadingIndicator`)
  and Coil 3.7, which all need minor SDK 37.1+. targetSdk stays 37.
- **Look:** fixed warm palette (no wallpaper colors), tinted page with raised
  cards, large rounded corners, store colors as chips, green = savings,
  amber = ends soon. Light and dark designed separately (`ui/theme/Theme.kt`,
  `AppTheme.colors` for card/photo/nav colors Material has no slot for).
  Body text stays at the settled 18sp; prices and photos were sized down
  after the owner found the first version too big.
- **Product photos** via Coil (disk cache), from the `imageUrl` the data
  already had. Photos sit on a white tile, also in dark mode, because store
  photos have white backgrounds.
- **Navigation:** floating pill with three labelled tabs: Aktionen, Preise,
  Meine Liste. Settings is a gear button in the top bar (max 3 main screens).
- **Price search tab ("Preise"):** look up any product's price without list
  setup. Shares `ProductSearch` with "Produkt hinzufügen" (BILLA/PENNY from
  the daily data, SPAR's whole range live). Shows price per l/kg/piece; a
  product opens a sheet with "Auf meine Liste", which watches exactly that
  product.
- **Flyer refresh fix:** the saved flyer offers remember which brands they
  were searched for; a new brand on the list makes them stale at once (before,
  a run with an empty list blocked new brands for 12 h, so BILLA end dates
  were missing). Saving a list item also starts a refresh.
- **No guessed end dates:** BILLA offers that are not in the flyer (e.g.
  "Bei 3 Flaschen je") show no end date rather than an assumed one.
- **App icon and start screen.** The icon is a white price tag with a red "%"
  on a red gradient, with a one-color version for Android's themed icons. The
  start screen uses the app's own page color in light and dark mode, so there
  is no white or black flash while the app opens.

## 2026-12-18: Afternoon retry of the daily scrape

- On 18 Dec BILLA and PENNY answered "403 Forbidden" to the GitHub server the
  morning run landed on; the same requests worked from home and on a re-run.
  The block is per server and temporary, so moving the fetch into the app
  (as for SPAR) isn't needed yet.
- A second scheduled run at 13:17 UTC scrapes only if today's data is
  missing or a store failed (`scraper/src/retry.ts`). It keeps its result
  only if every store that worked in the morning worked again, so a retry
  can't make the data worse. Can be tried by hand: "Run workflow" with
  "retry" ticked.
- If the block lasts for days, fetch BILLA and PENNY in the app like SPAR.

## 2026-12-18: Flyer-only offers

- BILLA runs flyer offers its online shop doesn't show (Cola 1,5 l "div.
  Sorten" -50 %, 17.–24.12.: the shop API said 2,49 with `inPromotion:
  false`). The app already had the flyer (marktguru) but used running flyer
  offers only for end dates, so these vanished on their first day.
- Now a product that isn't on offer online but is cheaper in a running flyer
  offer takes the flyer price and end date (`Product.withFlyerPrice`), on
  every screen and in the notification. Flyers are only searched for the
  brands on the list, so the Prices tab shows flyer prices only for those.

## 2026-12-22: PENNY products beyond today's offers, new look (1.3.0)

- PENNY only publishes offers, but its list already contains the next ones.
  They go into a separate file, `penny.json` (`upcoming`), because app versions
  up to 1.2.0 would show them as running if they were in `products.json`.
- `penny.json` also keeps every PENNY product as it was last on offer
  (`known`, 180 days; seeded from the git history since 2026-12-13). The app
  shows those as "zuletzt" and never treats that price as today's price.
- PENNY's item numbers change with almost every offer, so a ticked product is
  recognised by brand + name + size (`productKey`, in known.ts and
  ProductKey.kt; keep both the same). If PENNY changes the wording, the tick
  is not recognised.
- Look: red header, best offer as a price tag, store name on the photo tile
  instead of a badge. Fonts: Sofia Sans and Sofia Sans Extra Condensed (OFL,
  licence in `assets/licenses`), bundled as variable fonts.
- The bin button on "Meine Liste" is gone; for people who can't swipe, the
  product page has a delete button (with a question first).
- Swipe state is not saved per list item: that made an undone delete delete
  the item again.
- 1.3.1: header and bottom bar belong to each page (`MainPage`, `SubPage`), not
  to one shared frame, so page transitions move everything as one piece.

## 2026-12-22: Updates in the app, editing, value per litre (1.4.0)

- **Updates:** the app reads GitHub's "latest release" (at most every 6 hours),
  downloads the attached APK and opens Android's installer. Needs
  `REQUEST_INSTALL_PACKAGES`; Android still asks every time and only accepts
  our signing key. The file must match the size and SHA-256 GitHub reports.
  So a release must be marked latest, be tagged `vX.Y.Z` and have the APK
  attached; the card shows the first three points of the release text, which
  must keep its **Deutsch** / **English** headings.
- **1.4.1:** the APK goes to Android through a `PackageInstaller` session
  (`InstallReceiver` gets the result) with
  `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, so Android 12+ usually doesn't ask.
  Tried on the owner's phone: no window at all. Android may still ask, and
  always does before Android 12. The card shows only the bold heading of each
  point, so start the important points of a release text with one.
- **Repeated offers:** `seen_offers` now stores when an offer was last seen
  (column still named `firstSeen`, so no migration). Not seen for more than 4
  days = a new offer. That is longer than a few failed fetches and shorter
  than the week between two flyers.
- **Cheapest:** per litre/kilo/piece if the sizes differ and all are known,
  else the plain price.
- **Price curve:** flyer offers are kept for 90 days (`flyer_history.json`) and
  lower the curve on their days. It starts with the flyers known at the
  update; older ones can't be recovered.
- **Editing** changes the same list item; ticked products the data doesn't
  list right now stay ticked.

## 2026-12-22: New app id for Google's developer verification (1.5.0)

- Google rolls out developer verification worldwide from January 2027, also
  for sideloaded apps. The app is registered in a free "limited distribution"
  account (Android Developer Console): no fee, no ID, up to 50 phones, and
  each phone must be authorized once in the console.
- Such accounts only accept ids never seen on Android, so `at.aktionen.app`
  was refused. The app id is now `at.aktionen.familie`, registered with our
  signing key. The Kotlin package and namespace stay `at.aktionen.app`.
- Android treats it as a different app: older installs can't update to it and
  the list doesn't carry over. Neither the id nor the key may change again.
