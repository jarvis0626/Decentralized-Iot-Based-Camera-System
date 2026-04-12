import { Link, useLocation } from 'react-router-dom';
import {
  LayoutDashboard,
  Scan,
  Server,
  Settings,
  BarChart3,
  Network,
  Shield,
  Brain,
  Bot,
  Link2,
  Globe,
  ShieldCheck,
} from 'lucide-react';

const navItems = [
  { path: '/', label: 'Dashboard', icon: LayoutDashboard },
  { path: '/scan', label: 'Scan', icon: Scan },
  { path: '/devices', label: 'Devices', icon: Server },
  { path: '/ip-exposure-intelligence', label: 'IP Exposure Intelligence', icon: Globe },
  { path: '/pentest', label: 'Pentest', icon: ShieldCheck },
  { path: '/analytics', label: 'AI Analytics', icon: BarChart3 },
  { path: '/threat-mesh', label: 'Threat Mesh', icon: Network },
  { path: '/ml-predictions', label: 'ML Predictions', icon: Brain },
  { path: '/ai-agent', label: 'AI Agent', icon: Bot },
  { path: '/video-integrity', label: 'Video Integrity', icon: Shield },
  { path: '/blockchain', label: 'Blockchain', icon: Link2 },
  { path: '/settings', label: 'Settings', icon: Settings },
];

export function Sidebar() {
  const location = useLocation();

  return (
    <div className="w-64 bg-dark-surface border-r border-dark-border h-screen fixed left-0 top-0 flex flex-col">
      <div className="p-6 border-b border-dark-border">
        <h1 className="text-xl font-bold text-white">DICS</h1>
        <p className="text-xs text-gray-400 mt-1">
          Decentralized IoT & CCTV Security
        </p>
      </div>

      <nav className="flex-1 p-4 space-y-2">
        {navItems.map((item) => {
          const Icon = item.icon;
          const isActive = location.pathname === item.path;

          return (
            <Link
              key={item.path}
              to={item.path}
              className={`flex items-center gap-3 px-4 py-3 rounded-lg transition-colors ${
                isActive
                  ? 'bg-blue-600 text-white'
                  : 'text-gray-400 hover:bg-dark-bg hover:text-white'
              }`}
            >
              <Icon size={20} />
              <span className="font-medium">{item.label}</span>
            </Link>
          );
        })}
      </nav>
    </div>
  );
}

