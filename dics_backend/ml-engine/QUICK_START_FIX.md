# 🔧 Quick Fix: PowerShell Execution Policy Error

## Problem
```
.\start_ml_service.ps1 : File cannot be loaded because running scripts is disabled
```

## ✅ Solution 1: Use the Batch File (Easiest)

Just double-click or run:
```powershell
.\start_ml_service.bat
```

This automatically bypasses the execution policy!

---

## ✅ Solution 2: Bypass for This Script Only

Run this command:
```powershell
powershell -ExecutionPolicy Bypass -File .\start_ml_service.ps1
```

---

## ✅ Solution 3: Change Execution Policy (Permanent Fix)

**Option A: For Current User Only (Recommended)**
```powershell
Set-ExecutionPolicy -ExecutionPolicy RemoteSigned -Scope CurrentUser
```

**Option B: For This Session Only**
```powershell
Set-ExecutionPolicy -ExecutionPolicy Bypass -Scope Process
```

Then run:
```powershell
.\start_ml_service.ps1
```

---

## ✅ Solution 4: Run Python Directly (No Script Needed)

If scripts still don't work, just run Python directly:
```powershell
cd D:\Downloads\CCTV\dics_backend\ml-engine
python tf_serving_wrapper.py
```

Keep this terminal open!

---

## Recommended Approach

**Use the batch file** - it's the easiest:
```powershell
.\start_ml_service.bat
```

Or run Python directly if you prefer:
```powershell
python tf_serving_wrapper.py
```

Both work the same way! 🎉

