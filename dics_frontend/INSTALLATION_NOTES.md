# Frontend Installation Notes

## Required Dependencies

After pulling the latest code, install Mapbox:

```bash
cd dics_frontend
npm install mapbox-gl @types/mapbox-gl
```

## Mapbox CSS Import

The `GlobalMap` component dynamically imports Mapbox CSS. If you encounter styling issues, you can also add to `main.tsx`:

```typescript
import 'mapbox-gl/dist/mapbox-gl.css';
```

## Environment Variables

Create `.env` file in `dics_frontend/`:

```bash
VITE_API_BASE_URL=http://localhost:9090
```

The Mapbox token is fetched from the backend `/api/config` endpoint, so no frontend env var needed.

## Usage

The enhanced Blockchain page is now the default. It includes:
- Global Mapbox map with device visualization
- Provenance Beacon™ for selected devices
- Real-time WebSocket updates
- Stats dashboard

Access at: `http://localhost:3000/blockchain`

## Troubleshooting

**Map not loading?**
1. Check backend `/api/config` returns Mapbox token
2. Verify `mapbox-gl` is installed: `npm list mapbox-gl`
3. Check browser console for CORS or token errors

**TypeScript errors?**
- Run `npm install` to ensure all types are installed
- Check `@types/mapbox-gl` is in devDependencies

