package com.dics.dics_backend.Service;

import com.dics.dics_backend.Model.Device;
import com.dics.dics_backend.Repo.DeviceRepo;
import com.dics.dics_backend.Service.OnvifService;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.DocumentBuilder;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Base64;

@Service
public class OnvifServiceImpl implements OnvifService {

    private final DeviceRepo deviceRepo;

    private static final String WS_DISCOVERY_ADDR = "239.255.255.250";
    private static final int WS_DISCOVERY_PORT = 3702;
    private static final int SOCKET_TIMEOUT_MS = 3000;

    private static final String[][] DEFAULT_CREDS = {
            {"admin", "admin"},
            {"admin", "12345"},
            {"admin", "123456"},
            {"admin", "password"},
            {"root", "root"},
            {"", ""}
    };

    public OnvifServiceImpl(DeviceRepo deviceRepo) {
        this.deviceRepo = deviceRepo;
    }

    private static final String PROBE_XML =
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                    "<s:Envelope xmlns:s=\"http://www.w3.org/2003/05/soap-envelope\"\n" +
                    "            xmlns:a=\"http://schemas.xmlsoap.org/ws/2004/08/addressing\"\n" +
                    "            xmlns:d=\"http://schemas.xmlsoap.org/ws/2005/04/discovery\"\n" +
                    "            xmlns:dn=\"http://www.onvif.org/ver10/network/wsdl\">\n" +
                    "  <s:Header>\n" +
                    "    <a:Action>http://schemas.xmlsoap.org/ws/2005/04/discovery/Probe</a:Action>\n" +
                    "    <a:MessageID>uuid:%s</a:MessageID>\n" +
                    "    <a:To>urn:schemas-xmlsoap-org:ws:2005:04:discovery</a:To>\n" +
                    "  </s:Header>\n" +
                    "  <s:Body>\n" +
                    "    <d:Probe>\n" +
                    "      <d:Types>dn:NetworkVideoTransmitter</d:Types>\n" +
                    "    </d:Probe>\n" +
                    "  </s:Body>\n" +
                    "</s:Envelope>";


    // ========================= PUBLIC API ==============================

    @Override
    public List<Device> discoverCameras() throws Exception {
        List<Device> devices = new ArrayList<>();

        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(SOCKET_TIMEOUT_MS);
            socket.setBroadcast(true);

            String msg = String.format(PROBE_XML, UUID.randomUUID());
            byte[] data = msg.getBytes(StandardCharsets.UTF_8);

            InetAddress addr = InetAddress.getByName(WS_DISCOVERY_ADDR);
            DatagramPacket packet = new DatagramPacket(data, data.length, addr, WS_DISCOVERY_PORT);

            try {
                socket.send(packet);
            } catch (Exception e) {
                System.err.println("Multicast send failed: " + e.getMessage());
            }

            long start = System.currentTimeMillis();
            byte[] buf = new byte[8192];
            Set<String> seenXaddrs = new LinkedHashSet<>();

            while (System.currentTimeMillis() - start < SOCKET_TIMEOUT_MS) {
                try {
                    DatagramPacket resp = new DatagramPacket(buf, buf.length);
                    socket.receive(resp);

                    String body = new String(resp.getData(), 0, resp.getLength(), StandardCharsets.UTF_8);
                    List<String> xaddrs = extractXAddrs(body);

                    for (String x : xaddrs) {
                        if (!seenXaddrs.contains(x)) {
                            seenXaddrs.add(x);
                            try {
                                Device d = probeDeviceWithRetries(x);
                                if (d != null) devices.add(d);
                            } catch (Exception e) {
                                Device d = new Device();
                                d.setIp(extractIpFromXaddr(x));
                                devices.add(d);
                            }
                        }
                    }
                } catch (SocketTimeoutException ste) { break; }
                catch (IOException ioe) {
                    System.err.println("Discovery read failed: " + ioe.getMessage());
                    break;
                }
            }

        } catch (Exception ex) {
            System.err.println("Discovery init failed: " + ex.getMessage());
        }

