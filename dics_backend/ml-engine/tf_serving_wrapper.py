#!/usr/bin/env python3
"""
TensorFlow Serving-compatible wrapper for LightGBM model.

This module provides a REST API that mimics TensorFlow Serving's /v1/models/{model}:predict endpoint.
It loads the LightGBM model and preprocessing artifacts, and serves predictions via HTTP.
"""

import os
import sys
import json
import joblib
import numpy as np
import pandas as pd
from pathlib import Path
from typing import Dict, List, Any, Optional
from flask import Flask, request, jsonify
import traceback

# Configuration
BASE_DIR = Path(__file__).parent.resolve()
ARTIFACTS_DIR = BASE_DIR / "models" / "vuln_predictor" / "1" / "artifacts"
MODEL_NAME = "vuln_predictor"

app = Flask(__name__)

# Global model and artifacts
_model = None
_features = None
_label_encoder = None
_cat_maps = None

def load_model():
    """Load LightGBM model and preprocessing artifacts."""
    global _model, _features, _label_encoder, _cat_maps
    
    try:
        # Load model
        model_path = ARTIFACTS_DIR / "model.pkl"
        if model_path.exists():
            _model = joblib.load(model_path)
            print(f"[INFO] Loaded model from {model_path}")
        else:
            raise FileNotFoundError(f"Model not found: {model_path}")
        
        # Load features
        features_path = ARTIFACTS_DIR / "features.pkl"
        if features_path.exists():
            features_data = joblib.load(features_path)
            # Ensure it's a list (not numpy array)
            if isinstance(features_data, np.ndarray):
                _features = features_data.tolist()
            elif isinstance(features_data, (list, tuple)):
                _features = list(features_data)
            else:
                _features = [str(f) for f in features_data]  # Convert to list of strings
        else:
            json_path = ARTIFACTS_DIR / "features.json"
            if json_path.exists():
                with open(json_path) as f:
                    _features = json.load(f)
            else:
                raise FileNotFoundError("Features file not found")
        
        # Ensure _features is a plain Python list
        if not isinstance(_features, list):
            _features = list(_features)
        
        # Load label encoder
        le_path = ARTIFACTS_DIR / "label_encoder.pkl"
        if le_path.exists():
            _label_encoder = joblib.load(le_path)
        
        # Load categorical mappings
        cat_path = ARTIFACTS_DIR / "cat_mappings.pkl"
        if cat_path.exists():
            _cat_maps = joblib.load(cat_path)
        
        print(f"[INFO] Model loaded successfully. Features: {len(_features)}")
        return True
    except Exception as e:
        print(f"[ERROR] Failed to load model: {e}")
        traceback.print_exc()
        return False

def apply_cat_mappings(df: pd.DataFrame, cat_maps: dict) -> pd.DataFrame:
    """Apply categorical mappings to DataFrame."""
    if cat_maps is None:
        return df
    df = df.copy()
    # Convert df.columns to list to avoid numpy array boolean ambiguity
    df_columns_list = list(df.columns)
    for c, mp in cat_maps.items():
        if c not in df_columns_list:
            df[c] = 0
        else:
            df[c] = df[c].fillna("Unknown").astype(str).map(mp).fillna(0).astype(int)
    return df

def ensure_numeric(X: pd.DataFrame) -> pd.DataFrame:
    """Ensure all columns are numeric."""
    X = X.copy()
    for col in X.columns:
        if X[col].dtype == object:
            vals = pd.to_numeric(X[col], errors="coerce")
            if vals.notna().sum() > 0:
                X[col] = vals.fillna(0)
            else:
                codes, _ = pd.factorize(X[col].astype(str))
                X[col] = codes
        elif X[col].dtype == bool:
            X[col] = X[col].astype(int)
    return X.fillna(0.0).astype(float)

