# Prompts to paste into Claude Code, in order

Paste one at a time. Wait until each step runs before starting the next.
If something breaks, just tell Claude Code what you see ("build fails with …").

---

## 0. Kickoff
```
Read CLAUDE.md and docs/SPEC.md. Then give me a short plan for phase 1
(scraper for Billa, Spar and Penny) and set up the repo structure: /scraper (Node +
TypeScript + vitest), /data, /android (empty for now), docs/DECISIONS.md,
.gitignore. Don't write the store fetchers yet.
```

## 1. Research the data sources
```
Look at the Heisse Preise project (github.com/badlogic/heissepreise, or a fork
like github.com/zickb/heissepreise). Find how it fetches Billa, Spar and
Penny products, prices and promotion info. Test those requests live right now and
tell me which ones still work, what fields we get (promo flag, regular price,
valid-until date, GTIN?) and any limits. Write findings to docs/DECISIONS.md.
```

## 2. Build the scraper
```
Implement scraper/src/stores/billa.ts, spar.ts and penny.ts plus a shared normalizer
that outputs the Product type from docs/SPEC.md. Write data/products.json,
data/offers.json and data/meta.json. Add unit tests for the normalizers
(quantity/unit parsing like "1,5l", "6x0,5l", "500 g"). Run it once for real
and show me 5 example offers, including Coca-Cola Zero if it exists.
```

## 3. Daily automation
```
Add a GitHub Actions workflow that runs the scraper every day at 05:00 UTC,
keeps 90 days of price history per product, and commits the updated /data.
Tell me exactly how to enable GitHub Pages (or which raw URL to use) so the
app can download the JSON.
```

## 4. Android app skeleton
```
Create the Android app in /android: Kotlin, Jetpack Compose, Material 3,
minSdk 26, MVVM, Room, kotlinx.serialization. Bottom navigation with
"Aktionen" and "Meine Liste" plus a settings icon. Set up strings.xml in
English (default) and values-de German from the start; no hard-coded text.
Add per-app language switching (System / Deutsch / English). Make it build
with ./gradlew assembleDebug.
```

## 5. Watchlist + deals screen
```
Implement the "Meine Liste" add flow (search products.json, pick matching
products grouped by store, save as a WatchItem) and the "Aktionen" home
screen exactly as described in docs/SPEC.md. Large text, 48dp touch targets,
prices formatted with the locale. Use the real data URL from step 3.
```

## 6. Notifications
```
Add a daily WorkManager job (default 08:00, configurable in settings) that
downloads offers.json, finds new offers for watch items, and posts local
notifications in the app's current language, once per offer. Handle the
Android 13+ notification permission with a friendly explanation screen in
both languages. Tapping opens the product detail.
```

## 7. Product detail + history
```
Add the product detail screen: current price per store side by side and a
simple 90-day price chart. Keep it readable on a small phone with large fonts.
```

## 8. Make it easy for non-technical users
```
Review the whole app for the main user, who only speaks German and is not
technical: check every German string for natural Austrian wording, test with
the largest system font size, remove anything confusing. Then build a signed
release APK and tell me how to install it on their phone.
```
