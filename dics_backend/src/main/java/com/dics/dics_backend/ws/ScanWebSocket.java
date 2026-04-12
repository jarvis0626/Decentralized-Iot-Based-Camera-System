package com.dics.dics_backend.ws;

import com.dics.dics_backend.shodan.model.ScanJob;
import com.dics.dics_backend.shodan.model.ShodanDevice;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ScanWebSocket extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(ScanWebSocket.class);
    private final Set<WebSocketSession> sessions = ConcurrentHashMap.newKeySet();
    private final ObjectMapper mapper = new ObjectMapper();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.add(session);
        log.debug("Client connected to /ws/scan. Session count={}", sessions.size());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
        log.debug("Client disconnected from /ws/scan. Session count={}", sessions.size());
    }

    public void broadcastJobStarted(ScanJob job) {
        broadcast(Map.of(
                "type", "job_started",
                "job_id", job.getJobId(),
                "cidr", job.getCidr(),
                "query", job.getQuery(),
                "started_at", java.time.OffsetDateTime.now().toString()
        ));
    }

    public void broadcastDevice(String jobId, ShodanDevice device) {
        broadcast(Map.of(
                "type", "device_found",
                "job_id", jobId,
                "device", device
        ));
    }

    public void broadcastJobProgress(String jobId, int scanned, int totalFound, int processed) {
        broadcast(Map.of(
                "type", "job_progress",
                "job_id", jobId,
                "scanned", scanned,
                "total_found", totalFound,
                "processed", processed
        ));
    }

    public void broadcastJobFinished(String jobId, int totalFound, int processed) {
        broadcast(Map.of(
                "type", "job_finished",
                "job_id", jobId,
                "total_found", totalFound,
                "processed", processed,
                "finished_at", java.time.OffsetDateTime.now().toString()
        ));
    }

    private void broadcast(Object payload) {
        try {
            String json = mapper.writeValueAsString(payload);
            for (WebSocketSession session : sessions) {
                if (session.isOpen()) {
                    try {
                        session.sendMessage(new TextMessage(json));
                    } catch (Exception ex) {
                        log.debug("Failed sending WS message: {}", ex.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to broadcast: {}", e.getMessage());
        }
    }

    @Configuration
    @EnableWebSocket
    public static class ScanWebSocketConfig implements WebSocketConfigurer {
        private final ScanWebSocket handler;

        public ScanWebSocketConfig(ScanWebSocket handler) {
            this.handler = handler;
        }

        @Override
        public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
            registry.addHandler(handler, "/ws/scan").setAllowedOrigins("*");
        }
    }
}

