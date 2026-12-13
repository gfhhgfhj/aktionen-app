import { describe, expect, it } from "vitest";
import { isOffer, SCRAPED_STORES, STORE_IDS, type Product } from "../src/types.js";

describe("types", () => {
  it("knows exactly the three stores", () => {
    expect(STORE_IDS).toEqual(["billa", "spar", "penny"]);
  });

  it("scrapes BILLA and PENNY daily; SPAR is fetched by the app", () => {
    expect(SCRAPED_STORES).toEqual(["billa", "penny"]);
  });

  it("isOffer filters by onOffer", () => {
    const base: Product = { id: "billa:1", store: "billa", name: "Test", price: 1, onOffer: false };
    expect(isOffer(base)).toBe(false);
    expect(isOffer({ ...base, onOffer: true })).toBe(true);
  });
});
