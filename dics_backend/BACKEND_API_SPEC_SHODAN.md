# Shodan Range Scan API Spec

## Endpoints

### POST `/api/scan/shodan-range`
- **Auth**: `X-API-KEY: <ADMIN_API_KEY>` when configured (open otherwise)
- **Body**
```json
{
  "cidr": "103.56.0.0/16",
  "query": "port:554",
  "max_results": 1000,
  "merge_with_global": true,
  "demo": false
}
```
- **Behavior**
  - Validates CIDR; rejects blacklisted ranges (RFC1918 + `BLACKLISTED_CIDRS`).
  - Requires `SCANNING_ENABLED=true` unless `demo=true`.
  - Requires `SHODAN_API_KEY` unless `demo=true`.
  - Enqueues job, returns immediately.
- **Response**
```json
{ "job_id": "shodan-<uuid>", "queued": true }
```
- **Error codes**
  - `400 {"error":"Invalid CIDR format"}` or `{"error":"SHODAN_API_KEY not set"}`
  - `403 {"error":"Scanning disabled. Set SCANNING_ENABLED=true to enable."}`
  - `403 {"error":"CIDR intersects with blacklisted range: ..."}`

### GET `/api/scan/jobs/{job_id}`
- **Response**
```json
{
  "job_id": "shodan-123",
  "status": "running|finished|failed|queued",
  "total_found": 120,
  "processed": 45,
  "cidr": "103.56.0.0/16",
  "query": "port:554",
  "merge_with_global": true,
  "max_results": 500,
  "last_error": null
}
```

### POST `/api/scan/jobs/{job_id}/retry`
- **Auth**: same as start endpoint
- **Query**: `merge_with_global=true|false`
- **Response**
```json
{ "job_id": "shodan-123", "retry": "started" }
```

### POST `/api/cve/update`
- **Auth**: `X-API-KEY` when configured
- Refreshes local CVE index (NVD/OSV feed if configured, bundled fallback otherwise).
- **Response**: `{"updated":true,"entries":1234,"message":"bundled"}` or 500 with `error`.

## WebSocket
- **Endpoint**: `ws://<host>/ws/scan` (no auth, JSON text messages)
- **Events**
```json
{ "type": "job_started",  "job_id": "...", "cidr": "...", "query": "...", "started_at": "..." }
{ "type": "device_found", "job_id": "...", "device": { ...canonical device... } }
{ "type": "job_progress", "job_id": "...", "scanned": 12, "total_found": 30, "processed": 12 }
{ "type": "job_finished", "job_id": "...", "total_found": 30, "processed": 30, "finished_at": "..." }
```

## Canonical Device Shape
- `device_id` (UUID), `ip`, `source="shodan"`, `ports` (int[]), `banners` (map port→banner),
  `product`, `vendor`, `model`, `cpe`, `asn`, `isp`,
  `location` (`lat`,`lon`,`country`,`city`),
  `first_seen`, `last_seen`, `threat_score` (0–1), `cve_list` (string[]), `merged` flag,
  `raw_shodan` (JSON).

## Example curl
Start job
```bash
curl -X POST "https://your-backend.example.com/api/scan/shodan-range" \
  -H "Authorization: Bearer <ADMIN_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"cidr":"103.56.0.0/16","query":"port:554","max_results":500}'
```

Get job
```bash
curl -X GET "https://your-backend.example.com/api/scan/jobs/shodan-<uuid>" \
  -H "Authorization: Bearer <ADMIN_TOKEN>"
```

WebSocket (JS)
```js
const ws = new WebSocket("wss://your-backend.example.com/ws/scan");
ws.onmessage = (e) => console.log(JSON.parse(e.data));
```

