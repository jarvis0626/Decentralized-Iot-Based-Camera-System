# DICS Frontend

**Decentralized IoT & CCTV Security** - React Frontend Application

## Overview

This is the frontend application for the DICS (Decentralized IoT & CCTV Security) system. It provides a modern, enterprise-grade React interface for managing IoT device security, vulnerability scanning, and threat intelligence.

## Features

- **Dashboard**: Real-time security overview with risk distribution charts and top risky devices
- **Network Scanning**: Masscan, Nmap, and full scan capabilities
- **Device Management**: Comprehensive device listing with filtering and detailed views
- **WhatsApp Alerts**: Send alerts for high-risk devices via WhatsApp
- **AI Analytics** (Placeholder): ML-based risk predictions and anomaly detection
- **Threat Intelligence Mesh** (Placeholder): Blockchain-based trust scoring and peer network

## Tech Stack

- **React 18** with TypeScript
- **Vite** for build tooling
- **Tailwind CSS** for styling
- **React Router** for navigation
- **Axios** for API communication
- **Recharts** for data visualization
- **Lucide React** for icons

## Prerequisites

- Node.js 18+ and npm
- Backend API running on `http://localhost:9090` (or configure via environment variable)

## Installation

1. Install dependencies:

```bash
npm install
```

2. Configure API endpoint (optional):

Create a `.env` file in the root directory:

```env
VITE_API_BASE_URL=http://localhost:9090
```

If not set, defaults to `http://localhost:9090`.

## Development

Start the development server:

```bash
npm run dev
```

The application will be available at `http://localhost:3000`.

## Build

Build for production:

```bash
npm run build
```

Preview production build:

```bash
npm run preview
```

## Project Structure

```
src/
├── api/              # API client modules
│   ├── client.ts     # Axios instance configuration
│   ├── devices.ts    # Device API endpoints
│   ├── scan.ts       # Scanning API endpoints
│   ├── alerts.ts     # Alert API endpoints
│   ├── cve.ts        # CVE API endpoints
│   ├── summary.ts    # Summary/dashboard API
│   └── blockchain.ts # Blockchain API endpoints
├── components/       # Reusable UI components
│   ├── Layout.tsx
│   ├── Sidebar.tsx
│   ├── RiskBadge.tsx
│   ├── StatCard.tsx
│   ├── DataTable.tsx
│   ├── DeviceDetailModal.tsx
│   └── WhatsAppAlertButton.tsx
├── pages/            # Page components
│   ├── Dashboard.tsx
│   ├── Scan.tsx
│   ├── Devices.tsx
│   ├── Settings.tsx
│   ├── Analytics.tsx
│   └── ThreatMesh.tsx
├── types/            # TypeScript type definitions
│   └── index.ts
├── App.tsx           # Main app component with routing
├── main.tsx          # Application entry point
└── style.css         # Global styles with Tailwind
```

## API Integration

The frontend communicates with the Spring Boot backend via REST APIs. All API calls are abstracted in the `/src/api` directory.

### Key Endpoints Used

- `GET /api/devices` - List all devices
- `GET /api/devices/{id}` - Get device details
- `POST /api/devices/discover/auto` - Auto discovery
- `POST /api/scan/full?cidr=...` - Full network scan
- `GET /api/summary` - Dashboard summary
- `POST /api/alerts/whatsapp` - Send WhatsApp alert
- `GET /api/cve/{deviceId}` - Get CVEs for device

## Features in Detail

### Dashboard

- Real-time device statistics
- Risk distribution pie chart
- Top risky devices table
- Risk score bar chart
- WhatsApp alert button (shown when high-risk devices detected)

### Scan Page

- Multiple scan types: Auto, Nmap, Masscan, Full
- Real-time scan results
- Device details in results table

### Devices Page

- Searchable and filterable device list
- Risk level filtering
- Click device row to view detailed modal
- Device detail modal shows:
  - Basic information (IP, vendor, model, firmware)
  - Open ports table
  - CVE list with severity
  - Device snapshot (if available)
  - WhatsApp alert button for high-risk devices

### Settings Page

- WhatsApp alert configuration
- Notification preferences
- API endpoint configuration

### AI Analytics (Placeholder)

- ML vs Classical risk score comparison
- Vulnerability prediction charts
- Anomaly detection timeline
- Model upload and inference buttons (UI only)

### Threat Intelligence Mesh (Placeholder)

- Peer nodes dashboard
- Device reputation/trust scores
- Blockchain block submission
- Node status visualization

## WhatsApp Alert Integration

The WhatsApp alert feature allows sending alerts for high-risk devices. The button appears:

- On the dashboard when high-risk devices are detected
- In the device detail modal for high-risk devices

The backend endpoint `/api/alerts/whatsapp` accepts:

```json
{
  "phoneNumber": "+1234567890",
  "message": "Alert message text"
}
```

Currently, the backend logs the alert (implementation placeholder). To integrate with actual WhatsApp, configure Twilio or WhatsApp Business API in the backend.

## Environment Variables

- `VITE_API_BASE_URL` - Backend API base URL (default: `http://localhost:9090`)

## Browser Support

- Chrome/Edge (latest)
- Firefox (latest)
- Safari (latest)

## License

Proprietary - DICS Project

## Support

For issues or questions, contact the development team.

