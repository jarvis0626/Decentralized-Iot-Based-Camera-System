# IntelliJ IDEA Setup Guide

## Opening the Backend (Spring Boot) in IntelliJ

### Option 1: Open Backend Only (Recommended for Backend Development)

1. **Open IntelliJ IDEA**

2. **File → Open**
   - Navigate to: `d:\Downloads\CCTV\dics_backend`
   - Select the `dics_backend` folder
   - Click "OK"

3. **IntelliJ will detect it as a Maven project:**
   - Click "Trust Project" if prompted
   - IntelliJ will automatically import Maven dependencies
   - Wait for indexing to complete (bottom right progress bar)

4. **Configure JDK (if needed):**
   - File → Project Structure (Ctrl+Alt+Shift+S)
   - Project → SDK: Select Java 21
   - If Java 21 not available: Download SDK → Add SDK → Download JDK → Version 21

5. **Set up Run Configuration:**
   - Open: `src/main/java/com/dics/dics_backend/DicsBackendApplication.java`
   - Right-click on the class → "Run 'DicsBackendApplication'"
   - Or: Run → Edit Configurations → + → Spring Boot
     - Main class: `com.dics.dics_backend.DicsBackendApplication`
     - Name: "DICS Backend"

6. **Run the backend:**
   - Click the green play button ▶️
   - Or press `Shift+F10`
   - Backend will start on `http://localhost:9090`

### Option 2: Open as Multi-Module Project (Backend + Frontend)

1. **File → Open**
   - Navigate to: `d:\Downloads\CCTV`
   - Select the parent folder containing both `dics_backend` and `dics_frontend`
   - Click "OK"

2. **IntelliJ will show both projects:**
   - Backend: Maven project (auto-detected)
   - Frontend: Regular folder (can add npm run configs)

3. **For Frontend in IntelliJ:**
   - Right-click `dics_frontend/package.json`
   - "Show npm Scripts" (if plugin installed)
   - Or use Terminal tab: `cd dics_frontend && npm run dev`

---

## IntelliJ Configuration Tips

### Enable Spring Boot Support

1. **Install Spring Boot Plugin (if not already):**
   - File → Settings → Plugins
   - Search "Spring Boot"
   - Install if not already installed

2. **Enable Annotation Processing:**
   - File → Settings → Build, Execution, Deployment → Compiler → Annotation Processors
   - Check "Enable annotation processing"

### Database Configuration

1. **Connect to PostgreSQL:**
   - View → Tool Windows → Database
   - + → Data Source → PostgreSQL
   - Host: `localhost`
   - Port: `5432`
   - Database: `postgres`
   - User: `postgres`
   - Password: `2004`
   - Test Connection → OK

### Run Configurations

**Backend Run Configuration:**
```
Type: Spring Boot
Name: DICS Backend
Main class: com.dics.dics_backend.DicsBackendApplication
Working directory: $PROJECT_DIR$/dics_backend
```

**Frontend Run Configuration (NPM Script):**
1. Run → Edit Configurations
2. + → npm
3. Name: "DICS Frontend"
4. Package.json: `$PROJECT_DIR$/dics_frontend/package.json`
5. Command: `run`
6. Scripts: `dev`
7. Working directory: `$PROJECT_DIR$/dics_frontend`

### Recommended IntelliJ Plugins

- **Spring Boot** (usually pre-installed)
- **Lombok** (for backend - if using Lombok annotations)
- **Database Navigator** (for PostgreSQL)
- **REST Client** (for testing APIs)
- **Git Integration** (if using version control)

---

## Running Both Projects

### Method 1: Two Run Configurations

1. **Start Backend:**
   - Select "DICS Backend" run configuration
   - Click Run ▶️

2. **Start Frontend:**
   - Select "DICS Frontend" run configuration  
   - Click Run ▶️

### Method 2: Terminal in IntelliJ

1. **Open Terminal tab** (Alt+F12)

2. **Terminal 1 - Backend:**
   ```bash
   cd dics_backend
   .\mvnw.cmd spring-boot:run
   ```

3. **Terminal 2 - Frontend:**
   - Click "+" to open new terminal tab
   ```bash
   cd dics_frontend
   npm run dev
   ```

---

## Debugging

### Debug Backend:

1. Set breakpoints in Java files
2. Right-click `DicsBackendApplication.java` → "Debug 'DicsBackendApplication'"
3. Or: Run → Debug (Shift+F9)

### Debug Frontend:

1. Install "JavaScript Debugger" plugin (if needed)
2. Set breakpoints in `.tsx` files
3. Run → Debug "DICS Frontend"
4. Or use browser DevTools (F12)

---

## Project Structure in IntelliJ

```
dics_backend/
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/dics/dics_backend/
│   │   │       ├── Controller/     ← REST APIs
│   │   │       ├── Service/       ← Business logic
│   │   │       ├── Model/         ← Entities
│   │   │       └── DicsBackendApplication.java  ← Main class
│   │   └── resources/
│   │       └── application.yml    ← Configuration
│   └── test/
└── pom.xml                         ← Maven config

dics_frontend/
├── src/
│   ├── api/                        ← API clients
│   ├── components/                 ← React components
│   ├── pages/                      ← Page components
│   └── App.tsx                     ← Main React app
└── package.json                    ← npm config
```

---

## Troubleshooting

### Maven Dependencies Not Loading

1. **Refresh Maven:**
   - Right-click `pom.xml` → Maven → Reload Project
   - Or: View → Tool Windows → Maven → Reload All Maven Projects

2. **Invalidate Caches:**
   - File → Invalidate Caches → Invalidate and Restart

### JDK Not Found

1. **Download JDK 21:**
   - File → Project Structure → SDKs
   - + → Download JDK → Version 21 → Vendor: Eclipse Temurin

### Frontend Not Recognized

- IntelliJ doesn't need special setup for frontend
- Use Terminal tab to run `npm` commands
- Or install "NodeJS" plugin for better support

### Port Already in Use

- **Backend (9090):**
  - Run → Edit Configurations
  - Add VM options: `-Dserver.port=9091`
  - Update frontend `.env`: `VITE_API_BASE_URL=http://localhost:9091`

---

## Quick Reference

| Action | Shortcut |
|--------|----------|
| Run | Shift+F10 |
| Debug | Shift+F9 |
| Stop | Ctrl+F2 |
| Terminal | Alt+F12 |
| Project Structure | Ctrl+Alt+Shift+S |
| Settings | Ctrl+Alt+S |
| Find in Files | Ctrl+Shift+F |

---

## Next Steps

1. ✅ Open backend in IntelliJ
2. ✅ Configure JDK 21
3. ✅ Set up run configuration
4. ✅ Connect to PostgreSQL database
5. ✅ Run backend (Shift+F10)
6. ✅ Open frontend in separate terminal or IDE
7. ✅ Run frontend (`npm run dev`)
8. ✅ Open browser: `http://localhost:3000`

