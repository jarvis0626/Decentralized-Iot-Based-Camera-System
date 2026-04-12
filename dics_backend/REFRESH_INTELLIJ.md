# How to Refresh IntelliJ to See New Files

If you can't see the newly created files in IntelliJ, follow these steps:

## Quick Fix

1. **Right-click on the `dics_backend` folder** in the Project Explorer
2. Select **"Reload from Disk"** or **"Synchronize"**

## Alternative Methods

### Method 1: Invalidate Caches
1. **File** → **Invalidate Caches...**
2. Check **"Invalidate and Restart"**
3. Click **"Invalidate and Restart"**
4. IntelliJ will restart and re-index all files

### Method 2: Refresh Maven Project
1. Open **Maven** tool window (View → Tool Windows → Maven)
2. Click the **"Reload All Maven Projects"** button (circular arrow icon)
3. Or right-click on `pom.xml` → **Maven** → **Reload Project**

### Method 3: Manual File Refresh
1. **File** → **Settings** (or **Ctrl+Alt+S**)
2. Navigate to **Appearance & Behavior** → **System Settings**
3. Under **Project Opening**, ensure **"Reload project on changes in the build scripts"** is checked
4. Click **OK**

### Method 4: Re-import Project
1. **File** → **Close Project**
2. **File** → **Open**
3. Navigate to `d:\Downloads\CCTV\dics_backend`
4. Select the folder and click **OK**
5. IntelliJ will re-index everything

## Verify Files Are Present

After refreshing, you should see these new files:

### Controllers
- `src/main/java/com/dics/dics_backend/Controller/VerificationController.java`

### Models
- `src/main/java/com/dics/dics_backend/Model/VideoHashLog.java`

### Repositories
- `src/main/java/com/dics/dics_backend/Repo/VideoHashLogRepository.java`

### DTOs
- `src/main/java/com/dics/dics_backend/Dto/VideoMetadataDto.java`
- `src/main/java/com/dics/dics_backend/Dto/VerifyRequestDto.java`
- `src/main/java/com/dics/dics_backend/Dto/VerifyResponseDto.java`

### Services
- `src/main/java/com/dics/dics_backend/Service/VideoMetadataService.java`
- `src/main/java/com/dics/dics_backend/Service/VideoMetadataServiceImpl.java`
- `src/main/java/com/dics/dics_backend/Service/CanonicalHashService.java`
- `src/main/java/com/dics/dics_backend/Service/CanonicalHashServiceImpl.java`
- `src/main/java/com/dics/dics_backend/Service/BlockchainSubmitService.java`
- `src/main/java/com/dics/dics_backend/Service/BlockchainSubmitServiceImpl.java`
- `src/main/java/com/dics/dics_backend/Service/BlockchainQueryService.java`
- `src/main/java/com/dics/dics_backend/Service/BlockchainQueryServiceImpl.java`
- `src/main/java/com/dics/dics_backend/Service/VideoIntegrityService.java`
- `src/main/java/com/dics/dics_backend/Service/VideoIntegrityServiceImpl.java`
- `src/main/java/com/dics/dics_backend/Service/ScheduledHashJob.java`

### Database Migration
- `src/main/resources/db/migration/V2__create_video_hash_log.sql`

### Chaincode
- `chaincode/video-integrity/index.js`
- `chaincode/video-integrity/package.json`

## If Files Still Don't Appear

1. **Check File System**: Open Windows Explorer and verify files exist at:
   - `d:\Downloads\CCTV\dics_backend\src\main\java\com\dics\dics_backend\...`

2. **Check .gitignore**: Ensure files aren't being ignored (they shouldn't be)

3. **Check Project Structure**: 
   - **File** → **Project Structure** (Ctrl+Alt+Shift+S)
   - Under **Modules**, ensure `dics_backend` is listed
   - Check **Sources** tab to ensure `src/main/java` is marked as Sources

4. **Rebuild Project**:
   - **Build** → **Rebuild Project**

## Frontend Files

The frontend files are in a separate directory:
- `d:\Downloads\CCTV\dics_frontend\src\api\videoIntegrity.ts`
- `d:\Downloads\CCTV\dics_frontend\src\pages\VideoIntegrity.tsx`

To see these in IntelliJ:
1. **File** → **Open**
2. Navigate to `d:\Downloads\CCTV\dics_frontend`
3. Open as a separate project, or
4. Use **File** → **Open Recent** to switch between projects

## Still Having Issues?

1. **Check IntelliJ Logs**: Help → Show Log in Explorer
2. **Check for Errors**: Look for red underlines or error messages
3. **Restart IntelliJ**: Sometimes a simple restart fixes indexing issues

