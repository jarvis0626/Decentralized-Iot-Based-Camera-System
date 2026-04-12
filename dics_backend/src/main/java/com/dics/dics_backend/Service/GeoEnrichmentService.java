package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Repo.DeviceRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Service for geo-enriching device records with latitude/longitude.
 * Uses GeoIP lookup (MaxMind DB or external service).
 */
@Service
public class GeoEnrichmentService {

    private static final Logger logger = LoggerFactory.getLogger(GeoEnrichmentService.class);

    private final DeviceRepo deviceRepo;

    @Value("${dics.geoip.db-path:}")
    private String geoipDbPath;

    @Value("${dics.geoip.enabled:true}")
    private boolean geoipEnabled;

    public GeoEnrichmentService(DeviceRepo deviceRepo) {
        this.deviceRepo = deviceRepo;
    }

    /**
     * Enrich a single device with geo coordinates.
     */
    public boolean enrichDevice(Device device) {
        if (!geoipEnabled) {
            logger.debug("GeoIP enrichment is disabled");
            return false;
        }

        // Skip if already has coordinates
        if (device.getGeoLat() != null && device.getGeoLon() != null) {
            return false;
        }

        try {
            // Simple IP-to-geo lookup (in production, use MaxMind GeoIP2 or similar)
            GeoCoordinates coords = lookupGeoCoordinates(device.getIp());
            
            if (coords != null) {
                device.setGeoLat(coords.lat);
                device.setGeoLon(coords.lon);
                deviceRepo.save(device);
                logger.debug("Enriched device {} with coordinates: {}, {}", 
                        device.getIp(), coords.lat, coords.lon);
                return true;
            }

        } catch (Exception e) {
            logger.error("Error enriching device: {}", device.getIp(), e);
        }

        return false;
    }

    /**
     * Enrich all devices that lack geo coordinates.
     */
    public int enrichHistoricalRecords() {
        if (!geoipEnabled) {
            logger.debug("GeoIP enrichment is disabled");
            return 0;
        }

        try {
            // Find devices without coordinates
            List<Device> devicesWithoutGeo = deviceRepo.findAll().stream()
                    .filter(d -> d.getGeoLat() == null || d.getGeoLon() == null)
                    .toList();

            logger.info("Found {} devices without geo coordinates", devicesWithoutGeo.size());

            int enriched = 0;
            for (Device device : devicesWithoutGeo) {
                if (enrichDevice(device)) {
                    enriched++;
                }
                // Rate limiting: small delay to avoid overwhelming external services
                Thread.sleep(100);
            }

            logger.info("Enriched {} devices with geo coordinates", enriched);
            return enriched;

        } catch (Exception e) {
            logger.error("Error enriching historical records", e);
            return 0;
        }
    }

    /**
     * Lookup geo coordinates for an IP address.
     * In production, use MaxMind GeoIP2 database or external API.
     */
    private GeoCoordinates lookupGeoCoordinates(String ip) {
        // Simple demo implementation - returns null for private IPs
        if (ip == null || ip.trim().isEmpty()) {
            return null;
        }

        // Skip private IP ranges
        if (ip.startsWith("192.168.") || ip.startsWith("10.") || 
            ip.startsWith("172.16.") || ip.startsWith("127.")) {
            logger.debug("Skipping private IP: {}", ip);
            return null;
        }

        // In production, use MaxMind GeoIP2:
        // try (DatabaseReader reader = new DatabaseReader.Builder(new File(geoipDbPath)).build()) {
        //     InetAddress inetAddress = InetAddress.getByName(ip);
        //     CityResponse response = reader.city(inetAddress);
        //     return new GeoCoordinates(
        //         response.getLocation().getLatitude(),
        //         response.getLocation().getLongitude()
        //     );
        // }

        // For demo mode, return null (devices should have coordinates from Shodan)
        logger.debug("GeoIP lookup not implemented (demo mode): {}", ip);
        return null;
    }

    /**
     * Internal class for geo coordinates.
     */
    private static class GeoCoordinates {
        final Double lat;
        final Double lon;

        GeoCoordinates(Double lat, Double lon) {
            this.lat = lat;
            this.lon = lon;
        }
    }
}

