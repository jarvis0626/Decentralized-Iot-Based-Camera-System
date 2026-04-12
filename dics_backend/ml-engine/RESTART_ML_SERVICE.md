# CRITICAL: Restart ML Service to Fix Error

## Issue Found
The ML service is returning a 500 error with:
```
ValueError: The truth value of an array with more than one element is ambiguous. Use a.any() or a.all()
```

This has been fixed in the code, but **the ML service must be restarted** to apply the fix.

## Steps to Fix

1. **Stop the ML Service**:
   ```powershell
   cd D:\Downloads\CCTV\dics_backend\ml-engine
   .\stop_ml_service.bat
   ```

2. **Wait a few seconds** for the process to fully stop.

3. **Start the ML Service**:
   ```powershell
   .\start_ml_service.bat
   ```

   Or use the simple version:
   ```powershell
   .\start_ml_simple.bat
   ```

4. **Verify the service is running**:
   - Check that it's listening on port 8501
   - The service should print "[INFO] Model loaded successfully" when it starts

5. **Test the prediction** again from the frontend.

## What Was Fixed

The preprocessing function now properly handles:
- Numpy arrays in the input
- Nested arrays
- Type conversions
- Feature count alignment (18 features expected)

The error handling in the Java backend has also been improved to show the actual error message from the Python service.

