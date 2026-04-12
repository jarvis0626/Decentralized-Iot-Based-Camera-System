# Troubleshooting Blank Screen

## Quick Fixes

### 1. Check Browser Console (Most Important!)

**Press F12** in your browser and check the **Console** tab for errors.

Common errors you might see:
- `Cannot find module` - Missing dependencies
- `Failed to fetch` - Backend not running
- `ReferenceError` - JavaScript error
- `TypeError` - Component error

### 2. Check Terminal Output

Look at the terminal where you ran `npm run dev` for:
- Compilation errors
- Module not found errors
- Port conflicts

### 3. Verify Dependencies Are Installed

```bash
cd dics_frontend
npm install
```

### 4. Clear Cache and Reinstall

```bash
cd dics_frontend
rm -rf node_modules package-lock.json
npm cache clean --force
npm install
npm run dev
```

## Step-by-Step Debugging

### Step 1: Check Browser Console

1. Open browser (Chrome/Edge/Firefox)
2. Press **F12** to open DevTools
3. Click **Console** tab
4. Look for **red error messages**
5. Take a screenshot or copy the error

**Common Errors:**

#### Error: "Cannot find module './VideoIntegrity'"
**Solution:** The VideoIntegrity component might not be found. Check if file exists:
```bash
# Verify file exists
ls src/pages/VideoIntegrity.tsx
```

#### Error: "Failed to fetch" or CORS errors
**Solution:** Backend not running or CORS issue
```bash
# Start backend first
cd dics_backend
.\mvnw.cmd spring-boot:run
```

#### Error: "Uncaught ReferenceError"
**Solution:** Missing import or typo in code

### Step 2: Check Network Tab

1. In DevTools, click **Network** tab
2. Refresh page (F5)
3. Look for **red/failed requests**
4. Check if `main.tsx` is loading (should be 200 status)

### Step 3: Verify Files Exist

```bash
cd dics_frontend

# Check main files
ls src/main.tsx
ls src/App.tsx
ls src/components/Layout.tsx
ls src/pages/Dashboard.tsx
ls src/pages/VideoIntegrity.tsx
```

### Step 4: Check for TypeScript Errors

```bash
cd dics_frontend
npx tsc --noEmit
```

This will show TypeScript errors without building.

### Step 5: Try Minimal Test

Create a test file to see if React is working:

**Create `src/Test.tsx`:**
```tsx
export function Test() {
  return <div>Test Component Works!</div>;
}
```

**Update `src/App.tsx` temporarily:**
```tsx
import { Test } from './Test';

function App() {
  return <Test />;
}

export default App;
```

If this shows "Test Component Works!", then React is working and the issue is in your components.

## Common Issues and Solutions

### Issue 1: Blank White Screen

**Symptoms:** Completely white screen, no errors in console

**Solutions:**
1. Check if `index.html` has `<div id="root"></div>`
2. Check if `main.tsx` is loading (Network tab)
3. Check browser console for silent errors
4. Try different browser (Chrome, Firefox, Edge)

### Issue 2: Blank Screen with Errors in Console

**Symptoms:** White screen + red errors in console

**Solution:** Fix the errors shown in console. Common fixes:

**Missing VideoIntegrity component:**
```bash
# Check if file exists
ls src/pages/VideoIntegrity.tsx

# If missing, the file should be there from our previous work
# If still missing, check the file path
```

**Import errors:**
- Check all imports in `App.tsx`
- Verify all imported files exist
- Check for typos in import paths

### Issue 3: CSS Not Loading

**Symptoms:** Content shows but no styling (ugly layout)

**Solution:**
1. Check if `style.css` is imported in `main.tsx`
2. Check if Tailwind is configured
3. Rebuild:
   ```bash
   npm run build
   npm run dev
   ```

### Issue 4: Port Already in Use

**Symptoms:** Vite can't start or shows port error

**Solution:**
```bash
# Kill process on port 3000 (Windows)
netstat -ano | findstr :3000
taskkill /PID <PID> /F

# Or use different port
# Edit vite.config.ts and change port: 3001
```

### Issue 5: Module Resolution Errors

**Symptoms:** "Cannot resolve module" errors

**Solution:**
```bash
# Clear everything and reinstall
rm -rf node_modules package-lock.json
npm cache clean --force
npm install
npm run dev
```

## Quick Diagnostic Commands

```bash
# 1. Check Node version (should be 18+)
node --version

# 2. Check npm version
npm --version

# 3. Verify dependencies installed
cd dics_frontend
npm list --depth=0

# 4. Check for TypeScript errors
npx tsc --noEmit

# 5. Check Vite is working
npm run dev
# Should show: "Local: http://localhost:3000/"
```

## Minimal Working Setup Test

If nothing works, try this minimal setup:

1. **Create minimal `App.tsx`:**
```tsx
function App() {
  return (
    <div style={{ padding: '20px', background: '#1a1a1a', color: 'white' }}>
      <h1>DICS Frontend Test</h1>
      <p>If you see this, React is working!</p>
    </div>
  );
}

export default App;
```

2. **Run dev server:**
```bash
npm run dev
```

3. **If this works**, gradually add back components:
   - Add Layout
   - Add Sidebar
   - Add Dashboard
   - Add VideoIntegrity

## Check These Files Are Correct

### 1. `index.html`
Should have:
```html
<div id="root"></div>
<script type="module" src="/src/main.tsx"></script>
```

### 2. `src/main.tsx`
Should have:
```tsx
createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>
);
```

### 3. `src/App.tsx`
Should have BrowserRouter and Routes

### 4. `src/components/Layout.tsx`
Should exist and export Layout component

### 5. `src/pages/VideoIntegrity.tsx`
Should exist (we created this earlier)

## Still Not Working?

1. **Share the browser console errors** (F12 → Console tab)
2. **Share the terminal output** from `npm run dev`
3. **Check if backend is running** on port 9090
4. **Try a different browser**
5. **Check if port 3000 is actually being used** (check terminal output)

## Expected Behavior

When working correctly:
1. Terminal shows: `Local: http://localhost:3000/`
2. Browser shows: DICS dashboard with sidebar
3. Console shows: No red errors
4. Network tab shows: All files loading with 200 status

---

**Most Common Fix:** Check browser console (F12) and fix the errors shown there!

