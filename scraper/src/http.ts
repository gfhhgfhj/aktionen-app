// Polite HTTP: one request at a time, a pause between requests, a normal
// browser User-Agent, and a few retries for temporary errors.

const USER_AGENT =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36";

/** Minimum pause between two requests, across all stores. */
const MIN_GAP_MS = 1500;
const TIMEOUT_MS = 60_000;
const RETRY_DELAYS_MS = [5_000, 20_000];

let lastRequestAt = 0;

export const sleep = (ms: number) => new Promise<void>((resolve) => setTimeout(resolve, ms));

export class HttpError extends Error {
  constructor(
    readonly status: number,
    readonly url: string,
    body: string,
  ) {
    super(`HTTP ${status} for ${url}: ${body.slice(0, 200)}`);
    this.name = "HttpError";
  }
}

const isRetryable = (err: unknown): boolean =>
  !(err instanceof HttpError) || err.status === 429 || err.status >= 500;

async function fetchOnce(url: string, headers: Record<string, string>): Promise<unknown> {
  const wait = lastRequestAt + MIN_GAP_MS - Date.now();
  if (wait > 0) await sleep(wait);
  lastRequestAt = Date.now();

  const res = await fetch(url, {
    headers: {
      "User-Agent": USER_AGENT,
      Accept: "application/json",
      "Accept-Language": "de-AT,de;q=0.9",
      ...headers,
    },
    signal: AbortSignal.timeout(TIMEOUT_MS),
  });
  if (!res.ok) throw new HttpError(res.status, url, await res.text().catch(() => ""));
  return res.json();
}

/** GET a JSON document. Retries twice on network errors, 429 and 5xx. */
export async function getJson(url: string, headers: Record<string, string> = {}): Promise<unknown> {
  for (let attempt = 0; ; attempt++) {
    try {
      return await fetchOnce(url, headers);
    } catch (err) {
      const delay = RETRY_DELAYS_MS[attempt];
      if (delay === undefined || !isRetryable(err)) throw err;
      console.warn(`  retry in ${delay / 1000}s after: ${err instanceof Error ? err.message : String(err)}`);
      await sleep(delay);
    }
  }
}

/** Small runtime check, so a changed API fails loudly instead of writing junk. */
export function expectArray(value: unknown, what: string): unknown[] {
  if (!Array.isArray(value)) throw new Error(`Unexpected response: ${what} is not an array`);
  return value;
}
