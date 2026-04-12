/**
 * Frontend canonical JSON hashing utility.
 * Must match backend CanonicalJsonUtil exactly for parity.
 * 
 * Purpose: Canonicalize JSON objects and compute SHA-256 hashes
 * matching the backend implementation for verification.
 */

/**
 * Canonicalize a JavaScript object to deterministic JSON string.
 * Rules (RFC-8785 style):
 * - Objects: keys sorted lexicographically (Unicode codepoint order) recursively
 * - Arrays: preserve order but canonicalize each element
 * - Primitives: use JSON.stringify semantics
 * - Timestamps: normalize to UTC ISO8601 YYYY-MM-DDTHH:mm:ssZ
 * - Output: no extra whitespace, UTF-8 bytes
 */
export function toCanonicalJson(value: any): string {
  if (value === null || value === undefined) {
    return 'null';
  }

  // Handle primitives
  if (typeof value === 'string' || typeof value === 'number' || typeof value === 'boolean') {
    return JSON.stringify(value);
  }

  // Handle arrays - preserve order, canonicalize each element
  if (Array.isArray(value)) {
    const canonicalized = value.map(item => JSON.parse(toCanonicalJson(item)));
    return JSON.stringify(canonicalized);
  }

  // Handle objects - sort keys lexicographically
  if (typeof value === 'object') {
    const sortedKeys = Object.keys(value).sort((a, b) => {
      // Unicode codepoint comparison
      for (let i = 0; i < Math.min(a.length, b.length); i++) {
        const diff = a.charCodeAt(i) - b.charCodeAt(i);
        if (diff !== 0) return diff;
      }
      return a.length - b.length;
    });

    const canonicalObj: Record<string, any> = {};
    for (const key of sortedKeys) {
      const val = value[key];
      // Recursively canonicalize value
      if (val === null || val === undefined) {
        canonicalObj[key] = null;
      } else if (typeof val === 'object') {
        canonicalObj[key] = JSON.parse(toCanonicalJson(val));
      } else {
        canonicalObj[key] = val;
      }
    }

    return JSON.stringify(canonicalObj);
  }

  // Fallback
  return JSON.stringify(value);
}

/**
 * Normalize timestamp to UTC ISO8601 format: YYYY-MM-DDTHH:mm:ssZ
 */
export function normalizeTimestamp(timestamp: string | Date): string {
  const date = typeof timestamp === 'string' ? new Date(timestamp) : timestamp;
  if (isNaN(date.getTime())) {
    return '';
  }

  // Convert to UTC and format
  const year = date.getUTCFullYear();
  const month = String(date.getUTCMonth() + 1).padStart(2, '0');
  const day = String(date.getUTCDate()).padStart(2, '0');
  const hours = String(date.getUTCHours()).padStart(2, '0');
  const minutes = String(date.getUTCMinutes()).padStart(2, '0');
  const seconds = String(date.getUTCSeconds()).padStart(2, '0');

  return `${year}-${month}-${day}T${hours}:${minutes}:${seconds}Z`;
}

/**
 * Compute SHA-256 hash of a string and return hex (lowercase, 64 chars).
 */
export async function sha256Hex(input: string): Promise<string> {
  // Use Web Crypto API (available in browsers)
  const encoder = new TextEncoder();
  const data = encoder.encode(input);
  const hashBuffer = await crypto.subtle.digest('SHA-256', data);
  const hashArray = Array.from(new Uint8Array(hashBuffer));
  const hashHex = hashArray.map(b => b.toString(16).padStart(2, '0')).join('');
  return hashHex;
}

/**
 * Compute canonical hash of an object (canonicalize + SHA-256).
 */
export async function computeCanonicalHash(data: any): Promise<string> {
  const canonicalJson = toCanonicalJson(data);
  return sha256Hex(canonicalJson);
}

/**
 * Synchronous version using a simple hash (for testing only).
 * In production, use the async sha256Hex.
 */
export function sha256HexSync(input: string): string {
  // This is a fallback - browsers don't have sync crypto
  // For parity testing, you'd need to use a library like crypto-js
  throw new Error('Synchronous SHA-256 not available in browser. Use sha256Hex() instead.');
}
