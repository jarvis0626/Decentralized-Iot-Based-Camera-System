package main

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"log"
	"net"
	"net/http"
	"os"
	"os/exec"
	"strings"
	"time"

	"github.com/oschwald/geoip2-golang"
)

// DeviceRecord represents the payload sent to the backend API.
type DeviceRecord struct {
	IP          string   `json:"ip"`
	Port        int      `json:"port"`
	Protocol    string   `json:"protocol"`
	Banner      string   `json:"banner"`
	ServiceType string   `json:"service_type"`
	DeviceType  string   `json:"device_type"`
	GeoLat      float64  `json:"geo_lat"`
	GeoLon      float64  `json:"geo_lon"`
	ASN         uint     `json:"asn"`
	Org         string   `json:"org"`
	ThreatScore float64  `json:"threat_score"`
	Tags        []string `json:"tags"`
}

type MasscanResult struct {
	IP   string
	Port int
}

func main() {
	// Safety gate: require SCANNING_ENABLED=true explicitly for real scanning.
	if os.Getenv("SCANNING_ENABLED") != "true" {
		log.Println("[worker] SCANNING_ENABLED is not true; exiting to avoid unintended global scanning.")
		return
	}

	target := getenv("SCAN_TARGET", "0.0.0.0/0")
	masscanPath := getenv("MASSCAN_PATH", "masscan")
	zgrabPath := getenv("ZGRAB2_PATH", "zgrab2")
	geoipPath := os.Getenv("GEOIP_DB_PATH")
	backendBase := getenv("BACKEND_API_BASE", "http://backend:9090/api")

	log.Printf("[worker] starting global worker for target=%s", target)

	var geoDB *geoip2.Reader
	if geoipPath != "" {
		db, err := geoip2.Open(geoipPath)
		if err != nil {
			log.Printf("[worker] failed to open GeoIP DB (%s): %v", geoipPath, err)
		} else {
			geoDB = db
			defer db.Close()
		}
	}

	results, err := runMasscan(masscanPath, target, "80,443,554,22,23,3389,8080", 1000)
	if err != nil {
		log.Fatalf("[worker] masscan failed: %v", err)
	}

	log.Printf("[worker] masscan discovered %d open ports", len(results))

	for _, r := range results {
		ctx, cancel := context.WithTimeout(context.Background(), 30*time.Second)
		record := enrichDevice(ctx, zgrabPath, geoDB, r)
		cancel()

		if err := sendToBackend(backendBase, record); err != nil {
			log.Printf("[worker] failed to send record for %s:%d: %v", r.IP, r.Port, err)
		}
	}

	log.Println("[worker] completed scan iteration")
}

func runMasscan(path, target, ports string, rate int) ([]MasscanResult, error) {
	args := []string{
		"-p" + ports,
		target,
		fmt.Sprintf("--rate=%d", rate),
		"--wait", "0",
		"--open",
		"-oL", "-", // list output to stdout
	}
	cmd := exec.Command(path, args...)
	var out bytes.Buffer
	cmd.Stdout = &out
	cmd.Stderr = os.Stderr

	log.Printf("[worker] running masscan: %s %s", path, strings.Join(args, " "))
	if err := cmd.Run(); err != nil {
		return nil, err
	}

	var results []MasscanResult
	lines := strings.Split(out.String(), "\n")
	for _, line := range lines {
		line = strings.TrimSpace(line)
		if line == "" || strings.HasPrefix(line, "#") {
			continue
		}
		// Example: "open tcp 80 203.0.113.5"
		parts := strings.Fields(line)
		if len(parts) < 4 {
			continue
		}
		portStr := parts[2]
		ip := parts[3]
		var port int
		fmt.Sscanf(portStr, "%d", &port)
		results = append(results, MasscanResult{IP: ip, Port: port})
	}
	return results, nil
}

