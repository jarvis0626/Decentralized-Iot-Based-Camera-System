import { useState } from 'react';
import type { Device } from '../types';
import { alertApi } from '../api';
import { MessageCircle } from 'lucide-react';

interface WhatsAppAlertButtonProps {
  device?: Device;
  highRiskDevices?: Device[];
  onSuccess?: () => void;
}

export function WhatsAppAlertButton({
  device,
  highRiskDevices,
  onSuccess,
}: WhatsAppAlertButtonProps) {
  const [loading, setLoading] = useState(false);
  const [showModal, setShowModal] = useState(false);
  const [phoneNumber, setPhoneNumber] = useState('');
  const [message, setMessage] = useState('');

  const handleSend = async () => {
    if (!phoneNumber.trim()) {
      alert('Please enter a phone number');
      return;
    }

    setLoading(true);
    try {
      const alertMessage =
        message ||
        (device
          ? `HIGH RISK ALERT: Device ${device.ip} (${device.vendor || 'Unknown'}) has risk level ${device.riskLevel} with score ${device.riskScore?.toFixed(2)}. Please investigate immediately.`
          : `HIGH RISK ALERT: ${highRiskDevices?.length || 0} high-risk devices detected. Please review the dashboard.`);

      await alertApi.sendWhatsApp({
        phoneNumber: phoneNumber.trim(),
        message: alertMessage,
      });

      // Show success toast
      alert('WhatsApp alert sent successfully!');
      setShowModal(false);
      setPhoneNumber('');
      setMessage('');
      onSuccess?.();
    } catch (error) {
      console.error('Failed to send WhatsApp alert:', error);
      alert('Failed to send WhatsApp alert. Please check console for details.');
    } finally {
      setLoading(false);
    }
  };

  const shouldShow = device
    ? device.riskLevel === 'HIGH'
    : (highRiskDevices?.length || 0) > 0;

  if (!shouldShow) return null;

  return (
    <>
      <button
        onClick={() => setShowModal(true)}
        className="inline-flex items-center gap-2 px-4 py-2 bg-green-600 hover:bg-green-700 text-white rounded-lg transition-colors"
      >
        <MessageCircle size={18} />
        Send WhatsApp Alert
      </button>

      {showModal && (
        <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50 p-4">
          <div className="bg-dark-surface border border-dark-border rounded-lg max-w-md w-full p-6">
            <h3 className="text-xl font-bold text-white mb-4">Send WhatsApp Alert</h3>

            <div className="space-y-4">
              <div>
                <label className="block text-sm text-gray-400 mb-1">
                  Phone Number
                </label>
                <input
                  type="text"
                  value={phoneNumber}
                  onChange={(e) => setPhoneNumber(e.target.value)}
                  placeholder="+1234567890"
                  className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white placeholder-gray-500 focus:outline-none focus:border-blue-500"
                />
              </div>

              <div>
                <label className="block text-sm text-gray-400 mb-1">Message</label>
                <textarea
                  value={message}
                  onChange={(e) => setMessage(e.target.value)}
                  placeholder="Auto-generated message will be used if left empty"
                  rows={4}
                  className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white placeholder-gray-500 focus:outline-none focus:border-blue-500 resize-none"
                />
              </div>

              <div className="flex gap-3 justify-end">
                <button
                  onClick={() => {
                    setShowModal(false);
                    setPhoneNumber('');
                    setMessage('');
                  }}
                  className="px-4 py-2 bg-gray-600 hover:bg-gray-700 text-white rounded transition-colors"
                  disabled={loading}
                >
                  Cancel
                </button>
                <button
                  onClick={handleSend}
                  disabled={loading || !phoneNumber.trim()}
                  className="px-4 py-2 bg-green-600 hover:bg-green-700 text-white rounded transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
                >
                  {loading ? 'Sending...' : 'Send'}
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </>
  );
}

