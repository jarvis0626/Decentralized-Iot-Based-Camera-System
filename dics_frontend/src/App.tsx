import { BrowserRouter, Routes, Route } from 'react-router-dom';
import { Layout } from './components/Layout';
import { Dashboard } from './pages/Dashboard';
import { Scan } from './pages/Scan';
import { Devices } from './pages/Devices';
import { Settings } from './pages/Settings';
import { Analytics } from './pages/Analytics';
import { ThreatMesh } from './pages/ThreatMesh';
import { VideoIntegrity } from './pages/VideoIntegrity';
import { MLPredictions } from './pages/MLPredictions';
import { AIAgent } from './pages/AIAgent';
import { Blockchain } from './pages/Blockchain';
import { IpExposureIntelligence } from './pages/IpExposureIntelligence';
import { Pentest } from './pages/Pentest';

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
          <Route path="ml-predictions" element={<MLPredictions />} />
          <Route path="video-integrity" element={<VideoIntegrity />} />
          <Route path="ai-agent" element={<AIAgent />} />
          <Route path="blockchain" element={<Blockchain />} />
          <Route path="ip-exposure-intelligence" element={<IpExposureIntelligence />} />
          <Route path="pentest" element={<Pentest />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}

export default App;

