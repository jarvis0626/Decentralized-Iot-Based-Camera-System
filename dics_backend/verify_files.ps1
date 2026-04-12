# PowerShell script to verify all Video Integrity Module files exist
# Run this script from the dics_backend directory

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "Video Integrity Module - File Verification" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

$basePath = $PSScriptRoot
$errors = @()
$success = 0
$total = 0

# Define all required files
$requiredFiles = @(
    # Models
    "src\main\java\com\dics\dics_backend\Model\VideoHashLog.java",
    
    # DTOs
    "src\main\java\com\dics\dics_backend\Dto\VideoMetadataDto.java",
    "src\main\java\com\dics\dics_backend\Dto\VerifyRequestDto.java",
    "src\main\java\com\dics\dics_backend\Dto\VerifyResponseDto.java",
    
    # Repositories
    "src\main\java\com\dics\dics_backend\Repo\VideoHashLogRepository.java",
    
    # Service Interfaces
    "src\main\java\com\dics\dics_backend\Service\VideoMetadataService.java",
    "src\main\java\com\dics\dics_backend\Service\CanonicalHashService.java",
    "src\main\java\com\dics\dics_backend\Service\BlockchainSubmitService.java",
    "src\main\java\com\dics\dics_backend\Service\BlockchainQueryService.java",
    "src\main\java\com\dics\dics_backend\Service\VideoIntegrityService.java",
    
    # Service Implementations
    "src\main\java\com\dics\dics_backend\Service\VideoMetadataServiceImpl.java",
    "src\main\java\com\dics\dics_backend\Service\CanonicalHashServiceImpl.java",
    "src\main\java\com\dics\dics_backend\Service\BlockchainSubmitServiceImpl.java",
    "src\main\java\com\dics\dics_backend\Service\BlockchainQueryServiceImpl.java",
    "src\main\java\com\dics\dics_backend\Service\VideoIntegrityServiceImpl.java",
    "src\main\java\com\dics\dics_backend\Service\ScheduledHashJob.java",
    
    # Controllers
    "src\main\java\com\dics\dics_backend\Controller\VerificationController.java",
    
    # Database Migration
    "src\main\resources\db\migration\V2__create_video_hash_log.sql",
    
    # Chaincode
    "chaincode\video-integrity\index.js",
    "chaincode\video-integrity\package.json"
)

Write-Host "Checking files..." -ForegroundColor Yellow
Write-Host ""

foreach ($file in $requiredFiles) {
    $total++
    $fullPath = Join-Path $basePath $file
    
    if (Test-Path $fullPath) {
        $size = (Get-Item $fullPath).Length
        Write-Host "[OK] " -ForegroundColor Green -NoNewline
        Write-Host $file -ForegroundColor White -NoNewline
        Write-Host " ($size bytes)" -ForegroundColor Gray
        $success++
    } else {
        Write-Host "[MISSING] " -ForegroundColor Red -NoNewline
        Write-Host $file -ForegroundColor White
        $errors += $file
    }
}

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "Summary" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "Total files: $total" -ForegroundColor White
Write-Host "Found: $success" -ForegroundColor Green
Write-Host "Missing: $($errors.Count)" -ForegroundColor $(if ($errors.Count -eq 0) { "Green" } else { "Red" })

if ($errors.Count -gt 0) {
    Write-Host ""
    Write-Host "Missing files:" -ForegroundColor Red
    foreach ($error in $errors) {
        Write-Host "  - $error" -ForegroundColor Red
    }
    Write-Host ""
    Write-Host "Please check if files were created correctly." -ForegroundColor Yellow
    exit 1
} else {
    Write-Host ""
    Write-Host "All files are present! ✓" -ForegroundColor Green
    Write-Host ""
    Write-Host "Next steps:" -ForegroundColor Cyan
    Write-Host "1. Refresh IntelliJ: Right-click project → Reload from Disk" -ForegroundColor White
    Write-Host "2. Or: File → Invalidate Caches → Invalidate and Restart" -ForegroundColor White
    Write-Host "3. Build project: Build → Rebuild Project" -ForegroundColor White
    exit 0
}

