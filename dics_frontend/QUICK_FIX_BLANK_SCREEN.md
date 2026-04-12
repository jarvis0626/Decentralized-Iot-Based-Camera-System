# Quick Fix for Blank Screen

## Immediate Steps (Do These First!)

### 1. Open Browser Console (CRITICAL!)

**Press F12** in your browser, then:
- Click **Console** tab
- Look for **RED error messages**
- **Copy or screenshot the errors**

This will tell us exactly what's wrong!

### 2. Check Terminal Output

Look at the terminal where you ran `npm run dev`:
- Are there any **red error messages**?
- Does it say "ready" or show errors?
- What port is it running on?

### 3. Most Common Fix - Reinstall Dependencies

```bash
cd dics_frontend
rm -rf node_modules package-lock.json
npm install
npm run dev
```

## Quick Diagnostic

Run these commands:

```bash
cd dics_frontend

# 1. Check if VideoIntegrity file exists
ls src/pages/VideoIntegrity.tsx

# 2. Check for TypeScript errors
npx tsc --noEmit

# 3. Check if dependencies are installed
npm list react react-dom
```

## Temporary Fix - Remove VideoIntegrity Import

If the issue is with the VideoIntegrity component, temporarily comment it out:

**Edit `src/App.tsx`:**

```tsx
import { BrowserRouter, Routes, Route } from 'react-router-dom';
import { Layout } from './components/Layout';
import { Dashboard } from './pages/Dashboard';
import { Scan } from './pages/Scan';
import { Devices } from './pages/Devices';
import { Settings } from './pages/Settings';
import { Analytics } from './pages/Analytics';
import { ThreatMesh } from './pages/ThreatMesh';
// import { VideoIntegrity } from './pages/VideoIntegrity'; // Temporarily commented

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<Layout />}>
          <Route index element={<Dashboard />} />
          <Route path="scan" element={<Scan />} />
          <Route path="devices" element={<Devices />} />
          <Route path="settings" element={<Settings />} />
          <Route path="analytics" element={<Analytics />} />
          <Route path="threat-mesh" element={<ThreatMesh />} />
          {/* <Route path="video-integrity" element={<VideoIntegrity />} /> */}
        </Route>
      </Routes>
    </BrowserRouter>
  );
}

export default App;
```

**Also edit `src/components/Sidebar.tsx`:**

```tsx
// Temporarily remove VideoIntegrity from navItems
const navItems = [
  { path: '/', label: 'Dashboard', icon: LayoutDashboard },
  { path: '/scan', label: 'Scan', icon: Scan },
  { path: '/devices', label: 'Devices', icon: Server },
  { path: '/analytics', label: 'AI Analytics', icon: BarChart3 },
  { path: '/threat-mesh', label: 'Threat Mesh', icon: Network },
  // { path: '/video-integrity', label: 'Video Integrity', icon: Shield }, // Commented
  { path: '/settings', label: 'Settings', icon: Settings },
];
```

**Then restart:**
```bash
npm run dev
```

If the screen works now, the issue is with the VideoIntegrity component. We can fix it.

## Check These Common Issues

### Issue: "Cannot find module './VideoIntegrity'"

**Fix:** Verify the file exists and path is correct:
```bash
# Check file exists
ls -la src/pages/VideoIntegrity.tsx

# If missing, we need to recreate it
```

### Issue: Import/Export Mismatch

**Fix:** Check `VideoIntegrity.tsx` exports correctly:
```tsx
// Should have at the end:
export function VideoIntegrity() { ... }
```

### Issue: Missing Dependencies

**Fix:**
```bash
npm install axios lucide-react react-router-dom
```

## What to Share for Help

If still not working, share:

1. **Browser Console Errors** (F12 → Console → Screenshot)
2. **Terminal Output** (from `npm run dev`)
3. **What you see** (completely blank? white screen? any text?)

## Expected vs Actual

**Expected:**
- Browser shows DICS dashboard
- Sidebar on left
- Content on right
- No errors in console

**If blank:**
- Check console (F12)
- Check terminal
- Try the temporary fix above

---

**Start with F12 console check - that will tell us exactly what's wrong!**

