package com.dics.dics_backend.Controller;


import com.dics.dics_backend.Model.Alert;
import com.dics.dics_backend.Service.AlertService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@RestController
@RequestMapping("/api/alerts")
public class AlertController {
    private final AlertService service;


    public AlertController(AlertService service) { this.service = service; }


    @GetMapping
    public List<Alert> all() { return service.getAll(); }


    @GetMapping("/device/{deviceId}")
    public List<Alert> byDevice(@PathVariable Long deviceId) {
        return service.getByDevice(deviceId);
    }


    @PostMapping("/{id}/ack")
    public void ack(@PathVariable Long id) { service.acknowledge(id); }

    @PostMapping("/whatsapp")
    public ResponseEntity<Map<String, String>> sendWhatsApp(@RequestBody Map<String, String> request) {
        String phoneNumber = request.get("phoneNumber");
        String message = request.get("message");
        
        // TODO: Integrate with actual WhatsApp API (Twilio, WhatsApp Business API, etc.)
        // For now, just log and return success
        System.out.println("[WhatsApp Alert] Sending to " + phoneNumber + ": " + message);
        
        Map<String, String> response = new HashMap<>();
        response.put("status", "success");
        response.put("message", "WhatsApp alert sent successfully");
        return ResponseEntity.ok(response);
    }
}