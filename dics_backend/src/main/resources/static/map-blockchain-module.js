/**
 * Map & Blockchain Flow Module
 * 
 * Provides:
 * - Canonical JSON hashing (exact parity with backend)
 * - Mapbox map integration
 * - Real-time blockchain flow visualization
 * - WebSocket integration for blockchain events
 */

// ============================================================================
// CANONICAL JSON & HASHING (Exact parity with backend)
// ============================================================================

/**
 * Canonical JSON function - EXACTLY matches backend CanonicalJsonUtil
 * 
 * Rules:
 * - Objects: keys sorted lexicographically (Unicode codepoint order)
 * - Arrays: order preserved, each element canonicalized
 * - Primitives: JSON semantics preserved
 * - Output: no extraneous whitespace
 */
function toCanonicalJson(value) {
    if (value === null || value === undefined) {
        return "null";
    }

    // Handle primitives
    if (typeof value === "string") {
        return JSON.stringify(value);
    }
    if (typeof value === "number" || typeof value === "boolean") {
        return JSON.stringify(value);
    }

    // Handle arrays
    if (Array.isArray(value)) {
        const canonicalElements = value.map(item => {
            const canonical = toCanonicalJson(item);
            // Parse back to get proper JSON formatting
            return JSON.parse(canonical);
        });
        return JSON.stringify(canonicalElements);
    }

    // Handle objects
    if (typeof value === "object") {
        const sortedKeys = Object.keys(value).sort(); // Lexicographic sort
        const sortedObj = {};
        for (const key of sortedKeys) {
            const canonicalValue = toCanonicalJson(value[key]);
            sortedObj[key] = JSON.parse(canonicalValue);
        }
        return JSON.stringify(sortedObj);
    }

    return JSON.stringify(value);
}

/**
 * SHA-256 hash using Web Crypto API
 * Returns lowercase hex string (64 chars) - matches backend
 */
async function sha256Hex(input) {
    const encoder = new TextEncoder();
    const data = encoder.encode(input);
    const hashBuffer = await crypto.subtle.digest("SHA-256", data);
    const hashArray = Array.from(new Uint8Array(hashBuffer));
    return hashArray.map(b => b.toString(16).padStart(2, "0")).join("");
}

/**
 * Compute canonical hash (canonical JSON + SHA-256)
 */
async function computeCanonicalHash(data) {
    const canonicalJson = toCanonicalJson(data);
    return await sha256Hex(canonicalJson);
}

// ============================================================================
// TEST VECTORS (for verification)
// ============================================================================

const TEST_VECTORS = [
    {
        name: "Simple object",
        input: { "b": 2, "a": 1 },
        expectedCanonical: '{"a":1,"b":2}',
        expectedHash: "3f2c5b2c4e3a8e5f6d7c8b9a0e1f2a3b4c5d6e7f8a9b0c1d2e3f4a5b6c7d8e9" // Placeholder - compute actual
    },
    {
        name: "Nested object",
        input: { "z": { "b": 2, "a": 1 }, "a": 1 },
        expectedCanonical: '{"a":1,"z":{"a":1,"b":2}}',
        expectedHash: "" // Placeholder
    },
    {
        name: "Array with objects",
        input: [{ "b": 2, "a": 1 }, { "d": 4, "c": 3 }],
        expectedCanonical: '[{"a":1,"b":2},{"c":3,"d":4}]',
        expectedHash: "" // Placeholder
    },
    {
        name: "Complex nested",
        input: {
            "camera_id": "CAM-001",
            "metadata": { "version": "1.0", "type": "video" },
            "timestamp": "2024-01-15T00:00:00Z"
        },
        expectedCanonical: '{"camera_id":"CAM-001","metadata":{"type":"video","version":"1.0"},"timestamp":"2024-01-15T00:00:00Z"}',
        expectedHash: "" // Placeholder
    },
    {
        name: "Empty object",
        input: {},
        expectedCanonical: '{}',
        expectedHash: "44136fa355b3678a1146ad16f7e8649e94fb4fc21fe77e8310c060f61caaff8a" // SHA-256 of "{}"
    }
];

// ============================================================================
// MAPBOX & MAP INTEGRATION
// ============================================================================

let mapInstance = null;
let mapboxToken = null;
let deviceMarkers = new Map();
let blockchainFlowEntries = [];

/**
 * Initialize Mapbox map
 */
