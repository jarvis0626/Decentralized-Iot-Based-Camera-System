#!/usr/bin/env python3
"""
Convert LightGBM model to TensorFlow SavedModel format for TensorFlow Serving.

This script creates a TensorFlow SavedModel wrapper that loads the LightGBM model
and exposes it via TensorFlow Serving's standard API.
"""

import os
import sys
import joblib
import numpy as np
import pandas as pd
from pathlib import Path
import tensorflow as tf
from typing import Dict, Any

# Model paths
BASE_DIR = Path(__file__).parent.resolve()
MODEL_PATH = BASE_DIR / "models" / "lgb_malware_multiclass.pkl"
FEATURES_PATH = BASE_DIR / "models" / "lgb_features_multiclass.pkl"
LABEL_ENCODER_PATH = BASE_DIR / "models" / "label_encoder_multiclass.pkl"
CAT_MAP_PATH = BASE_DIR / "models" / "cat_mappings_multiclass.pkl"
OUTPUT_DIR = BASE_DIR / "models" / "vuln_predictor" / "1"

print(f"[INFO] Loading artifacts from {BASE_DIR}")

# Load all artifacts
if not MODEL_PATH.exists():
    raise FileNotFoundError(f"Model not found: {MODEL_PATH}")
if not FEATURES_PATH.exists():
    raise FileNotFoundError(f"Features not found: {FEATURES_PATH}")

model = joblib.load(MODEL_PATH)
features = joblib.load(FEATURES_PATH)
label_encoder = joblib.load(LABEL_ENCODER_PATH) if LABEL_ENCODER_PATH.exists() else None
cat_maps = joblib.load(CAT_MAP_PATH) if CAT_MAP_PATH.exists() else None

print(f"[INFO] Loaded model with {len(features)} features")
print(f"[INFO] Features: {features[:10]}...")  # Show first 10

# Create output directory
OUTPUT_DIR.mkdir(parents=True, exist_ok=True)

# Save artifacts for preprocessing (will be loaded by the wrapper)
ARTIFACTS_DIR = OUTPUT_DIR / "artifacts"
ARTIFACTS_DIR.mkdir(exist_ok=True)

# Save features list as JSON
import json
with open(ARTIFACTS_DIR / "features.json", "w") as f:
    json.dump(features, f)

# Save label encoder classes if available
if label_encoder is not None:
    with open(ARTIFACTS_DIR / "label_classes.json", "w") as f:
        json.dump(list(label_encoder.classes_), f)

# Save categorical mappings if available
if cat_maps is not None:
    # Convert numpy types to native Python types for JSON
    cat_maps_serializable = {}
    for k, v in cat_maps.items():
        if isinstance(v, dict):
            cat_maps_serializable[k] = {str(k2): int(v2) for k2, v2 in v.items()}
        else:
            cat_maps_serializable[k] = v
    with open(ARTIFACTS_DIR / "cat_mappings.json", "w") as f:
        json.dump(cat_maps_serializable, f)

# Save the model using joblib (will be loaded by the wrapper)
joblib.dump(model, ARTIFACTS_DIR / "model.pkl")
joblib.dump(features, ARTIFACTS_DIR / "features.pkl")
if label_encoder is not None:
    joblib.dump(label_encoder, ARTIFACTS_DIR / "label_encoder.pkl")
if cat_maps is not None:
    joblib.dump(cat_maps, ARTIFACTS_DIR / "cat_mappings.pkl")

print(f"[INFO] Saved artifacts to {ARTIFACTS_DIR}")

# Create TensorFlow SavedModel wrapper
class LightGBMWrapper(tf.Module):
    """TensorFlow wrapper for LightGBM model."""
    
    def __init__(self, artifacts_dir: Path):
        super().__init__()
        self.artifacts_dir = Path(artifacts_dir)
        self._model = None
        self._features = None
        self._label_encoder = None
        self._cat_maps = None
        self._load_artifacts()
    
    def _load_artifacts(self):
        """Load LightGBM model and preprocessing artifacts."""
        import joblib
        import json
        
        # Load model
        model_path = self.artifacts_dir / "model.pkl"
        if model_path.exists():
            self._model = joblib.load(model_path)
            print(f"[INFO] Loaded LightGBM model from {model_path}")
        
        # Load features
        features_path = self.artifacts_dir / "features.pkl"
        if features_path.exists():
            self._features = joblib.load(features_path)
        else:
            # Try JSON
            json_path = self.artifacts_dir / "features.json"
            if json_path.exists():
                with open(json_path) as f:
                    self._features = json.load(f)
        
        # Load label encoder
        le_path = self.artifacts_dir / "label_encoder.pkl"
        if le_path.exists():
            self._label_encoder = joblib.load(le_path)
        
        # Load categorical mappings
        cat_path = self.artifacts_dir / "cat_mappings.pkl"
        if cat_path.exists():
            self._cat_maps = joblib.load(cat_path)
    
    @tf.function(input_signature=[tf.TensorSpec(shape=[None, None], dtype=tf.float32, name="inputs")])
    def predict(self, inputs: tf.Tensor) -> Dict[str, tf.Tensor]:
        """
        Predict using LightGBM model.
        
        Args:
            inputs: Tensor of shape [batch_size, num_features] with feature values
            
        Returns:
            Dictionary with 'predictions' (class indices) and 'probabilities' (class probabilities)
        """
        # Convert to numpy
        inputs_np = inputs.numpy()
        
        # Convert to DataFrame with feature names
        if self._features is None:
            raise ValueError("Features not loaded")
        
        df = pd.DataFrame(inputs_np, columns=self._features[:inputs_np.shape[1]])
        
        # Ensure all features are present
        for f in self._features:
            if f not in df.columns:
                df[f] = 0.0
        
        # Reorder columns to match training
        df = df[self._features]
        
        # Predict
        if hasattr(self._model, "predict_proba"):
            probs = self._model.predict_proba(df)
        else:
            preds = self._model.predict(df)
            # Convert to probabilities (simplified)
            n_classes = len(np.unique(preds))
            probs = np.zeros((len(preds), n_classes))
            for i, p in enumerate(preds):
                probs[i, int(p)] = 1.0
        
        # Get predictions (class indices)
        predictions = np.argmax(probs, axis=1)
        
        # Convert back to TensorFlow tensors
        return {
            "predictions": tf.constant(predictions, dtype=tf.int64),
            "probabilities": tf.constant(probs, dtype=tf.float32)
        }

# Create the SavedModel
print(f"[INFO] Creating TensorFlow SavedModel at {OUTPUT_DIR}")

# Initialize wrapper
artifacts_path = OUTPUT_DIR / "artifacts"
wrapper = LightGBMWrapper(artifacts_path)

# Create a simple test input to trace the function
test_input = tf.zeros((1, len(features)), dtype=tf.float32)
_ = wrapper.predict(test_input)

# Save the model
tf.saved_model.save(
    wrapper,
    str(OUTPUT_DIR),
    signatures={
        "serving_default": wrapper.predict.get_concrete_function(
            tf.TensorSpec(shape=[None, len(features)], dtype=tf.float32, name="inputs")
        )
    }
)

print(f"[SUCCESS] Saved TensorFlow SavedModel to {OUTPUT_DIR}")
print(f"[INFO] Model is ready for TensorFlow Serving")
print(f"[INFO] Use model name: vuln_predictor")
print(f"[INFO] Version: 1")

