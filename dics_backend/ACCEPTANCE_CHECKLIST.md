# Acceptance Checklist - Shodan Range Pipeline

- [ ] `mvn -q -pl dics_backend test` passes (ThreatEngine + Shodan tests).
- [ ] `V__shodan_range_devices.sql` applied; tables `scan_jobs`, `devices`, `scan_failures` exist.
- [ ] `POST /api/scan/shodan-range` with valid CIDR returns `job_id` when `SCANNING_ENABLED=true`.
- [ ] `POST /api/scan/shodan-range` without `SHODAN_API_KEY` returns `{"error":"SHODAN_API_KEY not set"}`.
- [ ] `POST /api/scan/shodan-range` when `SCANNING_ENABLED=false` returns 403 with message.
- [ ] Blacklisted CIDRs (e.g., `192.168.0.0/16`) return 403.
- [ ] WebSocket `/ws/scan` emits `job_started`, multiple `device_found`, `job_finished`.
- [ ] Devices persisted with ports, banners, CVE list, `threat_score` (0–1), `merged` flag when merge enabled.
- [ ] Frontend Shodan Range panel shows job progress, device table, blue map markers, export CSV/GeoJSON.
- [ ] `/api/cve/update` returns success and updates local cache.