async function initMapbox() {
    // Get Mapbox token from backend config
    try {
        const configResponse = await fetch("/api/config");
        const config = await configResponse.json();
        
        // Get token from config, window variable, or use default
        mapboxToken = window.__MAPBOX_KEY__ || config.mapbox_token || config.mapbox_public_key_hint || 
                     "pk.eyJ1IjoiYW5zb25hbnRvbnk3ODkiLCJhIjoiY21pMjFtbXkzMWNrbDJrc2NwZGZzeHJmMiJ9.AEyzXXHilFWd0rzCkOSXWA";
        
        // If token is a hint (contains "..."), use the default token
        if (mapboxToken && mapboxToken.includes("...")) {
            mapboxToken = "pk.eyJ1IjoiYW5zb25hbnRvbnk3ODkiLCJhIjoiY21pMjFtbXkzMWNrbDJrc2NwZGZzeHJmMiJ9.AEyzXXHilFWd0rzCkOSXWA";
        }
        
        if (!mapboxToken || !mapboxToken.startsWith("pk.")) {
            console.warn("Mapbox token not available, using demo mode");
            initDemoMap();
            return;
        }
        
        console.log("Using Mapbox token (first 10 chars):", mapboxToken.substring(0, 10) + "...");
    } catch (e) {
        console.error("Failed to load Mapbox config:", e);
        // Use default token on error
        mapboxToken = "pk.eyJ1IjoiYW5zb25hbnRvbnk3ODkiLCJhIjoiY21pMjFtbXkzMWNrbDJrc2NwZGZzeHJmMiJ9.AEyzXXHilFWd0rzCkOSXWA";
        console.log("Using default Mapbox token due to config error");
    }

    // Mapbox GL JS should already be loaded in HTML, but check anyway
    if (typeof mapboxgl === "undefined") {
        console.warn("Mapbox GL JS not found, waiting for it to load...");
        // Wait a bit for script to load
        setTimeout(() => {
            if (typeof mapboxgl !== "undefined") {
                setupMapbox();
            } else {
                console.error("Mapbox GL JS failed to load");
                initDemoMap();
            }
        }, 1000);
    } else {
        setupMapbox();
    }
}

function setupMapbox() {
    if (typeof mapboxgl === "undefined") {
        console.error("Mapbox GL JS not loaded");
        initDemoMap();
        return;
    }
    
    // Try dashboard map container first, fallback to mapbox-container
    const containerId = document.getElementById("dashboard-map-container") ? "dashboard-map-container" : "mapbox-container";
    
    mapboxgl.accessToken = mapboxToken;
    mapInstance = new mapboxgl.Map({
        container: containerId,
        style: "mapbox://styles/mapbox/dark-v11",
        center: [0, 20],
        zoom: 2
    });

    mapInstance.on("load", () => {
        console.log("Mapbox map loaded successfully");
        loadMapDevices();
    });
    
    mapInstance.on("error", (e) => {
        console.error("Mapbox error:", e);
        initDemoMap();
    });
}

function initDemoMap() {
    // Use Leaflet or simple canvas-based map for demo
    const container = document.getElementById("dashboard-map-container") || document.getElementById("mapbox-container");
    if (!container) return;
    
    container.innerHTML = `
        <div style="width: 100%; height: 100%; background: #1a1a2e; display: flex; align-items: center; justify-content: center; color: #fff;">
            <div style="text-align: center;">
                <p>Demo Map Mode</p>
                <p style="font-size: 0.8em; opacity: 0.7;">Mapbox token not configured</p>
                <p style="font-size: 0.8em; opacity: 0.7;">Set MAPBOX_TOKEN in .env to enable</p>
            </div>
        </div>
    `;
}

/**
 * Load devices from API and display on map
 */
async function loadMapDevices() {
    try {
        const response = await fetch("/api/map/devices?source=all&min_risk=0");
        const geojson = await response.json();
        
        if (!mapInstance) {
            // Demo mode - just show count
            const container = document.getElementById("dashboard-map-container") || document.getElementById("mapbox-container");
            if (container) {
                container.innerHTML = `
                    <div style="width: 100%; height: 100%; background: #1a1a2e; display: flex; align-items: center; justify-content: center; color: #fff;">
                        <div style="text-align: center;">
                            <p>${geojson.features.length} devices found</p>
                            <p style="font-size: 0.8em; opacity: 0.7;">Mapbox required for visualization</p>
                        </div>
                    </div>
                `;
            }
            return;
        }

        // Clear existing markers
        deviceMarkers.forEach(marker => marker.remove());
        deviceMarkers.clear();

        // Add markers for each device
        geojson.features.forEach(feature => {
            const props = feature.properties;
            const [lon, lat] = feature.geometry.coordinates;
            
            const color = props.risk_score >= 75 ? "#ef4444" : 
                         props.risk_score >= 45 ? "#f59e0b" : "#10b981";
            
            const el = document.createElement("div");
            el.className = "device-marker";
            el.style.width = "12px";
            el.style.height = "12px";
            el.style.borderRadius = "50%";
            el.style.backgroundColor = color;
            el.style.border = "2px solid #fff";
            el.style.cursor = "pointer";
            
            const marker = new mapboxgl.Marker(el)
                .setLngLat([lon, lat])
                .setPopup(new mapboxgl.Popup().setHTML(`
                    <div style="padding: 0.5rem;">
                        <strong>${props.ip}</strong><br>
                        Risk: ${props.risk_score || "N/A"}<br>
                        Status: ${props.blockchain_status || "pending"}<br>
                        ${props.tx_id ? `TX: ${props.tx_id.substring(0, 16)}...` : ""}
                    </div>
                `))
                .addTo(mapInstance);
            
            marker.getElement().addEventListener("click", () => {
                showDeviceDetail(props.device_id);
            });
            
            deviceMarkers.set(props.device_id, marker);
        });
    } catch (e) {
        console.error("Failed to load map devices:", e);
    }
}

