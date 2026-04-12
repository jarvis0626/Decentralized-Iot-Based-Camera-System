package com.dics.dics_backend.Service;

import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.URL;
import java.nio.file.*;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class RtspSnapshotService {

    private static final Path SNAPSHOT_DIR = Paths.get("./snapshots");

    public RtspSnapshotService() {
        try {
            if (!Files.exists(SNAPSHOT_DIR)) {
                Files.createDirectories(SNAPSHOT_DIR);
            }
        } catch (Exception e) {
            System.err.println("Could not create snapshots directory: " + e.getMessage());
        }
    }

    /**
     * If snapshotUrl is an HTTP(S) image, fetch and return bytes (and save to snapshots dir).
     * Otherwise if rtspUrl provided, attempt to capture a frame using ffmpeg (must be available in PATH).
     * Returns raw image bytes (JPEG/PNG) or a generated placeholder JPEG if everything fails.
     *
     * Note: this method intentionally swallows recoverable errors and returns a placeholder
     * so the UI/demo always has an image to show.
     */
    public byte[] fetchSnapshot(String snapshotUrl, String rtspUrl) throws Exception {
        // 1) Try HTTP/HTTPS fetch
        if (snapshotUrl != null && snapshotUrl.toLowerCase().startsWith("http")) {
            try {
                byte[] data = fetchHttpImage(snapshotUrl);
                if (data != null && data.length > 0) {
                    Path saved = saveSnapshotToDisk(data, "http");
                    System.out.println("Saved HTTP snapshot -> " + saved.toString());
                    return data;
                }
            } catch (Exception e) {
                System.err.println("HTTP snapshot fetch failed: " + e.getMessage());
                // fall through to RTSP or placeholder
            }
        }

        // 2) Try RTSP via ffmpeg
        if (rtspUrl != null && !rtspUrl.isBlank()) {
            try {
                byte[] data = captureFrameWithFfmpeg(rtspUrl);
                if (data != null && data.length > 0) {
                    Path saved = saveSnapshotToDisk(data, "rtsp");
                    System.out.println("Saved RTSP snapshot -> " + saved.toString());
                    return data;
                }
            } catch (Exception e) {
                System.err.println("RTSP snapshot capture failed: " + e.getMessage());
                // fall through to placeholder
            }
        }

        // 3) Fallback: generate placeholder image
        byte[] placeholder = generatePlaceholderImageBytes(320, 240, "no snapshot");
        try {
            Path saved = saveSnapshotToDisk(placeholder, "placeholder");
            System.out.println("Saved placeholder snapshot -> " + saved.toString());
        } catch (Exception ex) {
            // ignore saving errors for placeholder
        }
        return placeholder;
    }

    private byte[] fetchHttpImage(String urlStr) throws IOException {
        URL url = new URL(urlStr);
        try (InputStream in = url.openStream(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int r;
            while ((r = in.read(buffer)) != -1) {
                baos.write(buffer, 0, r);
            }
            return baos.toByteArray();
        }
    }

    private byte[] captureFrameWithFfmpeg(String rtspUrl) throws IOException, InterruptedException {
        // Use a temporary output file, then read and delete it.
        String tmpName = "snap_" + Instant.now().getEpochSecond() + "_" + UUID.randomUUID() + ".jpg";
        Path tmpFile = Files.createTempFile("rtsp_snap_", ".jpg");
        // ffmpeg command: grab one frame and write to tmpFile
        String[] cmd = {
                "ffmpeg",
                "-y",
                "-rtsp_transport", "tcp",
                "-i", rtspUrl,
                "-frames:v", "1",
                "-q:v", "2",
                tmpFile.toAbsolutePath().toString()
        };

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p;
        try {
            p = pb.start();
        } catch (IOException ioe) {
            // ffmpeg likely not installed or executable not found
            throw new IOException("ffmpeg start failed: " + ioe.getMessage(), ioe);
        }

        // Drain output asynchronously (or at least consume it)
        try (InputStream is = p.getInputStream()) {
            byte[] drainBuf = new byte[1024];
            while (is.available() > 0) {
                is.read(drainBuf);
            }
        } catch (IOException ignored) {}

        boolean finished = p.waitFor(10, TimeUnit.SECONDS);
        if (!finished) {
            p.destroyForcibly();
            throw new InterruptedException("ffmpeg timed out");
        }
        int exit = p.exitValue();
        if (exit != 0) {
            // read any remaining output for debugging
            try (InputStream is = p.getInputStream()) {
                byte[] out = is.readAllBytes();
                System.err.println("ffmpeg returned non-zero exit " + exit + " output: " + new String(out));
            } catch (IOException ignored) {}
            throw new IOException("ffmpeg exited with code " + exit);
        }

        // read file
        byte[] data = Files.readAllBytes(tmpFile);
        try {
            Files.deleteIfExists(tmpFile);
        } catch (IOException ignored) {}
        return data;
    }

    private Path saveSnapshotToDisk(byte[] bytes, String kind) throws IOException {
        String filename = kind + "_" + Instant.now().getEpochSecond() + "_" + UUID.randomUUID() + ".jpg";
        Path out = SNAPSHOT_DIR.resolve(filename);
        Files.write(out, bytes, StandardOpenOption.CREATE_NEW);
        return out;
    }

    private byte[] generatePlaceholderImageBytes(int width, int height, String text) throws IOException {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setColor(Color.DARK_GRAY);
            g.fillRect(0, 0, width, height);
            g.setColor(Color.WHITE);
            g.setFont(new Font("SansSerif", Font.BOLD, Math.max(12, width / 16)));
            FontMetrics fm = g.getFontMetrics();
            int tx = (width - fm.stringWidth(text)) / 2;
            int ty = (height - fm.getHeight()) / 2 + fm.getAscent();
            g.drawString(text, tx, ty);
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(img, "jpg", baos);
            return baos.toByteArray();
        }
    }
}
