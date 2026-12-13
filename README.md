# 🛒 Aktionen-App

**Is Coca-Cola Zero on Aktion this week, and where?**

[![Daily scrape](https://github.com/gfhhgfhj/aktionen-app/actions/workflows/scrape.yml/badge.svg)](https://github.com/gfhhgfhj/aktionen-app/actions/workflows/scrape.yml)

A small, private Android app for a family in Austria. You keep a list of the
products you actually buy, and the app tells you when one of them is on offer
at **BILLA**, **SPAR** or **PENNY**: the price, the discount, and how long it runs.
No account, no ads, no server: just a phone and some JSON.

> „Coca-Cola Zero −33 % bei BILLA – € 1,39 statt € 2,09“

Built for someone who speaks German, doesn't like apps, and shouldn't have to
read a flyer to find the one thing on her list. So: big text, few buttons,
German first (English too).

## How it works

```
  ┌───────────────────────┐   daily 05:00 UTC    ┌──────────────────────┐
  │  GitHub Actions       │ ───────────────────▶ │  /data/*.json        │
  │  scraper (Node + TS)  │   commit             │  (raw.githubuser…)   │
  │  BILLA · PENNY        │                      └──────────┬───────────┘
  └───────────────────────┘                                 │ download once a day
                                                            ▼
                                               ┌──────────────────────────┐
                              SPAR offers ───▶ │  Android app (Kotlin)    │
                              (fetched on the  │  watchlist → local       │
                               phone itself)   │  notifications           │
                                               └──────────────────────────┘
```

- **Scraper** (`/scraper`): fetches prices and promotion flags once a day,
  normalizes them (`"6x0,5l"` → 3 l), keeps 90 days of price history and
  commits the result to `/data`.
- **Data** (`/data`): plain JSON, served for free straight from this repo.
- **App** (`/android`): Kotlin + Jetpack Compose. Compares the offers with your
  watchlist and sends a local notification for each *new* offer. SPAR blocks
  cloud servers, so the app fetches SPAR's offers itself.

## The data

| File | What's in it |
|---|---|
| [`offers.json`](data/offers.json) | Everything on offer today (what the app downloads daily) |
| [`products.json`](data/products.json) | All products with current price and 90-day history |
| [`meta.json`](data/meta.json) | When it ran and whether each store worked |
| [`history.json`](data/history.json) | Price change points, the history's source of truth |

One offer looks like this:

```json
{
  "id": "penny:78-365291",
  "store": "penny",
  "name": "Coca-Cola Original, Zero od. Fanta",
  "quantity": 1, "unit": "l",
  "price": 1.69, "regularPrice": 2.09,
  "onOffer": true, "offerText": "-19%",
  "offerValidUntil": "2026-12-16"
}
```

Use it via `https://raw.githubusercontent.com/gfhhgfhj/aktionen-app/main/data/offers.json`.

| Store | Coverage | Offer end date |
|---|---|---|
| BILLA (incl. BILLA PLUS) | full online range, ~12,000 products | – |
| PENNY | weekly offers | ✅ |
| SPAR (incl. EUROSPAR, INTERSPAR) | current offers, fetched by the app | – |

## Run the scraper yourself

```bash
cd scraper
npm ci
npm test               # normalizer + mapper tests (vitest)
npm run scrape         # BILLA + PENNY → ../data
npm run scrape -- spar # check one store, writes nothing
```

Needs Node.js 20+. A full run takes about 3 minutes, because requests go one at a
time with a pause in between.

## Status

- [x] Phase 1: Scraper, normalizer, daily GitHub Action, price history
- [ ] Phase 2: Android app: deals + watchlist, German & English
- [ ] Phase 3: Daily refresh + notifications (and SPAR on the phone)
- [ ] Phase 4: Product detail + price chart
- [ ] Phase 5: Big-text polish, signed APK

The thinking behind the non-obvious choices is in
[`docs/DECISIONS.md`](docs/DECISIONS.md); the product spec is in
[`docs/SPEC.md`](docs/SPEC.md).

## Good manners

- One run per day, sequential requests with pauses, a normal User-Agent.
- Only public product pages and the APIs the stores' own websites use. When a
  store blocks automated traffic (SPAR does for cloud servers), we respect that
  instead of working around it.
- Prices can be wrong or out of date. The price at the till is the one that counts.

## Credits & disclaimer

The store endpoints were first found by
[Heisse Preise](https://github.com/badlogic/heissepreise) by Mario Zechner. Thank you!

This is a private hobby project, **not affiliated with or endorsed by BILLA, SPAR
or PENNY**. All product names, prices and brands belong to their owners.
