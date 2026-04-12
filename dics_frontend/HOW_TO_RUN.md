# How to Run the Frontend

## Quick Start

### Step 1: Navigate to Frontend Directory

```bash
cd dics_frontend
```

### Step 2: Install Dependencies (First Time Only)

```bash
npm install
```

This will install all required packages (React, Vite, Tailwind, etc.)

### Step 3: Start the Development Server

```bash
npm run dev
```

### Step 4: Open in Browser

The frontend will be available at:
- **http://localhost:3000** (or the port shown in terminal)

## Complete Setup Guide

### Prerequisites

- **Node.js 18+** installed
- **npm** (comes with Node.js)
- **Backend running** on `http://localhost:9090` (optional for testing, but required for full functionality)

### Step-by-Step Instructions

#### 1. Check Node.js Installation

```bash
node --version
# Should show v18 or higher

npm --version
# Should show version number
```

#### 2. Navigate to Frontend Directory

```bash
# From project root
cd dics_frontend

# Or if you're in dics_backend
cd ../dics_frontend
```

#### 3. Install Dependencies

```bash
npm install
```

**Expected output:**
```
added 1234 packages in 45s
```

**Note:** This only needs to be done once, or when `package.json` changes.

#### 4. Configure API Endpoint (Optional)

Create a `.env` file in `dics_frontend/` directory:

```env
VITE_API_BASE_URL=http://localhost:9090
```

**Note:** If you don't create this file, it defaults to `http://localhost:9090`.

#### 5. Start Development Server

```bash
npm run dev
```

**Expected output:**
```
  VITE v7.2.2  ready in 500 ms

  ➜  Local:   http://localhost:3000/
  ➜  Network: use --host to expose
  ➜  press h + enter to show help
```

#### 6. Open Browser

Open your browser and navigate to:
- **http://localhost:3000**

You should see the DICS dashboard!

## Running Both Backend and Frontend

### Option 1: Two Terminal Windows

**Terminal 1 - Backend:**
```bash
cd dics_backend
.\mvnw.cmd spring-boot:run
```

**Terminal 2 - Frontend:**
```bash
cd dics_frontend
npm run dev
```

### Option 2: IntelliJ + Terminal

1. **Start Backend in IntelliJ:**
   - Run `DicsBackendApplication.java`
   - Or use Run Configuration

2. **Start Frontend in Terminal:**
   ```bash
   cd dics_frontend
   npm run dev
   ```

## Available Scripts

### Development
```bash
npm run dev
```
Starts development server with hot reload

### Build for Production
```bash
npm run build
```
Creates optimized production build in `dist/` folder

### Preview Production Build
```bash
npm run preview
```
Preview the production build locally

## Troubleshooting

### Issue: `npm install` fails

**Solution:**
```bash
# Clear cache and reinstall
rm -rf node_modules package-lock.json
npm cache clean --force
npm install
```

### Issue: Port 3000 already in use

**Solution:**
- Vite will automatically use the next available port (3001, 3002, etc.)
- Check terminal output for the actual port
- Or kill the process using port 3000:
  ```bash
  # Windows
  netstat -ano | findstr :3000
  taskkill /PID <PID> /F
  ```

### Issue: Cannot connect to backend API

**Solution:**
1. Ensure backend is running on port 9090
2. Check `.env` file has correct URL:
   ```env
   VITE_API_BASE_URL=http://localhost:9090
   ```
3. Check browser console for CORS errors
4. Verify backend CORS configuration in `SecurityConfig.java`

### Issue: Module not found errors

**Solution:**
```bash
# Reinstall dependencies
rm -rf node_modules
npm install
```

### Issue: TypeScript errors

**Solution:**
```bash
# Check TypeScript version
npm list typescript

# Reinstall TypeScript
npm install typescript@~5.9.3 --save-dev
```

## Accessing the Application

### Main Pages

Once running, you can access:

- **Dashboard:** http://localhost:3000/
- **Scan:** http://localhost:3000/scan
- **Devices:** http://localhost:3000/devices
- **Video Integrity:** http://localhost:3000/video-integrity
- **Analytics:** http://localhost:3000/analytics
- **Threat Mesh:** http://localhost:3000/threat-mesh
- **Settings:** http://localhost:3000/settings

### Video Integrity Page

The new Video Integrity page is available at:
- **http://localhost:3000/video-integrity**

Features:
- **Submit Tab:** Submit video segments to blockchain
- **Verify Tab:** Verify video integrity

## Development Tips

### Hot Reload
- Vite supports hot module replacement (HMR)
- Changes to React components will automatically reload
- No need to refresh browser manually

### Browser DevTools
- Press `F12` to open browser DevTools
- Check **Console** tab for errors
- Check **Network** tab to see API calls

### API Testing
- Use browser DevTools Network tab
- Or use Swagger UI: http://localhost:9090/swagger-ui.html

## Production Deployment

### Build for Production

```bash
npm run build
```

This creates optimized files in `dist/` directory.

### Serve Production Build

```bash
# Using Vite preview
npm run preview

# Or using any static file server
# Example with Python:
cd dist
python -m http.server 8000
```

## Environment Variables

Create `.env` file in `dics_frontend/` root:

```env
# Backend API URL
VITE_API_BASE_URL=http://localhost:9090

# For production, use:
# VITE_API_BASE_URL=https://api.yourdomain.com
```

**Important:** 
- Variables must start with `VITE_` to be accessible in React
- Restart dev server after changing `.env`

## Quick Reference

```bash
# Install dependencies
npm install

# Start development server
npm run dev

# Build for production
npm run build

# Preview production build
npm run preview

# Check for outdated packages
npm outdated

# Update packages
npm update
```

## Need Help?

1. Check browser console (F12) for errors
2. Check terminal output for build errors
3. Verify backend is running
4. Check `.env` file configuration
5. Review `README.md` and `QUICKSTART.md` for more details

---

**Happy Coding! 🚀**

