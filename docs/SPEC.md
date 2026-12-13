# Product spec

## Goal
"Show me when Coca-Cola Zero (or anything on my list) is on Aktion, and where."

## Users
- **Main user**: German only, not technical. Wants to open the app, see what's on
  offer today from their list and nothing else.
- **Owner**: sets the app up, adds products, may prefer English.

## Screens (max 3 + settings)
1. **Aktionen / Deals (home)**
   - List of watchlist items that are on offer right now, best discount first.
   - Each card: product name, store logo/name, offer price, normal price
     struck through, discount in % (big), "bis Sa, 19.12.".
   - Below: "Nicht in Aktion" / "Not on offer" section, collapsed, showing the
     cheapest current regular price per item.
   - Pull to refresh. Shows "Zuletzt aktualisiert: heute 07:00".
2. **Meine Liste / My list**
   - Watchlist items. Big "+ Produkt hinzufügen" button.
   - Add flow: type a search ("cola zero") → results from products.json grouped
     by store → tick the ones that count (e.g. 1,5l and 0,5l) → save.
   - Swipe or long-press to delete (with undo).
3. **Produkt / Product detail**
   - Current price per store, side by side.
   - Simple price history chart (last 90 days) if data exists.
4. **Einstellungen / Settings**
   - Language: System / Deutsch / English.
   - Stores to include (checkboxes: BILLA, SPAR, PENNY).
   - Notifications on/off, time of day (default 08:00).
   - Text size hint ("Use your phone's font size setting").

## Notifications
- Once a day after the data refresh, one notification per *new* offer
  (not repeated daily for the same offer).
- Example DE: "Coca-Cola Zero −30 % bei BILLA – € 1,39 statt € 1,99, bis Sa."
- Example EN: "Coca-Cola Zero −30% at BILLA – €1.39 instead of €1.99, until Sat."
- Tap opens the product detail.
- If several offers: one summary notification ("3 Produkte deiner Liste sind in Aktion").

## Data model

### Scraper output: `data/products.json`
```ts
type Product = {
  id: string;          // `${store}:${storeProductId}`
  store: StoreId;      // "billa" | "spar" | "penny" (only these three)
  name: string;        // as written by the store
  brand?: string;
  quantity?: number;   // e.g. 1.5
  unit?: "l" | "kg" | "stk" | "ml" | "g";
  gtin?: string;       // EAN if available, used to match across stores
  price: number;       // current price in EUR
  regularPrice?: number;
  onOffer: boolean;
  offerText?: string;  // e.g. "-25%", "1+1 gratis", "ab 2 Stk."
  offerValidUntil?: string; // ISO date
  url?: string;
  imageUrl?: string;
  history?: { date: string; price: number }[]; // last 90 days, trimmed
};
```
**SPAR is not in these files.** SPAR blocks GitHub's servers, so the app
fetches SPAR offers itself on the phone (same API and mapping as
`scraper/src/stores/spar.ts`) and merges them with the downloaded JSON.

`data/offers.json` = only products with `onOffer: true` (smaller file for the
daily app check). Add a `meta.json` with `generatedAt` and per-store status
(ok / failed + item count) so the app can show if a store is missing today.

### App (Room)
- `WatchItem(id, label, query, matchedProductIds: List<String>, createdAt)`
- `SeenOffer(productId, validUntil)`: so notifications fire once per offer.
- Cached copy of the last offers.json.

## Matching
- A watch item is a user label plus a set of matched product IDs, picked in the
  add flow. Optionally also "auto-match": new products whose normalized name
  contains all query tokens (e.g. "coca", "cola", "zero") are included too.
- Normalization: lowercase, strip accents/umlauts to ascii for matching,
  "1,5l" == "1.5 l" == "1500ml".
- Use GTIN to group the same product across stores when available.

## Non-goals (for now)
- No accounts, no cloud sync, no Play Store, no shopping list, no store maps.

## Phase plan
1. Scraper for Billa, Spar and Penny → JSON in repo, daily GitHub Action.
2. Android app: home + list + add flow + DE/EN, reading the JSON.
3. Daily WorkManager refresh + notifications.
4. Product detail + price history.
5. Polish for the main user: big text check, German copy review, signed release APK.

Stores are fixed at Billa, Spar and Penny. No other chains are planned.
