import { describe, expect, it } from "vitest";
import { needsRetry, retryKeepsStores } from "../src/retry.js";
import type { Meta, StoreStatus } from "../src/types.js";

const ok: StoreStatus = { status: "ok", count: 100 };
const failed: StoreStatus = { status: "failed", error: "HTTP 403" };
// 05:40 UTC on 18 Dec is 06:40 in Vienna, the same day.
const meta = (generatedAt: string, billa: StoreStatus = ok, penny: StoreStatus = ok): Meta =>
  ({ generatedAt, stores: { billa, penny } });

describe("needsRetry", () => {
  const today = "2026-12-18";

  it("skips when today's run got every store", () => {
    expect(needsRetry(meta("2026-12-18T05:40:00Z"), today)).toBe(false);
  });

  it("retries when the data is from yesterday (morning run failed)", () => {
    expect(needsRetry(meta("2026-12-17T05:40:00Z"), today)).toBe(true);
  });

  it("retries when a store failed this morning", () => {
    expect(needsRetry(meta("2026-12-18T05:40:00Z", ok, failed), today)).toBe(true);
  });

  it("retries when there is no data at all", () => {
    expect(needsRetry(null, today)).toBe(true);
  });

  it("uses Vienna's date, not UTC", () => {
    // 23:30 UTC on 17 Dec is already 18 Dec in Vienna.
    expect(needsRetry(meta("2026-12-17T23:30:00Z"), today)).toBe(false);
  });
});

describe("retryKeepsStores", () => {
  const today = "2026-12-18";

  it("keeps the retry when the morning data is from yesterday", () => {
    const after = meta("2026-12-18T13:20:00Z", ok, failed);
    expect(retryKeepsStores(meta("2026-12-17T05:40:00Z"), after, today)).toBe(true);
  });

  it("keeps the retry when it fixed the store that failed", () => {
    const before = meta("2026-12-18T05:40:00Z", ok, failed);
    expect(retryKeepsStores(before, meta("2026-12-18T13:20:00Z"), today)).toBe(true);
  });

  it("drops the retry when it lost a store that worked this morning", () => {
    const before = meta("2026-12-18T05:40:00Z", ok, failed);
    const after = meta("2026-12-18T13:20:00Z", failed, ok);
    expect(retryKeepsStores(before, after, today)).toBe(false);
  });

  it("keeps the retry when there was no data before", () => {
    expect(retryKeepsStores(null, meta("2026-12-18T13:20:00Z"), today)).toBe(true);
  });
});
