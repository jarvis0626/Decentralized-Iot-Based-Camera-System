# 🐘 How to Start PostgreSQL

## Quick Start (3 Methods)

---

## Method 1: Windows Services (Easiest)

1. **Press `Win + R`** (Windows key + R)
2. **Type:** `services.msc`
3. **Press Enter**
4. **Find "PostgreSQL"** in the list
   - Look for something like:
     - `postgresql-x64-16`
     - `postgresql-x64-15`
     - `PostgreSQL Server`
5. **Right-click** on it
6. **Click "Start"**

✅ **Done!** PostgreSQL is now running.

---

## Method 2: Command Line (PowerShell as Administrator)

```powershell
# Find PostgreSQL service name
Get-Service | Where-Object {$_.Name -like "*postgresql*"}

# Start PostgreSQL (replace with your actual service name)
Start-Service postgresql-x64-16
# OR
Start-Service postgresql-x64-15
```

**If you get "Access Denied":**
- Right-click PowerShell → "Run as Administrator"
- Then run the command again

---

## Method 3: Using pg_ctl (If installed)

```powershell
# Navigate to PostgreSQL bin directory (usually)
cd "C:\Program Files\PostgreSQL\16\bin"

# Start PostgreSQL
.\pg_ctl.exe start -D "C:\Program Files\PostgreSQL\16\data"
```

---

## Verify PostgreSQL is Running

### Check Service Status:
```powershell
Get-Service | Where-Object {$_.Name -like "*postgresql*"}
```

Should show: **Status: Running**

### Check Port 5432:
```powershell
netstat -an | findstr :5432
```

Should show: **LISTENING** on port 5432

### Test Connection:
```powershell
# If psql is in your PATH
psql -U postgres -h localhost
```

---

## Common Issues

### "Service not found"

**PostgreSQL might not be installed:**
1. Download: https://www.postgresql.org/download/windows/
2. Install with default settings
3. Remember the password you set!

### "Access Denied"

**Run PowerShell as Administrator:**
1. Right-click PowerShell
2. Select "Run as Administrator"
3. Try again

### "Port 5432 already in use"

**Another PostgreSQL instance is running:**
```powershell
# Find what's using port 5432
netstat -ano | findstr :5432
```

### "Connection refused"

**PostgreSQL service is stopped:**
- Use Method 1 or 2 above to start it

---

## Auto-Start PostgreSQL (Optional)

To make PostgreSQL start automatically on Windows boot:

1. Open `services.msc` (Win + R, type `services.msc`)
2. Find PostgreSQL service
3. Right-click → Properties
4. Set "Startup type" to **Automatic**
5. Click OK

---

## Quick Checklist

- [ ] PostgreSQL is installed
- [ ] PostgreSQL service is **Running**
- [ ] Port 5432 is **LISTENING**
- [ ] Database `postgres` exists
- [ ] Password in `application.yml` matches your PostgreSQL password

---

## After Starting PostgreSQL

1. **Verify it's running:**
   ```powershell
   Get-Service | Where-Object {$_.Name -like "*postgresql*"}
   ```

2. **Run your backend:**
   ```powershell
   cd D:\SIH_Hackathon_Model\CCTV\dics_backend
   mvn spring-boot:run
   ```

3. **Or use the startup script:**
   ```powershell
   .\start_all_services.bat
   ```

---

**That's it!** Once PostgreSQL is running, your backend should start successfully. 🚀



