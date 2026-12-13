import { describe, expect, it } from "vitest";
import { addDays, parseHistory, pruneHistory, recordPrices, type History } from "../src/history.js";
import type { Product } from "../src/types.js";

const product = (id: string, price: number): Product => ({ id, store: "billa", name: id, price, onOffer: false });

describe("addDays", () => {
  it("handles month and year ends", () => {
    expect(addDays("2026-12-13", -90)).toBe("2026-09-14");
    expect(addDays("2026-03-01", -1)).toBe("2026-02-28");
    expect(addDays("2026-12-31", 1)).toBe("2027-01-01");
  });
});

describe("recordPrices", () => {
  it("starts a history for new products", () => {
    expect(recordPrices({}, [product("a", 1.99)], "2026-12-13")).toEqual({
      a: { lastSeen: "2026-12-13", points: [{ date: "2026-12-13", price: 1.99 }] },
    });
  });

  it("adds a point only when the price changes", () => {
    let h: History = {};
    h = recordPrices(h, [product("a", 1.99)], "2026-12-10");
    h = recordPrices(h, [product("a", 1.99)], "2026-12-11");
    h = recordPrices(h, [product("a", 1.39)], "2026-12-12");
    h = recordPrices(h, [product("a", 1.99)], "2026-12-13");
    expect(h.a).toEqual({
      lastSeen: "2026-12-13",
      points: [
        { date: "2026-12-10", price: 1.99 },
        { date: "2026-12-12", price: 1.39 },
        { date: "2026-12-13", price: 1.99 },
      ],
    });
  });

  it("keeps products that were not seen today", () => {
    const h = recordPrices({ old: { lastSeen: "2026-12-01", points: [{ date: "2026-12-01", price: 2 }] } }, [], "2026-12-13");
    expect(h.old?.lastSeen).toBe("2026-12-01");
  });

  it("overwrites today's point on a second run the same day", () => {
    let h = recordPrices({}, [product("a", 1.99)], "2026-12-12");
    h = recordPrices(h, [product("a", 1.39)], "2026-12-13");
    h = recordPrices(h, [product("a", 1.29)], "2026-12-13");
    expect(h.a?.points).toEqual([
      { date: "2026-12-12", price: 1.99 },
      { date: "2026-12-13", price: 1.29 },
    ]);
    h = recordPrices(h, [product("a", 1.99)], "2026-12-13");
    expect(h.a?.points).toEqual([{ date: "2026-12-12", price: 1.99 }]);
  });

  it("does not modify its input", () => {
    const h: History = { a: { lastSeen: "2026-12-12", points: [{ date: "2026-12-12", price: 1 }] } };
    recordPrices(h, [product("a", 2)], "2026-12-13");
    expect(h.a?.points).toHaveLength(1);
  });
});

describe("pruneHistory", () => {
  it("keeps 90 days and moves the last older point to the window start", () => {
    const h: History = {
      a: {
        lastSeen: "2026-12-13",
        points: [
          { date: "2026-06-01", price: 2.49 },
          { date: "2026-08-01", price: 1.99 },
          { date: "2026-11-01", price: 1.39 },
        ],
      },
    };
    expect(pruneHistory(h, "2026-12-13").a?.points).toEqual([
      { date: "2026-09-14", price: 1.99 },
      { date: "2026-11-01", price: 1.39 },
    ]);
  });

  it("drops products not seen for 90 days", () => {
    const h: History = {
      gone: { lastSeen: "2026-09-01", points: [{ date: "2026-09-01", price: 1 }] },
      recent: { lastSeen: "2026-10-01", points: [{ date: "2026-08-01", price: 1 }] },
    };
    const pruned = pruneHistory(h, "2026-12-13");
    expect(Object.keys(pruned)).toEqual(["recent"]);
    expect(pruned.recent?.points).toEqual([{ date: "2026-09-14", price: 1 }]);
  });
});

describe("parseHistory", () => {
  it("accepts an empty file", () => {
    expect(parseHistory(undefined)).toEqual({});
    expect(parseHistory("")).toEqual({});
  });
  it("rejects junk", () => {
    expect(() => parseHistory("[]")).toThrow();
  });
});
