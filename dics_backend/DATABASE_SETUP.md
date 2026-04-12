# 🗄️ Database Setup Guide

You have **two options** for the database:

---

## Option 1: H2 In-Memory Database (Easiest - Recommended for First Time)

**✅ No installation needed!** H2 runs in-memory - perfect for development.

### How to Use:

The startup script (`start_all_services.bat`) **automatically uses H2** now!

Or manually:
```powershell
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

### Features:
- ✅ No PostgreSQL installation needed
- ✅ No database server to start
- ✅ Works immediately
- ✅ H2 Console available at: http://localhost:9090/h2-console
  - JDBC URL: `jdbc:h2:mem:testdb`
  - Username: `sa`
  - Password: (leave empty)

### ⚠️ Note:
- Data is **lost when you stop the application** (in-memory)
- Perfect for development and testing
- For production, use PostgreSQL

---

## Option 2: PostgreSQL (Production-Ready)

### Step 1: Install PostgreSQL

**Download:** https://www.postgresql.org/download/windows/

**Installation:**
1. Run installer
2. Set password (remember it!)
3. Use default port: 5432
4. Complete installation

### Step 2: Create Database

Open **pgAdmin** or **psql** and run:
```sql
CREATE DATABASE postgres;
```

### Step 3: Update Configuration

Edit `src/main/resources/application.yml`:
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/postgres
    username: postgres
    password: YOUR_PASSWORD  # Change this!
```

### Step 4: Start PostgreSQL Service

**Windows Services:**
1. Press `Win + R`
2. Type: `services.msc`
3. Find "PostgreSQL"
4. Right-click → Start

**Or via Command:**
```powershell
# Start PostgreSQL service
net start postgresql-x64-XX  # Replace XX with your version
```

### Step 5: Run Application

```powershell
# Use default profile (PostgreSQL)
mvn spring-boot:run
```

---

## Quick Comparison

| Feature | H2 (In-Memory) | PostgreSQL |
|---------|----------------|------------|
| **Installation** | ✅ None needed | ❌ Requires install |
| **Setup Time** | ✅ Instant | ⏱️ 5-10 minutes |
| **Data Persistence** | ❌ Lost on restart | ✅ Persistent |
| **Production Ready** | ❌ No | ✅ Yes |
| **Best For** | Development/Testing | Production |

---

## Troubleshooting

### "Connection refused" (PostgreSQL)

1. **Check if PostgreSQL is running:**
   ```powershell
   # Check service status
   Get-Service | Where-Object {$_.Name -like "*postgresql*"}
   ```

2. **Start PostgreSQL service:**
   ```powershell
   net start postgresql-x64-XX
   ```

3. **Check port 5432:**
   ```powershell
   netstat -an | findstr :5432
   ```

4. **Verify credentials in `application.yml`**

### H2 Console Not Accessible

- Make sure you're using `dev` profile
- Check URL: http://localhost:9090/h2-console
- Use JDBC URL: `jdbc:h2:mem:testdb`

---

## Recommendation

**For first-time setup:** Use **H2** (already configured in startup script)

**For production:** Use **PostgreSQL**

---

**The startup script now uses H2 by default - just run it!** 🚀