// ============================================================================
// BLOCKCHAIN FLOW VISUALIZATION
// ============================================================================

let blockchainFlowEntries = [];
let liveFlowMode = true;

/**
 * Add a blockchain flow entry (timeline item)
 */
function addBlockchainFlowEntry(entry) {
    blockchainFlowEntries.push(entry);
    renderBlockchainFlow();
    
    if (liveFlowMode) {
        const container = document.getElementById("dashboard-blockchain-flow") || document.getElementById("blockchain-flow-container");
        if (container) {
            container.scrollTop = container.scrollHeight;
        }
    }
}

/**
 * Render blockchain flow timeline
 */
function renderBlockchainFlow() {
    const container = document.getElementById("dashboard-blockchain-flow") || document.getElementById("blockchain-flow-container");
    if (!container) return;
    
    container.innerHTML = blockchainFlowEntries.map((entry, idx) => {
        const steps = [
            { icon: "💾", label: "SD Card", active: true },
            { icon: "📱", label: "Edge Agent", active: entry.edgeSubmitted },
            { icon: "🖥️", label: "Backend", active: entry.backendReceived },
            { icon: "🔐", label: "Hash Computed", active: entry.hashComputed, hash: entry.hash },
            { icon: "⛓️", label: "Blockchain", active: entry.blockchainSubmitted, txId: entry.txId },
            { icon: "✅", label: "Confirmed", active: entry.confirmed, confirmations: entry.confirmations }
        ];
        
        return `
            <div class="flow-entry" data-entry-id="${idx}">
                <div class="flow-timeline">
                    ${steps.map(step => `
                        <div class="flow-step ${step.active ? "active" : ""}">
                            <div class="flow-icon">${step.icon}</div>
                            <div class="flow-label">${step.label}</div>
                            ${step.hash ? `<div class="flow-hash">${step.hash.substring(0, 8)}...</div>` : ""}
                            ${step.txId ? `<div class="flow-txid">${step.txId.substring(0, 16)}...</div>` : ""}
                            ${step.confirmations ? `<div class="flow-confirmations">${step.confirmations.length} peers</div>` : ""}
                        </div>
                    `).join("")}
                </div>
                <div class="flow-metadata">
                    <span>Device: ${entry.deviceId}</span>
                    <span>Time: ${new Date(entry.timestamp).toLocaleTimeString()}</span>
                </div>
            </div>
        `;
    }).join("");
}

// ============================================================================
// WEBSOCKET INTEGRATION
// ============================================================================

let blockchainWebSocket = null;
let stompClient = null;

/**
 * Connect to blockchain WebSocket
 */
function connectBlockchainWebSocket() {
    if (typeof SockJS === "undefined" || typeof Stomp === "undefined") {
        console.warn("WebSocket libraries not loaded - blockchain events will be handled by main WebSocket connection");
        return;
    }
    
    // Check if main WebSocket is already connected (from blockchain-ui.html)
    if (window.stompClient && window.stompClient.connected) {
        console.log("Using existing WebSocket connection for blockchain events");
        window.stompClient.subscribe("/topic/blockchain", (message) => {
            const event = JSON.parse(message.body);
            handleBlockchainEvent(event);
        });
        return;
    }
    
    // Otherwise create new connection
    const socket = new SockJS("/ws");
    stompClient = Stomp.over(socket);
    
    stompClient.connect({}, () => {
        console.log("Connected to blockchain WebSocket");
        
        // Subscribe to blockchain events
        stompClient.subscribe("/topic/blockchain", (message) => {
            const event = JSON.parse(message.body);
            handleBlockchainEvent(event);
        });
    }, (error) => {
        console.error("WebSocket connection error:", error);
    });
}

/**
 * Handle blockchain WebSocket events (exported for external use)
 */
