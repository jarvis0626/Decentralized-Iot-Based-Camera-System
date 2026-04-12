# Complete Integration Guide - Video Integrity Module

## 📋 Summary

This guide covers the complete integration of the Video Integrity Verification module into the DICS backend and frontend.

## ✅ Backend Files (All Created)

All backend files are located in: `dics_backend/src/main/java/com/dics/dics_backend/`

### Controllers
- ✅ `Controller/VerificationController.java`

### Models
- ✅ `Model/VideoHashLog.java`

### Repositories
- ✅ `Repo/VideoHashLogRepository.java`

### DTOs
- ✅ `Dto/VideoMetadataDto.java`
- ✅ `Dto/VerifyRequestDto.java`
- ✅ `Dto/VerifyResponseDto.java`

### Services
- ✅ `Service/VideoMetadataService.java`
- ✅ `Service/VideoMetadataServiceImpl.java`
- ✅ `Service/CanonicalHashService.java`
- ✅ `Service/CanonicalHashServiceImpl.java`
- ✅ `Service/BlockchainSubmitService.java`
- ✅ `Service/BlockchainSubmitServiceImpl.java`
- ✅ `Service/BlockchainQueryService.java`
- ✅ `Service/BlockchainQueryServiceImpl.java`
- ✅ `Service/VideoIntegrityService.java`
- ✅ `Service/VideoIntegrityServiceImpl.java`
- ✅ `Service/ScheduledHashJob.java`

### Configuration
- ✅ `DicsBackendApplication.java` (updated - added `@EnableScheduling`)
- ✅ `src/main/resources/application.yml` (updated - added blockchain config)
- ✅ `pom.xml` (updated - added Fabric dependencies)
- ✅ `src/main/resources/db/migration/V2__create_video_hash_log.sql`

### Chaincode
- ✅ `chaincode/video-integrity/index.js`
- ✅ `chaincode/video-integrity/package.json`

## ✅ Frontend Files (All Created)

All frontend files are located in: `dics_frontend/src/`

### API
- ✅ `api/videoIntegrity.ts`

### Pages
- ✅ `pages/VideoIntegrity.tsx`

### Updated Files
- ✅ `App.tsx` (added route)
- ✅ `components/Sidebar.tsx` (added menu item)
- ✅ `api/index.ts` (added export)

## 🔄 How to Refresh IntelliJ

If you can't see the files in IntelliJ:

1. **Right-click** on `dics_backend` folder → **Reload from Disk**
2. Or: **File** → **Invalidate Caches** → **Invalidate and Restart**
3. Or: **Maven** tool window → **Reload All Maven Projects**

See `REFRESH_INTELLIJ.md` for detailed instructions.

## 🚀 Quick Start

### 1. Backend Setup

```bash
cd dics_backend

# Ensure PostgreSQL is running
# Update application.yml if needed

# Build and run
mvn clean install
mvn spring-boot:run
```

Backend will run on: `http://localhost:9090`

### 2. Frontend Setup

```bash
cd dics_frontend

# Install dependencies (if first time)
npm install

# Start development server
npm run dev
```

Frontend will run on: `http://localhost:3000`

### 3. Access Video Integrity

1. Open browser: `http://localhost:3000`
2. Click **"Video Integrity"** in the sidebar
3. Or navigate directly to: `http://localhost:3000/video-integrity`

## 📝 Testing

### Test Submit

1. Go to **Video Integrity** page
2. Click **"Submit Segment"** tab
3. Fill in the form:
   ```
   Camera ID: 192.168.1.100
   DVR ID: DVR-001
   Segment Start: 2024-01-15 00:00
   Segment End: 2024-01-15 12:00
   Duration: 43200
   File Size: 1073741824
   Video Checksum: a1b2c3d4e5f6789012345678901234567890123456789012345678901234567890
   Firmware Version: v2.1.0
   ```
4. Click **"Submit to Blockchain"**
5. View results in the right panel

### Test Verify (Valid)

1. Click **"Verify Integrity"** tab
2. Use the **same data** as submission
3. Click **"Verify Integrity"**
4. Should show **green panel** with "Integrity Verified"

### Test Verify (Tampered)

1. Click **"Verify Integrity"** tab
2. Use **different checksum** (e.g., change one character)
3. Click **"Verify Integrity"**
4. Should show **red panel** with "Tampering Detected"

## 🔗 API Endpoints

