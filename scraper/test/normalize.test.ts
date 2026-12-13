import { describe, expect, it } from "vitest";
import {
  cleanName,
  discountText,
  makeProduct,
  parseQuantity,
  toCanonical,
  viennaToday,
} from "../src/normalize.js";

describe("parseQuantity", () => {
  it.each([
    ["1,5l", 1.5, "l"],
    ["1.5 l", 1.5, "l"],
    ["1500ml", 1.5, "l"],
    ["1,5 L", 1.5, "l"],
    ["330 ML", 0.33, "l"],
    ["0,5 L", 0.5, "l"],
    ["75cl", 0.75, "l"],
    ["2 Liter", 2, "l"],
    ["500 g", 0.5, "kg"],
    ["500g", 0.5, "kg"],
    ["1 kg", 1, "kg"],
    ["1.000 g", 1, "kg"],
    ["25 dag", 0.25, "kg"],
    ["6 STK", 6, "stk"],
    ["10 Stück", 10, "stk"],
    ["2 Stk.", 2, "stk"],
  ] as const)("%s → %s %s", (text, quantity, unit) => {
    expect(parseQuantity(text)).toEqual({ quantity, unit });
  });

  it("multiplies out multipacks", () => {
    expect(parseQuantity("6x0,5l")).toEqual({ quantity: 3, unit: "l" });
    expect(parseQuantity("6 x 0,5 l")).toEqual({ quantity: 3, unit: "l" });
    expect(parseQuantity("4x1l")).toEqual({ quantity: 4, unit: "l" });
    expect(parseQuantity("6×0,33l")).toEqual({ quantity: 1.98, unit: "l" });
  });

  it("finds the size inside a product name", () => {
    expect(parseQuantity("Coca-Cola zero  0,33l Dose")).toEqual({ quantity: 0.33, unit: "l" });
    expect(parseQuantity("SPAR Apfelsaft 100% 4x1l")).toEqual({ quantity: 4, unit: "l" });
  });

  it("treats 1,5l, 1.5 l and 1500ml as equal", () => {
    expect(parseQuantity("1,5l")).toEqual(parseQuantity("1.5 l"));
    expect(parseQuantity("1.5 l")).toEqual(parseQuantity("1500ml"));
  });

  it("does not match units inside words or without numbers", () => {
    expect(parseQuantity("Eier Größe L")).toBeUndefined();
    expect(parseQuantity("100% Apfelsaft")).toBeUndefined();
    expect(parseQuantity("5 gratis")).toBeUndefined();
    expect(parseQuantity("")).toBeUndefined();
    expect(parseQuantity(undefined)).toBeUndefined();
  });
});

describe("toCanonical", () => {
  it("converts REWE amount + unit key", () => {
    expect(toCanonical(500, "gr")).toEqual({ quantity: 0.5, unit: "kg" });
    expect(toCanonical(0.75, "lt")).toEqual({ quantity: 0.75, unit: "l" });
    expect(toCanonical(250, "ml")).toEqual({ quantity: 0.25, unit: "l" });
    expect(toCanonical(1, "st")).toEqual({ quantity: 1, unit: "stk" });
    expect(toCanonical(10, "pk")).toEqual({ quantity: 10, unit: "stk" });
  });

  it("returns undefined for unknown units or bad amounts", () => {
    expect(toCanonical(20, "wg")).toBeUndefined();
    expect(toCanonical(Number.NaN, "g")).toBeUndefined();
    expect(toCanonical(0, "g")).toBeUndefined();
  });
});

describe("discountText", () => {
  it("rounds to whole percent", () => {
    expect(discountText(1.39, 1.99)).toBe("-30%");
    expect(discountText(1.69, 2.09)).toBe("-19%");
  });
  it("is empty when there is no real discount", () => {
    expect(discountText(1.99, 1.99)).toBeUndefined();
    expect(discountText(1.99, undefined)).toBeUndefined();
  });
});

describe("cleanName", () => {
  it("removes footnote markers and extra spaces", () => {
    expect(cleanName("Coca-Cola Original*, Zero* od. Fanta*¹")).toBe("Coca-Cola Original, Zero od. Fanta");
    expect(cleanName("Coca-Cola zero  0,33l Dose    ")).toBe("Coca-Cola zero 0,33l Dose");
  });
});

describe("viennaToday", () => {
  it("uses Vienna time, not UTC", () => {
    // 23:30 UTC on 13 Dec is already 14 Dec in Vienna (UTC+1).
    expect(viennaToday(new Date("2026-12-13T23:30:00Z"))).toBe("2026-12-14");
  });
});

describe("makeProduct", () => {
  it("builds the id and drops empty optional fields", () => {
    const p = makeProduct({ store: "billa", storeProductId: "00-1", name: "Milch", price: 1.29, onOffer: false, brand: "" });
    expect(p).toEqual({ id: "billa:00-1", store: "billa", name: "Milch", price: 1.29, onOffer: false });
  });

  it("only keeps offer fields for offers", () => {
    const p = makeProduct({
      store: "spar",
      storeProductId: "1",
      name: "X",
      price: 1,
      regularPrice: 2,
      onOffer: false,
      offerText: "-50%",
      offerValidUntil: "2026-12-19",
    });
    expect(p.regularPrice).toBeUndefined();
    expect(p.offerText).toBeUndefined();
    expect(p.offerValidUntil).toBeUndefined();
  });

  it("computes the offer text when the store gives none", () => {
    const p = makeProduct({ store: "spar", storeProductId: "1", name: "X", price: 1.39, regularPrice: 1.99, onOffer: true });
    expect(p.offerText).toBe("-30%");
    expect(p.regularPrice).toBe(1.99);
  });

  it("ignores a regular price that is not higher than the price", () => {
    const p = makeProduct({ store: "spar", storeProductId: "1", name: "X", price: 2.94, regularPrice: 2.94, onOffer: true });
    expect(p.regularPrice).toBeUndefined();
  });
});