function handleBlockchainEvent(event) {
    switch (event.type) {
        case "tx_submitted":
            addBlockchainFlowEntry({
                deviceId: event.device_id,
                edgeSubmitted: true,
                backendReceived: true,
                hashComputed: true,
                hash: event.hash,
                blockchainSubmitted: true,
                txId: event.tx_id,
                confirmed: false,
                timestamp: event.submitted_at
            });
            break;
            
        case "tx_confirmed":
            // Update existing entry
            const entry = blockchainFlowEntries.find(e => e.txId === event.tx_id);
            if (entry) {
                entry.confirmed = true;
                entry.confirmations = event.confirmations;
                renderBlockchainFlow();
            }
            break;
            
        case "new_block":
            // Add block to embedded chain list
            addBlockToChainList(event);
            break;
    }
}

/**
 * Add block to embedded chain list
 */
function addBlockToChainList(block) {
    const container = document.getElementById("dashboard-blockchain-blocks") || document.getElementById("blockchain-chain-list");
    if (!container) return;
    
    const blockEl = document.createElement("div");
    blockEl.className = "chain-block";
    blockEl.innerHTML = `
        <div class="chain-block-header">
            <span>Block #${block.block_index}</span>
            <span class="chain-block-time">${new Date(block.timestamp).toLocaleTimeString()}</span>
        </div>
        <div class="chain-block-hash">${block.block_hash.substring(0, 16)}...</div>
        <div class="chain-block-tx">TX: ${block.tx_id ? block.tx_id.substring(0, 16) + "..." : "N/A"}</div>
    `;
    
    container.insertBefore(blockEl, container.firstChild);
    
    // Keep only last 20 blocks
    while (container.children.length > 20) {
        container.removeChild(container.lastChild);
    }
    
    // Animate new block
    blockEl.style.animation = "slideIn 0.3s ease-out";
}

// ============================================================================
// DEVICE DETAIL DRAWER
// ============================================================================

async function showDeviceDetail(deviceId) {
    try {
        // Use the blockchain-specific endpoint that includes timeline
        const response = await fetch(`/api/map/device/${deviceId}`);
        const data = await response.json();
        
        const drawer = document.getElementById("device-detail-drawer");
        if (!drawer) return;
        
        drawer.innerHTML = `
            <div class="drawer-header">
                <h3>Device Details</h3>
                <button onclick="closeDeviceDetail()">×</button>
            </div>
            <div class="drawer-body">
                <h4>Metadata</h4>
                <pre>${JSON.stringify(data.device, null, 2)}</pre>
                
                <h4>Blockchain Timeline</h4>
                <div class="timeline">
                    ${data.blockchain_timeline.map(entry => `
                        <div class="timeline-entry">
                            <div class="timeline-time">${new Date(entry.timestamp).toLocaleString()}</div>
                            <div class="timeline-hash">Hash: ${entry.canonical_hash.substring(0, 16)}...</div>
                            <div class="timeline-tx">TX: ${entry.tx_id || "Pending"}</div>
                        </div>
                    `).join("")}
                </div>
                
                <button class="btn btn-primary" onclick="verifyDeviceNow('${deviceId}')">Verify Now</button>
            </div>
        `;
        
        drawer.classList.add("active");
    } catch (e) {
        console.error("Failed to load device detail:", e);
    }
}

function closeDeviceDetail() {
    const drawer = document.getElementById("device-detail-drawer");
    if (drawer) {
        drawer.classList.remove("active");
    }
}

async function verifyDeviceNow(deviceId) {
    // Implementation for verification
    console.log("Verifying device:", deviceId);
}

// ============================================================================
// INITIALIZATION
// ============================================================================

function initMapBlockchainModule() {
    console.log("Initializing Map & Blockchain Flow Module");
    
    // Initialize map
    initMapbox();
    
    // Connect WebSocket (or use existing connection)
    setTimeout(() => {
        if (window.stompClient && window.stompClient.connected) {
            console.log("Using existing WebSocket for blockchain events");
            window.stompClient.subscribe("/topic/blockchain", (message) => {
                const event = JSON.parse(message.body);
                handleBlockchainEvent(event);
            });
        } else {
            connectBlockchainWebSocket();
        }
    }, 1000);
    
    // Load initial data
    setTimeout(() => loadMapDevices(), 1000);
    
    // Set up refresh interval
    setInterval(loadMapDevices, 30000); // Every 30 seconds
}

// Export for use in main HTML
window.MapBlockchainModule = {
    init: initMapBlockchainModule,
    toCanonicalJson,
    sha256Hex,
    computeCanonicalHash,
    TEST_VECTORS,
    loadMapDevices,
    handleBlockchainEvent,
    renderBlockchainFlow,
    get mapInstance() { return mapInstance; },
    set mapInstance(val) { mapInstance = val; },
    get deviceMarkers() { return deviceMarkers; },
    get blockchainFlowEntries() { return blockchainFlowEntries; },
    set blockchainFlowEntries(val) { blockchainFlowEntries = val; },
    get liveFlowMode() { return liveFlowMode; },
    set liveFlowMode(val) { liveFlowMode = val; }
};
