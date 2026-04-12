# 🚀 Quick Start - ML Integration

## Fastest Way to Get Started

### 1. Start TensorFlow Serving (Python Wrapper)

```bash
cd ml-engine
python tf_serving_wrapper.py
```

Wait for: `[INFO] Starting server on port 8501`

### 2. Start Backend

In another terminal:
```bash
mvn spring-boot:run
```

### 3. Test

```bash
curl -X POST http://localhost:8080/api/ml/predict \
  -H "Content-Type: application/json" \
  -d '{
    "device_id": "test-001",
    "open_ports": 5,
    "cve_count": 3,
    "max_cvss_score": 7.5
  }'
```

## Using Docker Compose

```bash
# Start everything
docker-compose -f docker-compose.ml.yml --profile wrapper up -d

# Check status
docker-compose -f docker-compose.ml.yml ps

# Test
curl http://localhost:8080/api/ml/health
```

## Troubleshooting

- **Port 8501 in use?** Change port in `tf_serving_wrapper.py` or docker-compose.yml
- **Model not found?** Check `ml-engine/models/vuln_predictor/1/artifacts/` exists
- **Backend can't connect?** Check `TF_SERVING_URL` in application.yml

See `ML_INTEGRATION_GUIDE.md` for full documentation.

