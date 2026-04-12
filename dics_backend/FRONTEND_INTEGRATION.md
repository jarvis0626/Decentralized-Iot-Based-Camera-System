# Frontend Integration - Video Integrity Module

## ✅ Files Created

### 1. API Client
- **`src/api/videoIntegrity.ts`** - API client for video integrity endpoints

### 2. Page Component
- **`src/pages/VideoIntegrity.tsx`** - Complete React page with submit and verify functionality

### 3. Updated Files
- **`src/App.tsx`** - Added `/video-integrity` route
- **`src/components/Sidebar.tsx`** - Added "Video Integrity" navigation item

## 🎨 Features

### Submit Tab
- Form to submit video segments
- Fields: Camera ID, DVR ID, Segment times, Duration, File size, Checksum, Firmware
- Real-time submission to backend
- Display of submission results (Hash Log ID, Canonical Hash, Blockchain TX ID)

### Verify Tab
- Form to verify video integrity
- Same fields as submit (for consistency)
- Real-time verification against stored hashes
- Visual indicators:
  - ✅ Green for valid/integrity confirmed
  - ❌ Red for tampered/integrity failed
- Display of stored hash vs computed hash comparison

## 🚀 Usage

### Access the Page
1. Start the frontend: `cd dics_frontend && npm run dev`
2. Navigate to: `http://localhost:3000/video-integrity`
3. Or click "Video Integrity" in the sidebar

### Submit a Video Segment
1. Click "Submit Segment" tab
2. Fill in the form:
   - Camera ID (required): e.g., `192.168.1.100`
   - DVR ID (optional): e.g., `DVR-001`
   - Segment Start/End (required): Use datetime picker
   - Duration (seconds): e.g., `43200` (12 hours)
   - File Size (bytes): e.g., `1073741824` (1 GB)
   - Video Checksum (required): SHA-256 hash (64 hex characters)
   - Firmware Version (optional): e.g., `v2.1.0`
3. Click "Submit to Blockchain"
4. View results in the right panel

### Verify Integrity
1. Click "Verify Integrity" tab
2. Fill in the same form with the video segment details
3. Click "Verify Integrity"
4. View results:
   - **Valid**: Green panel showing matching hashes
   - **Tampered**: Red panel showing mismatched hashes

## 📋 Example Data

### Morning Segment (00:00-12:00)
```
Camera ID: 192.168.1.100
DVR ID: DVR-001
Segment Start: 2024-01-15T00:00:00
Segment End: 2024-01-15T12:00:00
Duration: 43200 seconds
File Size: 1073741824 bytes
Video Checksum: a1b2c3d4e5f6789012345678901234567890123456789012345678901234567890
Firmware Version: v2.1.0
```

### Evening Segment (12:00-24:00)
```
Camera ID: 192.168.1.100
DVR ID: DVR-001
Segment Start: 2024-01-15T12:00:00
Segment End: 2024-01-15T23:59:59
Duration: 43199 seconds
File Size: 1073709056 bytes
Video Checksum: b2c3d4e5f6a7890123456789012345678901234567890123456789012345678901
Firmware Version: v2.1.0
```

## 🎯 UI Components

### Submit Tab
- Form with validation
- Loading state during submission
- Success panel with:
  - Status
  - Hash Log ID
  - Canonical Hash (full display)
  - Blockchain Transaction ID (if available)

### Verify Tab
- Form with validation
- Loading state during verification
- Result panel with:
  - Status (Valid/Tampered)
  - Message
  - Stored Hash
  - Computed Hash
  - Blockchain Transaction ID (if available)
  - Verification Timestamp

## 🔧 Integration with Backend

The frontend connects to:
- **POST** `/api/video-integrity/submit` - Submit video segment
- **POST** `/api/video-integrity/verify` - Verify integrity

Both endpoints expect the same `VideoMetadata` structure.

## 🎨 Styling

The component uses:
- Dark theme (consistent with existing DICS UI)
- Tailwind CSS classes
- Lucide React icons
- Responsive grid layout
- Color-coded status indicators

## 📱 Responsive Design

- Desktop: 2-column layout (form + results)
- Mobile: Single column (stacked)

## 🐛 Error Handling

- Network errors displayed in red alert box
- Form validation (required fields)
- Loading states prevent double submissions
- Clear error messages from backend

## ✨ Next Steps

To enhance the frontend:

1. **History View**: Show list of submitted segments
2. **Camera Selection**: Dropdown to select from discovered cameras
3. **File Upload**: Upload video file to compute checksum automatically
4. **Charts**: Visualize integrity verification trends
5. **Real-time Updates**: WebSocket for live verification status
6. **Export**: Download verification reports as PDF

## 🔗 Related Files

- Backend API: `src/main/java/com/dics/dics_backend/Controller/VerificationController.java`
- API Client: `src/api/videoIntegrity.ts`
- Page Component: `src/pages/VideoIntegrity.tsx`
- Navigation: `src/components/Sidebar.tsx`
- Routing: `src/App.tsx`

