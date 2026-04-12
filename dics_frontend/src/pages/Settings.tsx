import { useState } from 'react';
import { WhatsAppAlertButton } from '../components/WhatsAppAlertButton';
import { Bell, MessageCircle, Shield } from 'lucide-react';

export function Settings() {
  const [whatsappEnabled, setWhatsappEnabled] = useState(true);
  const [phoneNumber, setPhoneNumber] = useState('');
  const [autoAlertEnabled, setAutoAlertEnabled] = useState(false);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-3xl font-bold text-white">Settings</h1>
        <p className="text-gray-400 mt-1">Configure alerts and notifications</p>
      </div>

      {/* WhatsApp Configuration */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <div className="flex items-center gap-3 mb-4">
          <MessageCircle size={24} className="text-green-500" />
          <h2 className="text-xl font-semibold text-white">WhatsApp Alerts</h2>
        </div>

        <div className="space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <label className="block text-sm text-gray-400 mb-1">
                Enable WhatsApp Alerts
              </label>
              <p className="text-xs text-gray-500">
                Receive alerts for high-risk devices via WhatsApp
              </p>
            </div>
            <label className="relative inline-flex items-center cursor-pointer">
              <input
                type="checkbox"
                checked={whatsappEnabled}
                onChange={(e) => setWhatsappEnabled(e.target.checked)}
                className="sr-only peer"
              />
              <div className="w-11 h-6 bg-gray-600 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-gray-300 after:border after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-green-600"></div>
            </label>
          </div>

          {whatsappEnabled && (
            <>
              <div>
                <label className="block text-sm text-gray-400 mb-2">
                  Default Phone Number
                </label>
                <input
                  type="text"
                  value={phoneNumber}
                  onChange={(e) => setPhoneNumber(e.target.value)}
                  placeholder="+1234567890"
                  className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white placeholder-gray-500 focus:outline-none focus:border-blue-500"
                />
              </div>

              <div className="flex items-center justify-between">
                <div>
                  <label className="block text-sm text-gray-400 mb-1">
                    Auto-alert on High Risk
                  </label>
                  <p className="text-xs text-gray-500">
                    Automatically send alerts when high-risk devices are detected
                  </p>
                </div>
                <label className="relative inline-flex items-center cursor-pointer">
                  <input
                    type="checkbox"
                    checked={autoAlertEnabled}
                    onChange={(e) => setAutoAlertEnabled(e.target.checked)}
                    className="sr-only peer"
                  />
                  <div className="w-11 h-6 bg-gray-600 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-gray-300 after:border after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-green-600"></div>
                </label>
              </div>

              <div className="pt-4 border-t border-dark-border">
                <p className="text-sm text-gray-400 mb-3">Test WhatsApp Alert</p>
                <WhatsAppAlertButton
                  device={
                    phoneNumber
                      ? {
                          id: 0,
                          ip: '192.168.1.100',
                          riskLevel: 'HIGH',
                          riskScore: 85.5,
                        }
                      : undefined
                  }
                />
              </div>
            </>
          )}
        </div>
      </div>

      {/* General Settings */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <div className="flex items-center gap-3 mb-4">
          <Bell size={24} className="text-blue-500" />
          <h2 className="text-xl font-semibold text-white">Notification Settings</h2>
        </div>

        <div className="space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <label className="block text-sm text-gray-400 mb-1">
                Email Notifications
              </label>
              <p className="text-xs text-gray-500">
                Receive email alerts for security events
              </p>
            </div>
            <label className="relative inline-flex items-center cursor-pointer">
              <input
                type="checkbox"
                className="sr-only peer"
                defaultChecked={false}
              />
              <div className="w-11 h-6 bg-gray-600 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-gray-300 after:border after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-blue-600"></div>
            </label>
          </div>
        </div>
      </div>

      {/* Security Settings */}
      <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
        <div className="flex items-center gap-3 mb-4">
          <Shield size={24} className="text-yellow-500" />
          <h2 className="text-xl font-semibold text-white">Security Settings</h2>
        </div>

        <div className="space-y-4">
          <div>
            <label className="block text-sm text-gray-400 mb-2">
              API Base URL
            </label>
            <input
              type="text"
              defaultValue={import.meta.env.VITE_API_BASE_URL || 'http://localhost:9090'}
              className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white placeholder-gray-500 focus:outline-none focus:border-blue-500 font-mono text-sm"
              readOnly
            />
            <p className="text-xs text-gray-500 mt-1">
              Configure via environment variable VITE_API_BASE_URL
            </p>
          </div>
        </div>
      </div>
    </div>
  );
}

