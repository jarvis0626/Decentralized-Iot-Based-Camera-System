# Network Error Troubleshooting

## Common Causes

### 1. Backend Not Running

**Symptom:** Network error when trying to access API endpoints

**Solution:**
1. Check if backend is running:
   ```bash
   # In backend directory
   cd dics_backend
   .\mvnw.cmd spring-boot:run
   ```

2. Verify backend is accessible:
   - Open browser: `http://localhost:9090/api/summary`
   - Should return JSON data (or empty if no devices)

### 2. Backend Running on Different Port

**Symptom:** Network error, but backend is running

**Solution:**
1. Check what port backend is using (check `application.yml` or console output)
2. Create `.env` file in `dics_frontend/`:
   ```env
   VITE_API_BASE_URL=http://localhost:9090
   ```
   (Replace 9090 with your actual port)

3. Restart frontend dev server after creating `.env`

### 3. CORS Issues

**Symptom:** CORS error in browser console

**Solution:**
- Backend should already be configured to allow all origins
- Check `SecurityConfig.java` - should have `csrf.disable()` and `permitAll()`

### 4. Check Browser Console

Open browser DevTools (F12) → Console tab:
- Look for specific error messages
- Check Network tab to see which requests are failing

### 5. Verify API Endpoint

Test backend directly:
```bash
# Test summary endpoint
curl http://localhost:9090/api/summary

# Or open in browser
http://localhost:9090/api/summary
```

## Quick Fix Checklist

- [ ] Backend is running on port 9090
- [ ] Backend is accessible at `http://localhost:9090`
- [ ] Frontend `.env` file has correct `VITE_API_BASE_URL` (if custom port)
- [ ] No firewall blocking localhost connections
- [ ] Check browser console for specific error messages

## Testing Backend Connection

1. **Start backend:**
   ```bash
   cd dics_backend
   .\mvnw.cmd spring-boot:run
   ```

2. **Test in browser:**
   - Open: `http://localhost:9090/api/summary`
   - Should see: `{"totalDevices":0,"highRiskCount":0,"totalCves":0}`

3. **If backend works but frontend doesn't:**
   - Check browser console (F12) for specific errors
   - Verify frontend is using correct API URL