def preprocess_features(instances: List[Any]) -> pd.DataFrame:
    """Preprocess features to match training format.
    
    Handles both formats:
    1. List of lists: [[1.0, 2.0, ...], ...]  (from Java backend)
    2. List of dicts: [{"feature1": 1.0, ...}, ...]  (from Python clients)
    """
    # Check if instances is list of lists (numeric arrays)
    is_list_of_lists = False
    if instances and len(instances) > 0:
        first_item = instances[0]
        if isinstance(first_item, (list, tuple)) and len(first_item) > 0:
            # Check if first element is numeric (not dict/string)
            try:
                first_val = first_item[0]
                # Use numpy's number type check to avoid ambiguity
                if isinstance(first_val, (int, float)) or (hasattr(np, 'number') and isinstance(first_val, np.number)):
                    is_list_of_lists = True
            except (IndexError, TypeError):
                pass
    
    if is_list_of_lists:
        # Format: List of lists (feature vectors from Java backend)
        # Convert to DataFrame with feature names as columns
        # Convert _features to list first to avoid numpy array boolean ambiguity
        features_list = None
        if _features is not None:
            if isinstance(_features, np.ndarray):
                features_list = _features.tolist()
            elif isinstance(_features, (list, tuple)):
                features_list = list(_features)
            else:
                features_list = list(_features)
        
        if features_list is not None and len(features_list) > 0:
            # Ensure all vectors have same length - match to model's expected feature count
            max_features = len(features_list)
            normalized_instances = []
            for instance in instances:
                # Convert to list, handling numpy arrays and other types
                try:
                    if hasattr(instance, 'tolist'):  # numpy array
                        vec = instance.tolist()
                    elif isinstance(instance, (list, tuple)):
                        vec = list(instance)
                    else:
                        vec = [float(instance)]
                except (TypeError, ValueError):
                    # Fallback: try to convert each element
                    vec = [float(x) for x in instance] if hasattr(instance, '__iter__') else [float(instance)]
                
                # Ensure vec is a plain Python list of numbers (not numpy arrays)
                # Convert each element carefully to avoid numpy array boolean ambiguity
                clean_vec = []
                for x in vec:
                    try:
                        if isinstance(x, np.ndarray):
                            # Convert numpy array to float
                            clean_vec.append(float(x.item()) if x.size == 1 else float(x[0]) if x.size > 0 else 0.0)
                        elif isinstance(x, (list, tuple)):
                            # Convert list/tuple to float
                            clean_vec.append(float(x[0]) if len(x) > 0 else 0.0)
                        else:
                            # Direct conversion
                            clean_vec.append(float(x))
                    except (TypeError, ValueError, IndexError):
                        clean_vec.append(0.0)
                vec = clean_vec
                
                # Pad or truncate to match feature count exactly
                vec_len = len(vec)
                if vec_len < max_features:
                    vec.extend([0.0] * (max_features - vec_len))
                elif vec_len > max_features:
                    vec = vec[:max_features]
                
                normalized_instances.append(vec)
        
            # Create DataFrame with feature names as columns
            if len(normalized_instances) > 0:
                num_cols = len(normalized_instances[0])
                if num_cols == max_features:
                    # Perfect match - use feature names
                    df = pd.DataFrame(normalized_instances, columns=features_list)
                elif num_cols > 0:
                    # Mismatch - truncate or pad feature names
                    if len(features_list) >= num_cols:
                        df = pd.DataFrame(normalized_instances, columns=features_list[:num_cols])
                    else:
                        # Not enough feature names, pad with generic names
                        cols = features_list + [f"feature_{i}" for i in range(len(features_list), num_cols)]
                        df = pd.DataFrame(normalized_instances, columns=cols[:num_cols])
                else:
                    raise ValueError(f"Empty feature vectors after normalization")
            else:
                raise ValueError("No instances after normalization")
        else:
            # No feature names available, create DataFrame without column names
            df = pd.DataFrame(instances)
    else:
        # Format: List of dicts
        df = pd.DataFrame(instances)
    
    # Apply categorical mappings
    if _cat_maps is not None:
        df = apply_cat_mappings(df, _cat_maps)
    
    # Ensure all required features are present
    # Convert _features to list first to avoid numpy array boolean ambiguity
    features_list = None
    if _features is not None:
        if isinstance(_features, np.ndarray):
            features_list = _features.tolist()
        elif isinstance(_features, (list, tuple)):
            features_list = list(_features)
        else:
            features_list = list(_features)
    
    if features_list is not None and len(features_list) > 0:
        # Convert df.columns to list to avoid any numpy array issues
        df_columns_list = list(df.columns)
        
        for f in features_list:
            if f not in df_columns_list:
                df[f] = 0.0
        
        # Reorder to match training order (only if we have feature names)
        missing_features = [f for f in features_list if f not in df_columns_list]
        if missing_features and len(missing_features) > 0:
            for f in missing_features:
                df[f] = 0.0
        
        # Only reorder if we have all features
        df_cols_len = int(len(df_columns_list))  # Ensure Python int
        features_len = int(len(features_list))  # Ensure Python int
        
        if df_cols_len >= features_len:
            df = df[features_list]
        else:
            print(f"[WARNING] DataFrame has {df_cols_len} columns but model expects {features_len}")
            # Add missing columns
            for f in features_list:
                if f not in df_columns_list:
                    df[f] = 0.0
            df = df[features_list]
    
    # Ensure numeric
    df = ensure_numeric(df)
    
    # Final validation
    if df.empty:
        raise ValueError("DataFrame is empty after preprocessing")
    
    # Convert _features to list to avoid numpy array issues
    features_list = None
    if _features is not None:
        if isinstance(_features, np.ndarray):
            features_list = _features.tolist()
        elif isinstance(_features, (list, tuple)):
            features_list = list(_features)
        else:
            features_list = list(_features)
    
    if features_list is not None and len(features_list) > 0:
        # Convert df.columns to list first to avoid any numpy issues
        df_columns_list = list(df.columns)
        df_cols_len = int(len(df_columns_list))  # Ensure Python int
        features_len = int(len(features_list))  # Ensure Python int
        
        if df_cols_len != features_len:
            print(f"[WARNING] Column count mismatch: expected {features_len}, got {df_cols_len}")
            # Force alignment
            if df_cols_len < features_len:
                for i in range(df_cols_len, features_len):
                    df[features_list[i]] = 0.0
            df = df[features_list]
    
    return df

