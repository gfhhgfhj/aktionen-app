import { describe, expect, it } from "vitest";
import { isUpcoming, parsePenny, productKey, updatePenny } from "../src/known.js";
import type { Product } from "../src/types.js";

const cola = (id: string, extra: Partial<Product> = {}): Product => ({
  id: `penny:${id}`,
  store: "penny",
  name: "Coca-Cola Original, Zero od. Fanta",
  quantity: 1,
  unit: "l",
  price: 1.69,
  onOffer: true,
  offerValidUntil: "2026-12-16",
  ...extra,
});

describe("productKey", () => {
  it("is the same for one product under PENNY's changing numbers and spellings", () => {
    const key = productKey(cola("78-365291", { brand: "Coca-Cola" }));
    expect(productKey(cola("78-538356"))).toBe(key);
    expect(productKey(cola("78-1", { name: "Coca Cola Original, Zero od. Fanta" }))).toBe(key);
    expect(productKey(cola("78-2", { brand: "Coca-Cola", name: "Original, Zero od. Fanta" }))).toBe(key);
  });

  it("keeps sizes and brands apart", () => {
    expect(productKey(cola("a", { quantity: 0.33 }))).not.toBe(productKey(cola("b")));
    const mascarpone = { name: "Mascarpone", quantity: 0.5, unit: "kg" as const };
    expect(productKey({ ...mascarpone, brand: "Kärntnermilch" })).not.toBe(
      productKey({ ...mascarpone, brand: "Ich bin Österreich" }),
    );
  });
});

describe("updatePenny", () => {
  const empty = { upcoming: [], known: [] };

  it("remembers products after their offer and takes the newest one", () => {
    const week1 = updatePenny(empty, [cola("1")], [], "2026-12-15");
    const gone = updatePenny(week1, [], [], "2026-12-17");
    expect(gone.known.map((p) => p.id)).toEqual(["penny:1"]);
    const week2 = updatePenny(gone, [cola("2", { price: 0.89, offerValidUntil: "2026-12-23" })], [], "2026-12-18");
    expect(week2.known).toHaveLength(1);
    expect(week2.known[0]).toMatchObject({ id: "penny:2", price: 0.89 });
  });

  it("replaces the upcoming offers every day and forgets old products", () => {
    const later = cola("3", { offerValidFrom: "2026-12-24", offerValidUntil: "2026-12-30" });
    expect(isUpcoming(later, "2026-12-23")).toBe(true);
    expect(isUpcoming(later, "2026-12-24")).toBe(false);
    const file = updatePenny(empty, [cola("1")], [later], "2026-12-15");
    expect(file.upcoming).toEqual([later]);
    const next = updatePenny(file, [], [], "2027-07-01");
    expect(next).toEqual(empty);
  });

  it("rejects a broken file instead of overwriting it", () => {
    expect(() => parsePenny("{}")).toThrow();
  });
});
