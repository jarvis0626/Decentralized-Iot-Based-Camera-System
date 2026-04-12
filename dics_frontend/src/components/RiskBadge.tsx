import type { Device } from '../types';

interface RiskBadgeProps {
  riskLevel?: Device['riskLevel'];
  riskScore?: number;
  pulse?: boolean;
}

export function RiskBadge({ riskLevel, riskScore, pulse = false }: RiskBadgeProps) {
  const getColorClasses = () => {
    // Normalize to uppercase for comparison
    const normalized = riskLevel?.toUpperCase();
    switch (normalized) {
      case 'HIGH':
        return pulse
          ? 'bg-red-600 text-white animate-pulse'
          : 'bg-red-600 text-white';
      case 'MEDIUM':
        return 'bg-orange-500 text-white';
      case 'LOW':
        return 'bg-green-500 text-white';
      default:
        return 'bg-gray-500 text-white';
    }
  };

  const displayText = riskLevel || (riskScore ? `${riskScore.toFixed(1)}` : 'UNKNOWN');

  return (
    <span
      className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${getColorClasses()}`}
    >
      {displayText}
    </span>
  );
}