def predict_batch(df: pd.DataFrame) -> Dict[str, Any]:
    """Run prediction on a batch of samples."""
    if _model is None:
        raise RuntimeError("Model not loaded")
    
    # Validate DataFrame
    if df.empty:
        raise ValueError("DataFrame is empty")
    
    # Ensure feature alignment
    # Convert _features to list to avoid numpy array issues
    features_list = None
    if _features is not None:
        if isinstance(_features, np.ndarray):
            features_list = _features.tolist()
        elif isinstance(_features, (list, tuple)):
            features_list = list(_features)
        else:
            features_list = list(_features)
    
    # Use explicit None check and length comparison to avoid numpy array boolean ambiguity
    if features_list is not None and len(features_list) > 0:
        df_cols_len = int(len(df.columns))  # Ensure it's a Python int
        features_len = int(len(features_list))  # Ensure it's a Python int
        
        if df_cols_len != features_len:
            print(f"[WARNING] predict_batch: Column count mismatch: expected {features_len}, got {df_cols_len}")
            # Force alignment
            if df_cols_len < features_len:
                for i in range(df_cols_len, features_len):
                    df[features_list[i]] = 0.0
            df = df[features_list]
    
    print(f"[DEBUG] predict_batch: DataFrame shape: {df.shape}, columns: {list(df.columns[:5])}...")
    
    # Predict probabilities
    if hasattr(_model, "predict_proba"):
        probs = _model.predict_proba(df)
    else:
        preds = _model.predict(df)
        # Convert preds to numpy array and ensure it's 1D
        preds = np.asarray(preds).flatten()
        n_classes = len(np.unique(preds)) if len(preds) > 0 else 1
        # Ensure at least 2 classes for binary classification
        if n_classes < 2:
            n_classes = 2
        probs = np.zeros((len(preds), n_classes))
        for i, p in enumerate(preds):
            # Convert p to scalar using item() method for numpy scalars
            try:
                p_scalar = p.item() if hasattr(p, 'item') else float(p)
            except (ValueError, AttributeError):
                p_scalar = int(p) if hasattr(p, '__int__') else 0
            # Ensure idx is within bounds
            idx = max(0, min(int(p_scalar), n_classes - 1))
            probs[i, idx] = 1.0
    
    # Get class predictions
    predictions = np.argmax(probs, axis=1)
    
    # Get class names if label encoder available
    class_names = None
    if _label_encoder is not None:
        try:
            class_names = list(_label_encoder.classes_)
        except:
            pass
    
    return {
        "predictions": predictions.tolist(),
        "probabilities": probs.tolist(),
        "class_names": class_names
    }

@app.route("/v1/models/<model_name>", methods=["GET"])
def get_model_info(model_name: str):
    """Get model information (TensorFlow Serving compatible)."""
    if model_name != MODEL_NAME:
        return jsonify({"error": f"Model {model_name} not found"}), 404
    
    return jsonify({
        "model_version_status": [
            {
                "version": "1",
                "state": "AVAILABLE" if _model is not None else "UNAVAILABLE",
                "status": {
                    "error_code": "OK",
                    "error_message": ""
                }
            }
        ]
    })

@app.route("/v1/models/<model_name>/versions/1", methods=["GET"])
def get_model_version(model_name: str):
    """Get model version information."""
    if model_name != MODEL_NAME:
        return jsonify({"error": f"Model {model_name} not found"}), 404
    
    return jsonify({
        "model_version": {
            "name": model_name,
            "version": "1",
            "state": "AVAILABLE" if _model is not None else "UNAVAILABLE"
        }
    })