func enrichDevice(ctx context.Context, zgrabPath string, geoDB *geoip2.Reader, res MasscanResult) DeviceRecord {
	record := DeviceRecord{
		IP:          res.IP,
		Port:        res.Port,
		Protocol:    "tcp",
		ServiceType: classifyService(res.Port),
		DeviceType:  "Unknown",
		ThreatScore: 0.0,
		Tags:        []string{},
	}

	// zgrab2 banner grab for HTTP/HTTPS/CCTV-ish ports
	if shouldProbeBanner(res.Port) {
		banner := runZgrab(ctx, zgrabPath, res.IP, res.Port)
		record.Banner = banner
		if strings.Contains(strings.ToLower(banner), "rtsp") || strings.Contains(strings.ToLower(banner), "onvif") {
			record.DeviceType = "CCTV"
		}
	}

	// Simple RTSP probe for CCTV ports
	if res.Port == 554 {
		if rtspProbe(ctx, res.IP, res.Port) {
			record.DeviceType = "CCTV"
			record.Tags = append(record.Tags, "rtsp_open")
		}
	}

	// GeoIP enrichment
	if geoDB != nil {
		ip := net.ParseIP(res.IP)
		if ip != nil {
			if city, err := geoDB.City(ip); err == nil {
				record.GeoLat = city.Location.Latitude
				record.GeoLon = city.Location.Longitude
			}
		}
	}

	// Naive threat scoring: high ports + CCTV => higher score
	score := 0.0
	if record.DeviceType == "CCTV" {
		score += 0.4
	}
	if res.Port == 23 || res.Port == 3389 {
		score += 0.3
	}
	if record.Banner != "" && strings.Contains(strings.ToLower(record.Banner), "default password") {
		score += 0.3
	}
	if score > 1.0 {
		score = 1.0
	}
	record.ThreatScore = score
	return record
}

func runZgrab(ctx context.Context, path, ip string, port int) string {
	// Example using HTTP module on arbitrary port; zgrab2 supports many protocols.
	args := []string{
		"http",
		"--port", fmt.Sprintf("%d", port),
		"--timeout", "10",
		"--use-https=false",
		"--senders", "5",
		"--input-file", "-",
	}

	cmd := exec.CommandContext(ctx, path, args...)
	var out bytes.Buffer
	cmd.Stdout = &out
	cmd.Stderr = os.Stderr
	cmd.Stdin = strings.NewReader(ip + "\n")

	if err := cmd.Run(); err != nil {
		log.Printf("[worker] zgrab2 failed for %s:%d: %v", ip, port, err)
		return ""
	}

	// zgrab2 emits JSON lines; we pick the first.
	lines := strings.Split(out.String(), "\n")
	if len(lines) == 0 {
		return ""
	}
	var obj map[string]any
	if err := json.Unmarshal([]byte(lines[0]), &obj); err != nil {
		return ""
	}
	// Very basic extraction
	data, _ := json.Marshal(obj)
	return string(data)
}

func rtspProbe(ctx context.Context, ip string, port int) bool {
	addr := fmt.Sprintf("%s:%d", ip, port)
	d := net.Dialer{Timeout: 5 * time.Second}
	conn, err := d.DialContext(ctx, "tcp", addr)
	if err != nil {
		return false
	}
	defer conn.Close()
	// Send minimal RTSP OPTIONS request
	payload := fmt.Sprintf("OPTIONS rtsp://%s:%d/ RTSP/1.0\r\nCSeq: 1\r\n\r\n", ip, port)
	if _, err := conn.Write([]byte(payload)); err != nil {
		return false
	}
	buf := make([]byte, 256)
	n, _ := conn.Read(buf)
	if n <= 0 {
		return false
	}
	resp := strings.ToUpper(string(buf[:n]))
	return strings.Contains(resp, "RTSP")
}

func classifyService(port int) string {
	switch port {
	case 22:
		return "ssh"
	case 23:
		return "telnet"
	case 80:
		return "http"
	case 443:
		return "https"
	case 554:
		return "rtsp"
	case 3389:
		return "rdp"
	default:
		return "unknown"
	}
}

func shouldProbeBanner(port int) bool {
	switch port {
	case 80, 443, 8080, 554:
		return true
	default:
		return false
	}
}

func sendToBackend(baseURL string, rec DeviceRecord) error {
	payload, err := json.Marshal(rec)
	if err != nil {
		return err
	}
	url := strings.TrimRight(baseURL, "/") + "/scanner/ingest"
	req, err := http.NewRequest("POST", url, bytes.NewReader(payload))
	if err != nil {
		return err
	}
	req.Header.Set("Content-Type", "application/json")

	client := &http.Client{Timeout: 10 * time.Second}
	resp, err := client.Do(req)
	if err != nil {
		return err
	}
	defer resp.Body.Close()
	if resp.StatusCode >= 300 {
		return fmt.Errorf("backend responded with %s", resp.Status)
	}
	return nil
}

func getenv(key, def string) string {
	if v := os.Getenv(key); v != "" {
		return v
	}
	return def
}


