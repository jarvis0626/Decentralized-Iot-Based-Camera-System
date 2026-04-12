#!/bin/bash
# Bash script to set up model files for TensorFlow Serving wrapper

echo "=========================================="
echo "Setting up ML model files for TF Serving"
echo "=========================================="
echo ""

BASE_DIR="$(cd "$(dirname "$0")" && pwd)"
ARTIFACTS_DIR="$BASE_DIR/models/vuln_predictor/1/artifacts"
MODELS_DIR="$BASE_DIR/models"

# Create directory structure
echo "Creating directory structure..."
mkdir -p "$ARTIFACTS_DIR"
echo "✓ Created: $ARTIFACTS_DIR"

# Copy and rename model files
echo ""
echo "Copying and renaming model files..."

declare -A FILE_MAPPINGS=(
    ["lgb_malware_multiclass.pkl"]="model.pkl"
    ["lgb_features_multiclass.pkl"]="features.pkl"
    ["label_encoder_multiclass.pkl"]="label_encoder.pkl"
    ["cat_mappings_multiclass.pkl"]="cat_mappings.pkl"
)

for source_file in "${!FILE_MAPPINGS[@]}"; do
    dest_file="${FILE_MAPPINGS[$source_file]}"
    SOURCE="$MODELS_DIR/$source_file"
    DEST="$ARTIFACTS_DIR/$dest_file"
    
    if [ -f "$SOURCE" ]; then
        cp "$SOURCE" "$DEST"
        echo "✓ Copied: $source_file -> $dest_file"
    else
        echo "✗ Not found: $source_file"
    fi
done

echo ""
echo "=========================================="
echo "Setup complete!"
echo "=========================================="
echo ""
echo "You can now start the TF Serving wrapper:"
echo "  python tf_serving_wrapper.py"
echo ""