@app.route("/v1/models/<model_name>:predict", methods=["POST"])
def predict(model_name: str):
    """Predict endpoint (TensorFlow Serving compatible)."""
    if model_name != MODEL_NAME:
        return jsonify({"error": f"Model {model_name} not found"}), 404
    
    if _model is None:
        return jsonify({"error": "Model not loaded"}), 503
    
    try:
        data = request.get_json()
        if not data or "instances" not in data:
            return jsonify({"error": "Missing 'instances' in request body"}), 400
        
        instances = data["instances"]
        if not isinstance(instances, list):
            return jsonify({"error": "'instances' must be a list"}), 400
        
        if len(instances) == 0:
            return jsonify({"error": "'instances' list cannot be empty"}), 400
        
        print(f"[INFO] Received {len(instances)} instance(s) for prediction")
        print(f"[DEBUG] First instance type: {type(instances[0])}, length: {len(instances[0]) if isinstance(instances[0], (list, dict)) else 'N/A'}")
        
        # Preprocess
        try:
            df = preprocess_features(instances)
            print(f"[INFO] Preprocessed DataFrame shape: {df.shape}, columns: {len(df.columns)}")
            print(f"[DEBUG] Expected features: {len(_features) if _features is not None else 0}, DataFrame columns: {list(df.columns[:5])}...")
        except Exception as preprocess_error:
            print(f"[ERROR] Preprocessing failed: {preprocess_error}")
            print(f"[ERROR] Traceback: {traceback.format_exc()}")
            return jsonify({
                "error": f"Preprocessing failed: {str(preprocess_error)}",
                "traceback": traceback.format_exc()
            }), 500
        
        # Predict
        try:
            result = predict_batch(df)
            print(f"[INFO] Prediction successful: {len(result.get('predictions', []))} predictions")
        except Exception as predict_error:
            print(f"[ERROR] Prediction failed: {predict_error}")
            print(f"[ERROR] Traceback: {traceback.format_exc()}")
            return jsonify({
                "error": f"Prediction failed: {str(predict_error)}",
                "traceback": traceback.format_exc()
            }), 500
        
        # Format response (TensorFlow Serving format)
        return jsonify({
            "predictions": result["predictions"],
            "probabilities": result["probabilities"]
        })
    
    except Exception as e:
        error_msg = str(e)
        error_trace = traceback.format_exc()
        print(f"[ERROR] Prediction failed: {error_msg}")
        print(f"[ERROR] Traceback:\n{error_trace}")
        return jsonify({
            "error": error_msg,
            "traceback": error_trace
        }), 500

@app.route("/v1/models/<model_name>/metadata", methods=["GET"])
def get_metadata(model_name: str):
    """Get model metadata."""
    if model_name != MODEL_NAME:
        return jsonify({"error": f"Model {model_name} not found"}), 404
    
    return jsonify({
        "model_spec": {
            "name": model_name,
            "signature_name": "serving_default",
            "version": {"value": 1}
        },
        "metadata": {
            "signature_def": {
                "serving_default": {
                    "inputs": {
                        "inputs": {
                            "dtype": "DT_FLOAT",
                            "tensor_shape": {
                                "dim": [
                                    {"size": -1, "name": "batch"},
                                    {"size": len(_features) if _features is not None else 0, "name": "features"}
                                ]
                            }
                        }
                    },
                    "outputs": {
                        "predictions": {
                            "dtype": "DT_INT64",
                            "tensor_shape": {"dim": [{"size": -1, "name": "batch"}]}
                        },
                        "probabilities": {
                            "dtype": "DT_FLOAT",
                            "tensor_shape": {
                                "dim": [
                                    {"size": -1, "name": "batch"},
                                    {"size": "unknown", "name": "classes"}
                                ]
                            }
                        }
                    }
                }
            }
        }
    })

@app.route("/", methods=["GET"])
def root():
    """Root endpoint - provides service information."""
    return jsonify({
        "service": "TensorFlow Serving-compatible ML Wrapper",
        "model_name": MODEL_NAME,
        "status": "running",
        "model_loaded": _model is not None,
        "endpoints": {
            "health": "/health",
            "model_info": f"/v1/models/{MODEL_NAME}",
            "predict": f"/v1/models/{MODEL_NAME}:predict",
            "metadata": f"/v1/models/{MODEL_NAME}/metadata"
        },
        "version": "1.0.0"
    })

@app.route("/health", methods=["GET"])
def health():
    """Health check endpoint."""
    return jsonify({
        "status": "healthy" if _model is not None else "unhealthy",
        "model_loaded": _model is not None,
        "features_count": len(_features) if _features is not None else 0,
        "code_version": "2.0",  # Version marker to verify new code is running
        "predict_batch_line": 287  # Line number where predict_batch starts (to verify code version)
    })

if __name__ == "__main__":
    print(f"[INFO] Starting TensorFlow Serving-compatible wrapper")
    print(f"[INFO] Artifacts directory: {ARTIFACTS_DIR}")
    
    if not load_model():
        print("[ERROR] Failed to load model. Exiting.")
        sys.exit(1)
    
    port = int(os.environ.get("PORT", 8501))
    print(f"[INFO] Starting server on port {port}")
    app.run(host="0.0.0.0", port=port, debug=False)

