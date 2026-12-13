// 90-day price history, kept in data/history.json across daily runs.
//
// We store change points only: a new point is added when the price differs
// from the last one. That keeps the file small (most prices don't change for
// weeks) and the chart is a step line anyway. history.json is the source of
// truth, so history survives when a product is missing for some days (SPAR and
// PENNY items are only listed while on offer, or a store fails one day).
import type { PricePoint, Product } from "./types.js";

export const KEEP_DAYS = 90;

export type HistoryEntry = {
  /** Last day the product was seen in a successful scrape. */
  lastSeen: string;
  points: PricePoint[];
};

export type History = Record<string, HistoryEntry>;

/** YYYY-MM-DD minus n days (calendar math in UTC, so no DST surprises). */
export function addDays(date: string, days: number): string {
  const d = new Date(`${date}T00:00:00Z`);
  d.setUTCDate(d.getUTCDate() + days);
  return d.toISOString().slice(0, 10);
}

/** Adds today's prices; does not modify the input. */
export function recordPrices(history: History, products: Product[], today: string): History {
  const next: History = { ...history };
  for (const p of products) {
    const prev = next[p.id];
    const points = prev ? [...prev.points] : [];
    const last = points.at(-1);
    if (last?.date === today) {
      // Same-day re-run: today's latest price wins.
      points[points.length - 1] = { date: today, price: p.price };
      // Drop it again if it now equals the point before.
      const before = points.at(-2);
      if (before && before.price === p.price) points.pop();
    } else if (!last || last.price !== p.price) {
      points.push({ date: today, price: p.price });
    }
    next[p.id] = { lastSeen: today, points };
  }
  return next;
}

/**
 * Keeps the last KEEP_DAYS days. The last point before the window is kept with
 * its date moved to the window start, because that was still the price then.
 * Products not seen for KEEP_DAYS days are dropped completely.
 */
export function pruneHistory(history: History, today: string, keepDays = KEEP_DAYS): History {
  const cutoff = addDays(today, -keepDays);
  const next: History = {};
  for (const [id, entry] of Object.entries(history)) {
    if (entry.lastSeen < cutoff) continue;
    const inside = entry.points.filter((pt) => pt.date >= cutoff);
    const lastBefore = entry.points.filter((pt) => pt.date < cutoff).at(-1);
    const points =
      lastBefore && inside[0]?.date !== cutoff ? [{ date: cutoff, price: lastBefore.price }, ...inside] : inside;
    next[id] = { lastSeen: entry.lastSeen, points };
  }
  return next;
}

/** Parses history.json; tolerates a missing or empty file. */
export function parseHistory(text: string | undefined): History {
  if (!text?.trim()) return {};
  const data = JSON.parse(text) as unknown;
  if (typeof data !== "object" || data === null || Array.isArray(data)) {
    throw new Error("history.json is not an object");
  }
  return data as History;
}