        return devices;
    }

    @Override
    public Device probeDevice(String xaddr) throws Exception {
        return probeDevice(xaddr, null, null);
    }

    @Override
    public Device probeDevice(String xaddr, String username, String password) throws Exception {
        Device d = doOnvifCoreProbe(xaddr, username, password);
        if (d == null) return null;

        Device existing = deviceRepo.findByIp(d.getIp()).orElse(null);
        if (existing != null) d.setId(existing.getId());

        return deviceRepo.save(d);
    }


    // ======================= INTERNAL RETRY LOGIC =========================

    private Device probeDeviceWithRetries(String xaddr) throws Exception {
        try {
            return probeDevice(xaddr, null, null);
        } catch (Exception ignored) {
            for (String[] cred : DEFAULT_CREDS) {
                try {
                    Device d = probeDevice(xaddr, cred[0], cred[1]);
                    if (d != null) return d;
                } catch (Exception ignore) {}
            }
        }

        Device fallback = new Device();
        fallback.setIp(extractIpFromXaddr(xaddr));
        return fallback;
    }


    // ======================= CORE PROBE LOGIC =============================

    private Device doOnvifCoreProbe(String xaddr, String username, String password) throws Exception {
        String targetUrl = normalizeXaddrToUrl(xaddr);
        if (targetUrl == null) throw new IllegalArgumentException("Invalid XAddr: " + xaddr);

        Device device = new Device();
        device.setIp(extractIpFromXaddr(targetUrl));

        // 1) DeviceInfo
        try {
            Document infoDoc = postSoap(targetUrl, deviceInfoRequest(), username, password);
            if (infoDoc != null) {
                String manufacturer = getTextFromTag(infoDoc, "Manufacturer");
                String model = getTextFromTag(infoDoc, "Model");
                String firmware = getTextFromTag(infoDoc, "FirmwareVersion");
                String serial = getTextFromTag(infoDoc, "SerialNumber");

                if (manufacturer != null) { device.setManufacturer(manufacturer); device.setVendor(manufacturer); }
                if (model != null) device.setModel(model);
                if (firmware != null) device.setFirmwareVersion(firmware);
                if (serial != null) device.setSerialNumber(serial);
            }
        } catch (Exception ignored) {}

        // 2) Capabilities + Stream URL
        try {
            Document capsDoc = postSoap(targetUrl, getCapabilitiesRequest(), username, password);
            String mediaXaddr = extractFirstTagText(capsDoc, "XAddr");

            if (mediaXaddr != null && !mediaXaddr.isBlank()) {
                String stream = fetchStreamUri(mediaXaddr, username, password);
                if (stream != null) device.setRtspUrl(stream);

                String snapshot = fetchSnapshotUri(mediaXaddr, username, password);
                if (snapshot != null && device.getRtspUrl() == null) device.setRtspUrl(snapshot);
            }
        } catch (Exception ignored) {}

        return device;
    }


    // ======================= SOAP BODY HELPERS =========================

    private String deviceInfoRequest() {
        return "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://www.w3.org/2003/05/soap-envelope\"><s:Body><GetDeviceInformation xmlns=\"http://www.onvif.org/ver10/device/wsdl\"/></s:Body></s:Envelope>";
    }

    private String getCapabilitiesRequest() {
        return "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://www.w3.org/2003/05/soap-envelope\"><s:Body><GetCapabilities xmlns=\"http://www.onvif.org/ver10/device/wsdl\"><Category>All</Category></GetCapabilities></s:Body></s:Envelope>";
    }


    // ======================= NETWORK SUPPORT ==========================

    private Document postSoap(String urlStr, String body, String username, String password) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(3000);
        conn.setReadTimeout(4000);
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/soap+xml; charset=utf-8");

        if (username != null && password != null) {
            String token = Base64.getEncoder().encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
            conn.setRequestProperty("Authorization", "Basic " + token);
        }

        conn.setDoOutput(true);
        try (OutputStream os = conn.getOutputStream()) { os.write(body.getBytes(StandardCharsets.UTF_8)); }

        InputStream stream = conn.getResponseCode() < 300 ? conn.getInputStream() : conn.getErrorStream();
        DocumentBuilderFactory df = DocumentBuilderFactory.newInstance();
        try { df.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true); } catch (Exception ignored) {}

        DocumentBuilder db = df.newDocumentBuilder();
        return db.parse(stream);
    }

    // ================= XML & STRING PARSING HELPERS ================
    private String extractFirstTagText(Document doc, String tag) {
        if (doc == null) return null;
        NodeList nl = doc.getElementsByTagName(tag);
        if (nl.getLength() > 0) return nl.item(0).getTextContent();
        nl = doc.getElementsByTagName(tag.replace("tt:", ""));
        if (nl.getLength() > 0) return nl.item(0).getTextContent();
        return null;
    }

    private List<String> extractXAddrs(String soap) {
        List<String> out = new ArrayList<>();
        Pattern p = Pattern.compile("<XAddrs>(.*?)</XAddrs>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(soap);
        while (m.find()) {
            String[] parts = m.group(1).trim().split("\\s+");
            for (String s : parts) if (!s.isBlank()) out.add(s.trim());
        }
        return out;
    }

    private String extractIpFromXaddr(String xaddr) {
        Pattern p = Pattern.compile("://([^/:]+)");
        Matcher m = p.matcher(xaddr);
        if (m.find()) return m.group(1).split(":")[0];
        return xaddr;
    }

    private String normalizeXaddrToUrl(String xaddr) {
        if (xaddr == null) return null;
        if (xaddr.startsWith("http://") || xaddr.startsWith("https://")) return xaddr;
        if (xaddr.matches("^\\d+\\.\\d+\\.\\d+\\.\\d+$")) return "http://" + xaddr + "/onvif/device_service";
        String ip = extractIpFromXaddr(xaddr);
        return ip != null ? "http://" + ip + "/onvif/device_service" : null;
    }

    private String getTextFromTag(Document doc, String tagName) {
        if (doc == null) return null;
        NodeList nodes = doc.getElementsByTagName(tagName);
        if (nodes.getLength() == 0) return null;
        return nodes.item(0).getTextContent();
    }

    // ---------------- STREAM & SNAPSHOT HELPERS ----------------

    private String fetchStreamUri(String mediaXaddr, String username, String password) {
        try {
            String profilesRequest = "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://www.w3.org/2003/05/soap-envelope\" xmlns:trt=\"http://www.onvif.org/ver10/media/wsdl\"><s:Body><trt:GetProfiles/></s:Body></s:Envelope>";
            Document profilesDoc = postSoap(mediaXaddr, profilesRequest, username, password);
            if (profilesDoc == null) return null;

            NodeList tokens = profilesDoc.getElementsByTagName("tt:Profile");
            if (tokens.getLength() == 0) tokens = profilesDoc.getElementsByTagName("Profile");
            if (tokens.getLength() == 0) return null;

            String token = tokens.item(0).getAttributes().getNamedItem("token").getNodeValue();
            if (token == null) return null;

            Document streamDoc = postSoap(mediaXaddr,
                    "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://www.w3.org/2003/05/soap-envelope\" xmlns:trt=\"http://www.onvif.org/ver10/media/wsdl\"><s:Body><trt:GetStreamUri><trt:StreamSetup><trt:Stream>RTP-Unicast</trt:Stream><trt:Transport><trt:Protocol>RTSP</trt:Protocol></trt:Transport></trt:StreamSetup><trt:ProfileToken>" +
                            token + "</trt:ProfileToken></trt:GetStreamUri></s:Body></s:Envelope>",
                    username, password);

            return extractFirstTagText(streamDoc, "Uri");
        } catch (Exception ignored) { return null; }
    }

    private String fetchSnapshotUri(String mediaXaddr, String username, String password) {
        try {
            String profilesRequest = "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://www.w3.org/2003/05/soap-envelope\" xmlns:trt=\"http://www.onvif.org/ver10/media/wsdl\"><s:Body><trt:GetProfiles/></s:Body></s:Envelope>";
            Document profilesDoc = postSoap(mediaXaddr, profilesRequest, username, password);
            if (profilesDoc == null) return null;

            NodeList tokens = profilesDoc.getElementsByTagName("tt:Profile");
            if (tokens.getLength() == 0) tokens = profilesDoc.getElementsByTagName("Profile");
            if (tokens.getLength() == 0) return null;

            String token = tokens.item(0).getAttributes().getNamedItem("token").getNodeValue();
            if (token == null) return null;

            Document snapDoc = postSoap(mediaXaddr,
                    "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://www.w3.org/2003/05/soap-envelope\" xmlns:trt=\"http://www.onvif.org/ver10/media/wsdl\"><s:Body><trt:GetSnapshotUri><trt:ProfileToken>" +
                            token + "</trt:ProfileToken></trt:GetSnapshotUri></s:Body></s:Envelope>",
                    username, password);

            return extractFirstTagText(snapDoc, "Uri");
        } catch (Exception ignored) { return null; }
    }
}
