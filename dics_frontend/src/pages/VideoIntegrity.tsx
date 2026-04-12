import { useState } from 'react';
import { Shield, CheckCircle2, XCircle, Upload, Search, Clock, FileCheck } from 'lucide-react';
import { videoIntegrityApi } from '../api/videoIntegrity';
import type { VideoMetadata, VerifyResponse } from '../api/videoIntegrity';

export function VideoIntegrity() {
  const [activeTab, setActiveTab] = useState<'submit' | 'verify'>('submit');
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<VerifyResponse | null>(null);
  const [submitResult, setSubmitResult] = useState<any>(null);
  const [error, setError] = useState<string | null>(null);

  const [formData, setFormData] = useState<VideoMetadata>({
    camera_id: '',
    dvr_id: '',
    segment_start: '',
    segment_end: '',
    file_size_bytes: 0,
    firmware_version: '',
  });

  const handleInputChange = (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
    const { name, value } = e.target;
    setFormData((prev) => ({
      ...prev,
      [name]: name === 'file_size_bytes' 
        ? parseInt(value) || 0 
        : value,
    }));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    setSubmitResult(null);

    try {
      const response = await videoIntegrityApi.submitSegment(formData);
      setSubmitResult(response);
      setError(null);
    } catch (err: any) {
      setError(err.response?.data?.message || err.message || 'Failed to submit video segment');
      setSubmitResult(null);
    } finally {
      setLoading(false);
    }
  };

  const handleVerify = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    setResult(null);

    try {
      const response = await videoIntegrityApi.verifyIntegrity(formData);
      setResult(response);
      setError(null);
    } catch (err: any) {
      setError(err.response?.data?.message || err.message || 'Failed to verify integrity');
      setResult(null);
    } finally {
      setLoading(false);
    }
  };

  const formatDateTime = (dateString: string) => {
    if (!dateString) return '';
    try {
      return new Date(dateString).toLocaleString();
    } catch {
      return dateString;
    }
  };

  return (
    <div className="p-8 ml-64">
      <div className="max-w-6xl mx-auto">
        {/* Header */}
        <div className="mb-8">
          <div className="flex items-center gap-3 mb-2">
            <Shield className="text-blue-500" size={32} />
            <h1 className="text-3xl font-bold text-white">Video Integrity Verification</h1>
          </div>
          <p className="text-gray-400">
            Blockchain-based video integrity verification for CCTV/DVR segments
          </p>
        </div>

        {/* Tabs */}
        <div className="flex gap-4 mb-6 border-b border-dark-border">
          <button
            onClick={() => {
              setActiveTab('submit');
              setResult(null);
              setSubmitResult(null);
              setError(null);
            }}
            className={`px-6 py-3 font-medium transition-colors border-b-2 ${
              activeTab === 'submit'
                ? 'border-blue-500 text-blue-500'
                : 'border-transparent text-gray-400 hover:text-white'
            }`}
          >
            <Upload size={18} className="inline mr-2" />
            Submit Segment
          </button>
          <button
            onClick={() => {
              setActiveTab('verify');
              setResult(null);
              setSubmitResult(null);
              setError(null);
            }}
            className={`px-6 py-3 font-medium transition-colors border-b-2 ${
              activeTab === 'verify'
                ? 'border-blue-500 text-blue-500'
                : 'border-transparent text-gray-400 hover:text-white'
            }`}
          >
            <Search size={18} className="inline mr-2" />
            Verify Integrity
          </button>
        </div>

        {/* Error Message */}
        {error && (
          <div className="mb-6 p-4 bg-red-500/10 border border-red-500/50 rounded-lg">
            <div className="flex items-center gap-2 text-red-400">
              <XCircle size={20} />
              <span className="font-medium">Error</span>
            </div>
            <p className="text-red-300 mt-2">{error}</p>
          </div>
        )}

        {/* Submit Tab */}
        {activeTab === 'submit' && (
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            {/* Form */}
            <div className="lg:col-span-2">
              <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
                <h2 className="text-xl font-semibold text-white mb-6">
                  Submit Video Segment
                </h2>
                <form onSubmit={handleSubmit} className="space-y-4">
                  <div className="grid grid-cols-2 gap-4">
                    <div>
                      <label className="block text-sm font-medium text-gray-300 mb-2">
                        Camera ID *
                      </label>
                      <input
                        type="text"
                        name="camera_id"
                        value={formData.camera_id}
                        onChange={handleInputChange}
                        required
                        className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-blue-500"
                        placeholder="192.168.1.100"
                      />
                    </div>
                    <div>
                      <label className="block text-sm font-medium text-gray-300 mb-2">
                        DVR ID
                      </label>
                      <input
                        type="text"
                        name="dvr_id"
                        value={formData.dvr_id}
                        onChange={handleInputChange}
                        className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-blue-500"
                        placeholder="DVR-001"
                      />
                    </div>
                  </div>

                  <div className="grid grid-cols-2 gap-4">
                    <div>
                      <label className="block text-sm font-medium text-gray-300 mb-2">
                        Segment Start *
                      </label>
                      <input
                        type="datetime-local"
                        name="segment_start"
                        value={formData.segment_start}
                        onChange={handleInputChange}
                        required
                        className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-blue-500"
                      />
                    </div>
                    <div>
                      <label className="block text-sm font-medium text-gray-300 mb-2">
                        Segment End *
                      </label>
                      <input
                        type="datetime-local"
                        name="segment_end"
                        value={formData.segment_end}
                        onChange={handleInputChange}
                        required
                        className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-blue-500"
                      />
                    </div>
                  </div>

                  <div>
                    <label className="block text-sm font-medium text-gray-300 mb-2">
                      File Size (bytes)
                      <span className="text-xs text-gray-500 ml-2">(Optional - will be estimated if not provided)</span>
                    </label>
                    <input
                      type="number"
                      name="file_size_bytes"
                      value={formData.file_size_bytes}
                      onChange={handleInputChange}
                      className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-blue-500"
                      placeholder="1073741824 (optional)"
                    />
                  </div>

                  <div>
                    <label className="block text-sm font-medium text-gray-300 mb-2">
                      Firmware Version
                    </label>
                    <input
                      type="text"
                      name="firmware_version"
                      value={formData.firmware_version}
                      onChange={handleInputChange}
                      className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-blue-500"
                      placeholder="v2.1.0"
                    />
                  </div>

                  <button
                    type="submit"
                    disabled={loading}
                    className="w-full py-3 bg-blue-600 hover:bg-blue-700 text-white font-medium rounded-lg transition-colors disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center gap-2"
                  >
                    {loading ? (
                      <>
                        <Clock className="animate-spin" size={20} />
                        Submitting...
                      </>
                    ) : (
                      <>
                        <Upload size={20} />
                        Submit to Blockchain
                      </>
                    )}
                  </button>
                </form>
              </div>
            </div>

            {/* Result Panel */}
            <div className="lg:col-span-1">
              {submitResult && (
                <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
                  <h3 className="text-lg font-semibold text-white mb-4 flex items-center gap-2">
                    <CheckCircle2 className="text-green-500" size={20} />
                    Submission Success
                  </h3>
                  <div className="space-y-3 text-sm">
                    <div>
                      <span className="text-gray-400">Status:</span>
                      <span className="ml-2 text-green-400 font-medium">
                        {submitResult.status}
                      </span>
                    </div>
                    <div>
                      <span className="text-gray-400">Hash Log ID:</span>
                      <span className="ml-2 text-white font-mono">
                        {submitResult.hashLogId}
                      </span>
                    </div>
                    <div>
                      <span className="text-gray-400">Canonical Hash:</span>
                      <div className="mt-1 p-2 bg-dark-bg rounded font-mono text-xs text-white break-all">
                        {submitResult.canonicalHash}
                      </div>
                    </div>
                    {submitResult.blockchainTxId && (
                      <div>
                        <span className="text-gray-400">Blockchain TX ID:</span>
                        <div className="mt-1 p-2 bg-dark-bg rounded font-mono text-xs text-blue-400 break-all">
                          {submitResult.blockchainTxId}
                        </div>
                      </div>
                    )}
                  </div>
                </div>
              )}
            </div>
          </div>
        )}

        {/* Verify Tab */}
        {activeTab === 'verify' && (
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            {/* Form */}
            <div className="lg:col-span-2">
              <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
                <h2 className="text-xl font-semibold text-white mb-6">
                  Verify Video Integrity
                </h2>
                <form onSubmit={handleVerify} className="space-y-4">
                  <div className="grid grid-cols-2 gap-4">
                    <div>
                      <label className="block text-sm font-medium text-gray-300 mb-2">
                        Camera ID *
                      </label>
                      <input
                        type="text"
                        name="camera_id"
                        value={formData.camera_id}
                        onChange={handleInputChange}
                        required
                        className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-blue-500"
                        placeholder="192.168.1.100"
                      />
                    </div>
                    <div>
                      <label className="block text-sm font-medium text-gray-300 mb-2">
                        DVR ID
                      </label>
                      <input
                        type="text"
                        name="dvr_id"
                        value={formData.dvr_id}
                        onChange={handleInputChange}
                        className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-blue-500"
                        placeholder="DVR-001"
                      />
                    </div>
                  </div>

                  <div className="grid grid-cols-2 gap-4">
                    <div>
                      <label className="block text-sm font-medium text-gray-300 mb-2">
                        Segment Start *
                      </label>
                      <input
                        type="datetime-local"
                        name="segment_start"
                        value={formData.segment_start}
                        onChange={handleInputChange}
                        required
                        className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-blue-500"
                      />
                    </div>
                    <div>
                      <label className="block text-sm font-medium text-gray-300 mb-2">
                        Segment End *
                      </label>
                      <input
                        type="datetime-local"
                        name="segment_end"
                        value={formData.segment_end}
                        onChange={handleInputChange}
                        required
                        className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-blue-500"
                      />
                    </div>
                  </div>

                  <div>
                    <label className="block text-sm font-medium text-gray-300 mb-2">
                      File Size (bytes)
                      <span className="text-xs text-gray-500 ml-2">(Optional - will be estimated if not provided)</span>
                    </label>
                    <input
                      type="number"
                      name="file_size_bytes"
                      value={formData.file_size_bytes}
                      onChange={handleInputChange}
                      className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-blue-500"
                      placeholder="1073741824 (optional)"
                    />
                  </div>

                  <div>
                    <label className="block text-sm font-medium text-gray-300 mb-2">
                      Firmware Version
                    </label>
                    <input
                      type="text"
                      name="firmware_version"
                      value={formData.firmware_version}
                      onChange={handleInputChange}
                      className="w-full px-4 py-2 bg-dark-bg border border-dark-border rounded-lg text-white focus:outline-none focus:ring-2 focus:ring-blue-500"
                      placeholder="v2.1.0"
                    />
                  </div>

                  <button
                    type="submit"
                    disabled={loading}
                    className="w-full py-3 bg-green-600 hover:bg-green-700 text-white font-medium rounded-lg transition-colors disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center gap-2"
                  >
                    {loading ? (
                      <>
                        <Clock className="animate-spin" size={20} />
                        Verifying...
                      </>
                    ) : (
                      <>
                        <FileCheck size={20} />
                        Verify Integrity
                      </>
                    )}
                  </button>
                </form>
              </div>
            </div>

            {/* Result Panel */}
            <div className="lg:col-span-1">
              {result && (
                <div
                  className={`bg-dark-surface border rounded-lg p-6 ${
                    result.is_valid
                      ? 'border-green-500/50'
                      : 'border-red-500/50'
                  }`}
                >
                  <div className="flex items-center gap-2 mb-4">
                    {result.is_valid ? (
                      <>
                        <CheckCircle2 className="text-green-500" size={24} />
                        <h3 className="text-lg font-semibold text-green-400">
                          Integrity Verified
                        </h3>
                      </>
                    ) : (
                      <>
                        <XCircle className="text-red-500" size={24} />
                        <h3 className="text-lg font-semibold text-red-400">
                          Tampering Detected
                        </h3>
                      </>
                    )}
                  </div>

                  <div className="space-y-3 text-sm">
                    <div>
                      <span className="text-gray-400">Status:</span>
                      <span
                        className={`ml-2 font-medium ${
                          result.is_valid ? 'text-green-400' : 'text-red-400'
                        }`}
                      >
                        {result.is_valid ? 'Valid' : 'Tampered'}
                      </span>
                    </div>

                    <div>
                      <span className="text-gray-400">Message:</span>
                      <p className="mt-1 text-white">{result.message}</p>
                    </div>

                    <div className="pt-3 border-t border-dark-border">
                      <span className="text-gray-400 text-xs">Stored Hash:</span>
                      <div className="mt-1 p-2 bg-dark-bg rounded font-mono text-xs text-white break-all">
                        {result.stored_hash}
                      </div>
                    </div>

                    <div>
                      <span className="text-gray-400 text-xs">Computed Hash:</span>
                      <div className="mt-1 p-2 bg-dark-bg rounded font-mono text-xs text-white break-all">
                        {result.computed_hash}
                      </div>
                    </div>

                    {result.blockchain_tx_id && (
                      <div>
                        <span className="text-gray-400 text-xs">Blockchain TX ID:</span>
                        <div className="mt-1 p-2 bg-dark-bg rounded font-mono text-xs text-blue-400 break-all">
                          {result.blockchain_tx_id}
                        </div>
                      </div>
                    )}

                    <div>
                      <span className="text-gray-400 text-xs">Verified At:</span>
                      <p className="mt-1 text-white text-xs">
                        {formatDateTime(result.verification_timestamp)}
                      </p>
                    </div>
                  </div>
                </div>
              )}
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

