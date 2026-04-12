# How to Run DICS Application

## Quick Start (TL;DR)

### Terminal 1 - Backend:
```bash
cd dics_backend
.\mvnw.cmd spring-boot:run
```

### Terminal 2 - Frontend:
```bash
cd dics_frontend
npm install
npm run dev
```

Then open: **http://localhost:3000**

---

## Detailed Instructions

### 1. Backend Setup

**Requirements:**
- Java 21+
- PostgreSQL running
- Maven (or use `mvnw.cmd` wrapper)

**Steps:**

1. **Check PostgreSQL is running:**
   ```bash
   # Default config in application.yml:
   # Database: postgres
   # Username: postgres  
   # Password: 2004
   # Port: 5432
   ```

2. **Start backend:**
   ```bash
   cd dics_backend
   .\mvnw.cmd spring-boot:run
   ```

3. **Verify:**
   - Backend runs on: `http://localhost:9090`
   - API docs: `http://localhost:9090/swagger-ui.html`

### 2. Frontend Setup

**Requirements:**
- Node.js 18+
- npm

**Steps:**

1. **Install dependencies (first time only):**
   ```bash
   cd dics_frontend
   npm install
   ```

2. **Start development server:**
   ```bash
   npm run dev
   ```

3. **Access application:**
   - Open browser: `http://localhost:3000`
   - Frontend proxies API calls to backend automatically

### 3. First Use

1. **Dashboard** (`/`) - View security overview
2. **Scan** (`/scan`) - Discover devices on network
3. **Devices** (`/devices`) - Browse discovered devices
4. **Settings** (`/settings`) - Configure alerts

---

## Common Issues & Solutions

### ❌ Backend won't start

**Problem:** Port 9090 already in use
```bash
# Solution: Change port in application.yml
server:
  port: 9091
```

**Problem:** Database connection failed
```bash
# Solution: Check PostgreSQL is running
# Update credentials in application.yml if needed
```

### ❌ Frontend can't connect to backend

**Problem:** CORS errors or 404
```bash
# Solution: 
# 1. Ensure backend is running on port 9090
# 2. Check browser console for errors
# 3. Verify VITE_API_BASE_URL in .env file
```

### ❌ npm install fails

**Problem:** Dependency conflicts
```bash
# Solution:
rm -rf node_modules package-lock.json
npm install
```

---

## Project Structure

```
dics_backend/          # Spring Boot backend
  └── src/main/java/   # Java source code
  └── src/main/resources/application.yml  # Config

dics_frontend/         # React frontend
  └── src/             # React source code
  └── package.json     # Dependencies
```

---

## Development Commands

### Backend:
```bash
# Run backend
.\mvnw.cmd spring-boot:run

# Build backend
.\mvnw.cmd clean package

# Run tests
.\mvnw.cmd test
```

### Frontend:
```bash
# Development server
npm run dev

# Production build
npm run build

# Preview production build
npm run preview
```

---

## Need Help?

- Check `dics_frontend/README.md` for detailed documentation
- Check `dics_frontend/QUICKSTART.md` for troubleshooting
- Backend logs: Check terminal where Spring Boot is running
- Frontend logs: Check browser console (F12)

