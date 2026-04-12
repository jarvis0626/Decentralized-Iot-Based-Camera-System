package com.dics.dics_backend.Controller;

import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Service.DeviceService;
import com.dics.dics_backend.Service.NmapService;
import com.dics.dics_backend.Service.OnvifService;
import com.dics.dics_backend.Service.RtspSnapshotService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

/**
 * DeviceController — public device APIs + admin helpers for ONVIF/Nmap.
 */
@RestController
@RequestMapping("/api/devices")
public class DeviceController {

    private final DeviceService deviceService;
    private final RtspSnapshotService snapshotService;
    private final OnvifService onvifService;
    private final NmapService nmapService;

    public DeviceController(DeviceService deviceService,
                            RtspSnapshotService snapshotService,
                            OnvifService onvifService,
                            NmapService nmapService) {
        this.deviceService = deviceService;
        this.snapshotService = snapshotService;
        this.onvifService = onvifService;
        this.nmapService = nmapService;
    }

    // -----------------------
    // Public APIs (existing)
    // -----------------------

    // GET ALL DEVICES
    @GetMapping
    public ResponseEntity<List<Device>> listDevices() {
        List<Device> all = deviceService.getAllDevices();
        return ResponseEntity.ok(all);
    }

    // GET ONE DEVICE BY ID
    @GetMapping("/{id}")
    public ResponseEntity<Device> getDevice(@PathVariable Long id) {
        try {
            Device d = deviceService.getDevice(id);
            return ResponseEntity.ok(d);
        } catch (RuntimeException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    // MANUAL DISCOVERY -> accepts single IP or CIDR (ex: 192.168.0.0/24)
    @PostMapping("/discover/manual")
    public ResponseEntity<List<Device>> discoverManual(@RequestParam("target") String target) {
        List<Device> devices = deviceService.discoverManual(target);
        return ResponseEntity.ok(devices);
    }

    // Auto-detect subnet and run discovery
    @PostMapping("/discover/auto")
    public ResponseEntity<List<Device>> autoDiscover() {
        try {
            List<Device> devices = deviceService.discoverAndSaveDevices();
            return ResponseEntity.ok(devices);
        } catch (IllegalArgumentException iae) {
            return ResponseEntity.badRequest().build();
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    // Trigger a quick scan for one IP (demo-friendly). Uses discoverManual under the hood.
    @PostMapping("/scan")
    public ResponseEntity<String> triggerScan(@RequestParam("ip") String ip) {
        if (ip == null || ip.isBlank()) return ResponseEntity.badRequest().body("ip required");
        deviceService.discoverManual(ip);
        return ResponseEntity.ok("scan triggered for " + ip);
    }

    // Approve device
    @PutMapping("/{id}/approve")
    public ResponseEntity<Device> approve(@PathVariable Long id) {
        try {
            Device d = deviceService.getDevice(id);
            d.setApproved(true);
            Device saved = deviceService.save(d);
            return ResponseEntity.ok(saved);
        } catch (RuntimeException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    // Reject device
    @PutMapping("/{id}/reject")
    public ResponseEntity<Device> reject(@PathVariable Long id) {
        try {
            Device d = deviceService.getDevice(id);
            d.setApproved(false);
            Device saved = deviceService.save(d);
            return ResponseEntity.ok(saved);
        } catch (RuntimeException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    // Serve snapshot bytes for device (returns JPEG bytes). If snapshot service returns null, 404.
    @GetMapping("/{id}/snapshot")
    public ResponseEntity<Resource> getSnapshot(@PathVariable Long id) {
        try {
            Device d = deviceService.getDevice(id);
            String rtsp = d.getRtspUrl();
            String snapshotUrl = null;
            if (d.getSnapshots() != null && !d.getSnapshots().isEmpty()) {
                snapshotUrl = d.getSnapshots().get(d.getSnapshots().size() - 1);
            }
            byte[] bytes = snapshotService.fetchSnapshot(snapshotUrl, rtsp);
            if (bytes == null || bytes.length == 0) return ResponseEntity.notFound().build();

            ByteArrayResource resource = new ByteArrayResource(bytes);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.IMAGE_JPEG);
            headers.setContentLength(bytes.length);

            return new ResponseEntity<>(resource, headers, HttpStatus.OK);
        } catch (RuntimeException ex) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    // -----------------------
    // Admin / helper APIs
    // -----------------------

    /**
     * Run ONVIF discovery (WS-Discovery). Returns list of discovered devices (may be minimal entries).
     * Endpoint: POST /api/devices/onvif/discover
     */
    @PostMapping("/onvif/discover")
    public ResponseEntity<List<Device>> runOnvifDiscovery() {
        try {
            List<Device> devices = onvifService.discoverCameras();
            return ResponseEntity.ok(devices);
        } catch (Exception e) {
            // Log/evidence for debugging
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(List.of());
        }
    }

    /**
     * Probe a single ONVIF XAddr/URL to get device information and stream/snapshot URIs.
     * Example: POST /api/devices/onvif/probe?xaddr=http://192.168.1.10/onvif/device_service&user=admin&pass=12345
     */
    @PostMapping("/onvif/probe")
    public ResponseEntity<Device> probeOnvif(@RequestParam("xaddr") String xaddr,
                                             @RequestParam(value = "user", required = false) String user,
                                             @RequestParam(value = "pass", required = false) String pass) {
        try {
            Device d = onvifService.probeDevice(xaddr, user, pass);
            return ResponseEntity.ok(d);
        } catch (IllegalArgumentException iae) {
            return ResponseEntity.badRequest().build();
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Run Nmap for a single device (by id). The service runs nmap on the device IP,
     * the result is merged into the Device (ports/vendor/model/hostname) and saved.
     * Endpoint: POST /api/devices/{id}/scan-nmap
     */
    @PostMapping("/{id}/scan-nmap")
    public ResponseEntity<Device> nmapScanAndUpdate(@PathVariable Long id) {
        try {
            Device d = deviceService.getDevice(id);
            if (d == null || d.getIp() == null || d.getIp().isBlank()) return ResponseEntity.notFound().build();

            List<Device> scanResults = nmapService.scanTarget(d.getIp());
            if (scanResults != null && !scanResults.isEmpty()) {
                Optional<Device> match = scanResults.stream()
                        .filter(r -> r != null && d.getIp().equals(r.getIp()))
                        .findFirst();

                if (match.isPresent()) {
                    Device scanned = match.get();
                    // merge ports
                    if (scanned.getPorts() != null && !scanned.getPorts().isEmpty()) {
                        if (d.getPorts() != null) d.getPorts().clear();
                        d.getPorts().addAll(scanned.getPorts());
                    }
                    // merge vendor/model/hostname
                    if (scanned.getVendor() != null && (d.getVendor() == null || d.getVendor().isBlank())) {
                        d.setVendor(scanned.getVendor());
                    }
                    if (scanned.getModel() != null && (d.getModel() == null || d.getModel().isBlank())) {
                        d.setModel(scanned.getModel());
                    }
                    // attempt to set other helpful fields if present on scanned result
                }
            }

            Device saved = deviceService.save(d);
            return ResponseEntity.ok(saved);
        } catch (RuntimeException re) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