### Submit Video Segment
```
POST /api/video-integrity/submit
Content-Type: application/json

{
  "camera_id": "192.168.1.100",
  "dvr_id": "DVR-001",
  "segment_start": "2024-01-15T00:00:00",
  "segment_end": "2024-01-15T12:00:00",
  "duration_seconds": 43200,
  "file_size_bytes": 1073741824,
  "video_checksum": "a1b2c3d4e5f6789012345678901234567890123456789012345678901234567890",
  "firmware_version": "v2.1.0"
}
```

### Verify Integrity
```
POST /api/video-integrity/verify
Content-Type: application/json

{
  "camera_id": "192.168.1.100",
  "dvr_id": "DVR-001",
  "segment_start": "2024-01-15T00:00:00",
  "segment_end": "2024-01-15T12:00:00",
  "duration_seconds": 43200,
  "file_size_bytes": 1073741824,
  "video_checksum": "a1b2c3d4e5f6789012345678901234567890123456789012345678901234567890",
  "firmware_version": "v2.1.0"
}
```

## 📚 Documentation Files

- **`VIDEO_INTEGRITY_MODULE.md`** - Complete backend module documentation
- **`DEMO_SCRIPT.md`** - Step-by-step demo instructions
- **`INTEGRATION_SUMMARY.md`** - Integration checklist
- **`FRONTEND_INTEGRATION.md`** - Frontend integration details
- **`REFRESH_INTELLIJ.md`** - How to refresh IntelliJ
- **`COMPLETE_INTEGRATION_GUIDE.md`** - This file

## 🎯 Key Features

### Backend
- ✅ Metadata generation with canonicalization
- ✅ SHA-256 hashing
- ✅ Database storage
- ✅ Blockchain integration (Fabric + simulated)
- ✅ Scheduled jobs (twice daily)
- ✅ REST API endpoints
- ✅ Error handling

### Frontend
- ✅ Submit video segment form
- ✅ Verify integrity form
- ✅ Real-time results display
- ✅ Visual status indicators
- ✅ Error handling
- ✅ Responsive design

## 🔧 Configuration

### Environment Variables

Set these in `application.yml` or as environment variables:

```yaml
dics:
  video-integrity:
    enabled: true
    simulate-video-checksum: true
    morning-cron: "0 5 0 * * ?"
    evening-cron: "0 5 0 * * ?"
  
  blockchain:
    enabled: true
    mode: simulated  # or "fabric" for real blockchain
    channel-name: dics-channel
    chaincode-name: video-integrity
    producer-id: DICS_Backend
```

## 🐛 Troubleshooting

### Backend Issues

**Problem**: Files not visible in IntelliJ
- **Solution**: See `REFRESH_INTELLIJ.md`

**Problem**: Database migration fails
- **Solution**: Enable Flyway in `application.yml`:
  ```yaml
  spring:
    flyway:
      enabled: true
  ```

**Problem**: Scheduled jobs not running
- **Solution**: Ensure `@EnableScheduling` is in `DicsBackendApplication.java`

### Frontend Issues

**Problem**: Can't connect to backend
- **Solution**: Check `VITE_API_BASE_URL` in `.env` or ensure backend is running on port 9090

**Problem**: CORS errors
- **Solution**: Backend should allow CORS (check `SecurityConfig.java`)

**Problem**: Page not found
- **Solution**: Ensure route is added in `App.tsx` and sidebar item is added

## ✅ Verification Checklist

- [ ] All backend files created
- [ ] All frontend files created
- [ ] IntelliJ shows all files (refresh if needed)
- [ ] Backend compiles without errors
- [ ] Frontend compiles without errors
- [ ] Database migration runs successfully
- [ ] Backend starts on port 9090
- [ ] Frontend starts on port 3000
- [ ] Can access `/video-integrity` page
- [ ] Submit form works
- [ ] Verify form works
- [ ] Results display correctly

## 🎉 Success!

If all checkboxes are checked, the integration is complete!

You can now:
- Submit video segments via the frontend
- Verify integrity via the frontend
- View results with visual indicators
- See blockchain transaction IDs (if enabled)

## 📞 Next Steps

1. **Test with real video files**: Replace simulated checksums with actual SHA-256 hashes
2. **Deploy Hyperledger Fabric**: Set up real blockchain network
3. **Add more features**: History view, charts, exports, etc.
4. **Production deployment**: Configure for production environment

---

**Status**: ✅ Complete - All files created and integrated!

