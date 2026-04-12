# PowerShell script to set up model files for TensorFlow Serving wrapper

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "Setting up ML model files for TF Serving" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host ""

$baseDir = $PSScriptRoot
$artifactsDir = Join-Path $baseDir "models\vuln_predictor\1\artifacts"
$modelsDir = Join-Path $baseDir "models"

# Create directory structure
Write-Host "Creating directory structure..." -ForegroundColor Yellow
New-Item -ItemType Directory -Force -Path $artifactsDir | Out-Null
Write-Host "✓ Created: $artifactsDir" -ForegroundColor Green

# Copy and rename model files
Write-Host ""
Write-Host "Copying and renaming model files..." -ForegroundColor Yellow

$fileMappings = @{
    "lgb_malware_multiclass.pkl" = "model.pkl"
    "lgb_features_multiclass.pkl" = "features.pkl"
    "label_encoder_multiclass.pkl" = "label_encoder.pkl"
    "cat_mappings_multiclass.pkl" = "cat_mappings.pkl"
}

foreach ($entry in $fileMappings.GetEnumerator()) {
    $sourceFile = $entry.Key
    $destFile = $entry.Value
    $source = Join-Path $modelsDir $sourceFile
    $dest = Join-Path $artifactsDir $destFile
    
    if (Test-Path $source) {
        Copy-Item -Path $source -Destination $dest -Force
        Write-Host "✓ Copied: $sourceFile -> $destFile" -ForegroundColor Green
    } else {
        Write-Host "✗ Not found: $sourceFile" -ForegroundColor Red
    }
}

Write-Host ""
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "Setup complete!" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "You can now start the TF Serving wrapper:" -ForegroundColor Yellow
Write-Host "  python tf_serving_wrapper.py" -ForegroundColor White
Write-Host ""

