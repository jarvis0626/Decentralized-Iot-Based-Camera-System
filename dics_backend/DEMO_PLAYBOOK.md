# Shodan Range Demo Playbook (8 steps, <5 min)

## Prerequisites
- Backend running on `http://localhost:9090` (env `SCANNING_ENABLED=true` or use demo flag)
- Frontend running on `http://localhost:3000`
- Optional: set `SHODAN_API_KEY` for live queries; otherwise use `demo=true`
- Mapbox token configured (`/api/config` should return `mapbox_token`)

## Steps
1) **Launch services**  
`cd dics_backend && mvn spring-boot:run` (new terminal)  
`cd dics_frontend && npm run dev`

2) **Open dashboard**  
Visit `http://localhost:3000` → Shodan Range Scan panel appears at the top.

3) **Start a job**  
Enter CIDR (e.g., `103.56.0.0/16`), optional query `port:554`, set `Max results` ≤ 1000, toggle merge if desired, and click **Start Shodan Range Scan**.  
Alternatively:  
`curl -X POST http://localhost:9090/api/scan/shodan-range -H "Content-Type: application/json" -d '{"cidr":"103.56.0.0/16","query":"port:554","max_results":200,"demo":true}'`

4) **Watch live stream**  
`/ws/scan` pushes `job_started` → `device_found` → `job_progress`. The job list updates automatically; WebSocket badge turns green when connected.

5) **Inspect devices**  
Live table shows IP, vendor, ports, top CVEs, and threat score bar. Click **View raw** to open the modal with canonical JSON and raw Shodan payload.

6) **Map view**  
The map paints Shodan devices in blue, others in amber. Click markers to focus the modal; threat score is visible in popup.

7) **Export**  
Use CSV or GeoJSON buttons in the panel to export the currently streamed devices (per active job filter).

8) **Update CVE index (optional)**  
`curl -X POST http://localhost:9090/api/cve/update -H "X-API-KEY: $ADMIN_API_KEY"` to refresh the local CVE cache used by the ThreatEngine.

## Expected outcomes
- `job_id` returned immediately; `/api/scan/jobs/{id}` shows progress.
- WebSocket emits `device_found` events for each normalized device.
- Devices persist in `devices` table with threat_score and CVEs; merged flag set when local inventory updated.
- Frontend shows markers + table rows in real time; exports succeed.

## Troubleshooting
- **400 "SHODAN_API_KEY not set"** → supply key or use `"demo": true`.
- **403 "Scanning disabled…"** → set `SCANNING_ENABLED=true`.
- **No map** → verify Mapbox token via `/api/config` and install `mapbox-gl`.
- **Rate limited** → job retries with exponential backoff; reduce `max_results`.

