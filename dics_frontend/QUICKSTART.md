# Quick Start Guide

## Prerequisites

- **Node.js 18+** and npm
- **Java 21+** (for backend)
- **PostgreSQL** (for backend database)
- **Maven** (for backend)

## Step 1: Start the Backend

1. **Navigate to backend directory:**
   ```bash
   cd dics_backend
   ```

2. **Ensure PostgreSQL is running** and configured in `src/main/resources/application.yml`:
   ```yaml
   spring:
     datasource:
       url: jdbc:postgresql://localhost:5432/postgres
       username: postgres
       password: ${SPRING_DATASOURCE_PASSWORD:}
   ```

3. **Start the Spring Boot backend:**
   ```bash
   # Using Maven wrapper (Windows)
   .\mvnw.cmd spring-boot:run
   
   # Or using Maven directly
   mvn spring-boot:run
   ```

4. **Verify backend is running:**
   - Backend should start on `http://localhost:9090`
   - Check Swagger UI: `http://localhost:9090/swagger-ui.html`

## Step 2: Start the Frontend

1. **Navigate to frontend directory:**
   ```bash
   cd ../dics_frontend
   ```

2. **Install dependencies (if not already done):**
   ```bash
   npm install
   ```

3. **Start the development server:**
   ```bash
   npm run dev
   ```

4. **Access the application:**
   - Frontend will be available at `http://localhost:3000`
   - The app will automatically proxy API requests to `http://localhost:9090`

## Step 3: Verify Everything Works

1. **Open browser:** Navigate to `http://localhost:3000`

2. **Check Dashboard:**
   - You should see the DICS dashboard
   - If no devices exist, you'll see empty states

3. **Try scanning:**
   - Go to `/scan` page
   - Select "Auto Discovery" or enter a CIDR (e.g., `192.168.1.0/24`)
   - Click "Start Scan"

4. **View devices:**
   - Go to `/devices` page
   - Click on any device to see details

## Troubleshooting

### Backend Issues

- **Port 9090 already in use:**
  - Change port in `application.yml`: `server.port: 9091`
  - Update frontend `.env`: `VITE_API_BASE_URL=http://localhost:9091`

- **Database connection error:**
  - Ensure PostgreSQL is running
  - Check database credentials in `application.yml`
  - Create database if it doesn't exist

- **Nmap/Masscan not found:**
  - Update paths in `application.yml`:
    ```yaml
    dics:
      nmap:
        path: "C:\\Program Files (x86)\\Nmap\\nmap.exe"
      masscan:
        path: "C:\\masscan\\masscan\\bin\\masscan.exe"
    ```

### Frontend Issues

- **Port 3000 already in use:**
  - Vite will automatically use the next available port
  - Check terminal output for the actual port

- **API connection errors:**
  - Ensure backend is running on port 9090
  - Check browser console for CORS errors
  - Verify `VITE_API_BASE_URL` in `.env` file

- **Build errors:**
  ```bash
   # Clear node_modules and reinstall
   rm -rf node_modules package-lock.json
   npm install
   ```

## Environment Variables

Create `.env` file in `dics_frontend/` directory (optional):

```env
VITE_API_BASE_URL=http://localhost:9090
```

If not set, defaults to `http://localhost:9090`.

## Production Build

To build for production:

```bash
cd dics_frontend
npm run build
```

The built files will be in `dist/` directory. Serve with any static file server.

## Development Tips

- **Hot Reload:** Both frontend (Vite) and backend (Spring Boot DevTools) support hot reload
- **API Testing:** Use Swagger UI at `http://localhost:9090/swagger-ui.html`
- **Browser DevTools:** Check Network tab to see API calls
- **Backend Logs:** Check Spring Boot console for API request logs

