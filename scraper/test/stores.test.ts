// Mapper tests with fixtures trimmed from real API responses (2026-12-13).
import { describe, expect, it } from "vitest";
import { mapBillaItem } from "../src/stores/billa.js";
import { isRunning, mapPennyItem } from "../src/stores/penny.js";
import type { ReweItem } from "../src/stores/rewe.js";
import { mapSparHit, type SparHit } from "../src/stores/spar.js";

describe("BILLA", () => {
  it("maps a multi-buy offer", () => {
    const item: ReweItem = {
      sku: "00-13851",
      name: "Rauch Happy Day Johannisbeernektar",
      brand: { name: "Rauch" },
      amount: "1",
      volumeLabelKey: "lt",
      volumeLabelShort: "liter",
      inPromotion: true,
      slug: "rauch-happy-day-johannisbeernektar-0013851",
      images: ["https://images.example/00-13851.jpg"],
      price: {
        crossed: 252,
        discountPercentage: -25,
        regular: { value: 189, promotionText: "ab 2 Packungen", promotionType: "FROM", promotionQuantity: 2, tags: ["pt-multi"] },
        standard: { value: 299 },
      },
    };
    expect(mapBillaItem(item)).toEqual({
      id: "billa:00-13851",
      store: "billa",
      name: "Rauch Happy Day Johannisbeernektar",
      brand: "Rauch",
      quantity: 1,
      unit: "l",
      price: 1.89,
      regularPrice: 2.99,
      onOffer: true,
      offerText: "-25% ab 2 Packungen",
      url: "https://shop.billa.at/produkte/rauch-happy-day-johannisbeernektar-0013851",
      imageUrl: "https://images.example/00-13851.jpg",
    });
  });

  it("maps a regular product in grams", () => {
    const p = mapBillaItem({
      sku: "00-1",
      name: "Hutesa Oliven Grün ohne Kern",
      amount: "140",
      volumeLabelKey: "gr",
      inPromotion: false,
      price: { regular: { value: 149 } },
    });
    expect(p).toMatchObject({ price: 1.49, onOffer: false, quantity: 0.14, unit: "kg" });
    expect(p?.regularPrice).toBeUndefined();
  });

  it("skips items without a price", () => {
    expect(mapBillaItem({ sku: "00-2", name: "X", price: { regular: {} } })).toBeUndefined();
  });
});

describe("PENNY", () => {
  const cola: ReweItem = {
    sku: "78-365291",
    name: "Coca-Cola Original*, Zero* od. Fanta*¹",
    amount: "1",
    volumeLabelKey: "lt",
    descriptionShort: "",
    inPromotion: false,
    slug: "coca-cola-78365291",
    price: {
      crossed: 209,
      discountPercentage: -19,
      regular: { value: 169, tags: ["pt-aktion"] },
      standard: { value: 209 },
      validityStart: "2026-12-10",
      validityEnd: "2026-12-16",
    },
  };

  it("maps a running offer with its end date", () => {
    expect(mapPennyItem(cola, "2026-12-13")).toMatchObject({
      id: "penny:78-365291",
      name: "Coca-Cola Original, Zero od. Fanta",
      price: 1.69,
      regularPrice: 2.09,
      onOffer: true,
      offerText: "-19%",
      offerValidUntil: "2026-12-16",
      quantity: 1,
      unit: "l",
    });
  });

  it("skips offers that are over and marks those that start later", () => {
    expect(isRunning(cola, "2026-12-09")).toBe(false);
    expect(isRunning(cola, "2026-12-10")).toBe(true);
    expect(isRunning(cola, "2026-12-16")).toBe(true);
    expect(isRunning(cola, "2026-12-17")).toBe(false);
    expect(mapPennyItem(cola, "2026-12-17")).toBeUndefined();
    expect(mapPennyItem(cola, "2026-12-09")?.offerValidFrom).toBe("2026-12-10");
    expect(mapPennyItem(cola, "2026-12-10")).not.toHaveProperty("offerValidFrom");
  });

  it("describes quantity offers without a normal price", () => {
    const p = mapPennyItem(
      {
        sku: "78-538915",
        name: "Coca-Cola Original, Zero od. Fanta",
        amount: "0.33",
        volumeLabelKey: "lt",
        price: {
          regular: { value: 66, promotionQuantity: 24, promotionType: "FROM", tags: ["SO"] },
          validityStart: "2026-12-10",
          validityEnd: "2026-12-23",
        },
      },
      "2026-12-13",
    );
    expect(p).toMatchObject({ price: 0.66, offerText: "ab 24 Stk.", quantity: 0.33, unit: "l" });
    expect(p?.regularPrice).toBeUndefined();
  });

  it("marks app-coupon offers", () => {
    const p = mapPennyItem(
      { ...cola, descriptionShort: "Den Gutschein zu diesem Angebot findest du exklusiv in der PENNY App." },
      "2026-12-13",
    );
    expect(p?.offerText).toBe("-19%, mit PENNY App");
  });
});

describe("SPAR", () => {
  const hit = (name1: string, name2: string | undefined, name3: string, geo: object): SparHit => ({
    masterValues: {
      productId: "2020005443426",
      name1,
      ...(name2 !== undefined ? { name2 } : {}),
      name3,
      slug: "coca-cola-zero-p2020005443426",
      productImage_assetUrl: "https://cdn1.interspar.at/x/2020005443426/HB_{size}px.{ext}",
      geoInformation: [{ market: "8999", geoValues: geo }],
    },
  });

  it("maps a multi-buy offer (Coca-Cola Zero)", () => {
    const p = mapSparHit(
      hit("Coca-Cola zero  0,33l Dose", undefined, "330 ML", {
        calculatedPrice: 0.69,
        basePrice: 1.39,
        stattPrice: 1.39,
        inAngebot: true,
        promotionBadgeText: "12 + 12 GRATIS - ab 24 Stk. je",
      }),
    );
    expect(p).toEqual({
      id: "spar:2020005443426",
      store: "spar",
      name: "Coca-Cola zero 0,33l Dose",
      quantity: 0.33,
      unit: "l",
      price: 0.69,
      regularPrice: 1.39,
      onOffer: true,
      offerText: "12 + 12 GRATIS - ab 24 Stk. je",
      url: "https://www.spar.at/produktwelt/coca-cola-zero-p2020005443426",
      imageUrl: "https://cdn1.interspar.at/x/2020005443426/HB_500px.jpg",
    });
  });

  it("uses name1 as brand when name2 exists, and computes the discount", () => {
    const p = mapSparHit(
      hit("SPAR ASIA", "Garnelenspieße natur 2 Stück", "180 G", {
        calculatedPrice: 4.87,
        basePrice: 6.49,
        stattPrice: 6.49,
        inAngebot: true,
        promotionBadgeText: null,
      }),
    );
    expect(p).toMatchObject({
      name: "SPAR ASIA Garnelenspieße natur 2 Stück",
      brand: "SPAR ASIA",
      quantity: 0.18,
      unit: "kg",
      offerText: "-25%",
    });
  });

  it("does not count app-coupon items without a price change as offers", () => {
    const p = mapSparHit(
      hit("SPAR", "Soda Zitron", "330 ML", { calculatedPrice: 0.89, basePrice: 0.89, stattPrice: null, inAngebot: true }),
    );
    expect(p?.onOffer).toBe(false);
  });
});
