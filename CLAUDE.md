# Aktionen-App: Austrian grocery discount tracker

## What this is
A private Android app for a family in Austria. You keep a watchlist of products
(e.g. "Coca-Cola Zero 1,5l") and the app tells you when an item is on offer
(Aktion) at an Austrian grocery chain: which chain, the price, the discount and
how long the offer runs.

The main user is the owner's mother, who **only speaks German** and is not
technical. Everything must be simple, large and readable.

Full product spec: `docs/SPEC.md`. Build order: `docs/PROMPTS.md`.

## Architecture (keep it this simple)
```
/scraper   Node.js + TypeScript. Runs daily via GitHub Actions (cron).
           Fetches prices + promo flags from BILLA and PENNY, normalizes them,
           writes /data/offers.json and /data/products.json, commits them.
/data      Generated JSON, served free via GitHub Pages or raw.githubusercontent.
/android   Kotlin + Jetpack Compose app. Downloads the JSON once a day
           (WorkManager), compares it against the local watchlist (Room),
           and posts LOCAL notifications. No Firebase, no server, no login.
           Also fetches SPAR offers itself (SPAR blocks GitHub's servers),
           porting scraper/src/stores/spar.ts to Kotlin.
```
There is no paid backend. Distribution is a sideloaded APK (no Play Store).

## Data sources
- **Only three stores: BILLA (incl. BILLA PLUS), SPAR (incl. EUROSPAR,
  INTERSPAR) and PENNY.** The family doesn't shop anywhere else, so do not
  add other chains.
- No official APIs exist. The chains' websites expose prices and promotion
  flags through their web frontends.
- The open-source project **Heisse Preise** by Mario Zechner already scrapes
  Austrian chains daily, including Billa, Spar and Penny. Study it first and
  reuse its approach for the three fetchers (original repo:
  github.com/badlogic/heissepreise; forks such as github.com/zickb/heissepreise
  exist). Check that each fetcher still works before relying on it.
- If Penny's online data turns out to lack promo info, look at Penny's weekly
  offers page/flyer as a fallback, but don't let it block Billa and Spar.
- Be polite: one run per day, sequential requests with delays, a normal
  User-Agent, no hammering.

## Conventions
- **i18n is mandatory.** No hard-coded UI text. All strings live in
  `res/values/strings.xml` (English, default) and `res/values-de/strings.xml`
  (German, Austrian wording: "Aktion", "Flugblatt", "Paradeiser" style is fine
  but keep product names as the stores write them). The app follows the phone
  language, with a manual override in Settings (per-app language API).
- Prices: euros, Austrian format in German UI ("€ 1,29"), English UI may use
  "€1.29". Use `NumberFormat` with locale; never format by hand.
- Dates: offer validity like "bis Sa, 19.12." / "until Sat, 19 Dec".
- Accessibility: min 18sp body text, 48dp+ touch targets, high contrast,
  supports system font scaling. Max 3 main screens.
- Kotlin: Compose + Material 3, MVVM, Room, WorkManager, Ktor or Retrofit +
  kotlinx.serialization. minSdk 26.
- Scraper: TypeScript strict, one file per store in `scraper/src/stores/`, a
  shared `Offer` type, unit tests for the normalizers (vitest).
- Keep a short `docs/DECISIONS.md` log of non-obvious choices.

## Workflow
- Work in small steps; after each step, make it run (scraper: `npm test` and
  one real fetch; app: `./gradlew assembleDebug`).
- If a store's endpoint fails or has changed, say so plainly and move on to the
  next store rather than inventing data.
- Never commit secrets. None should be needed.
