import { X, Filter, Search } from 'lucide-react';

export interface FilterState {
  country: string;
  vendor: string;
  port: string;
  minRisk: number;
  maxRisk: number;
  source: string;
  search: string;
  dateFrom?: string;
  dateTo?: string;
}

interface FiltersPanelProps {
  filters: FilterState;
  onFiltersChange: (filters: FilterState) => void;
  onClose?: () => void;
  vendors?: string[];
  countries?: string[];
  ports?: number[];
}

export function FiltersPanel({
  filters,
  onFiltersChange,
  onClose,
  vendors = [],
  countries = [],
  ports = [],
}: FiltersPanelProps) {
  const updateFilter = (key: keyof FilterState, value: any) => {
    onFiltersChange({ ...filters, [key]: value });
  };

  const clearFilters = () => {
    onFiltersChange({
      country: '',
      vendor: '',
      port: '',
      minRisk: 0,
      maxRisk: 100,
      source: 'all',
      search: '',
      dateFrom: undefined,
      dateTo: undefined,
    });
  };

  const hasActiveFilters = 
    filters.country !== '' ||
    filters.vendor !== '' ||
    filters.port !== '' ||
    filters.minRisk > 0 ||
    filters.maxRisk < 100 ||
    filters.source !== 'all' ||
    filters.search !== '' ||
    filters.dateFrom !== undefined ||
    filters.dateTo !== undefined;

  return (
    <div className="bg-dark-surface border border-dark-border rounded-lg p-6">
      <div className="flex items-center justify-between mb-4">
        <h3 className="text-lg font-semibold text-white flex items-center gap-2">
          <Filter size={20} />
          Filters
        </h3>
        <div className="flex items-center gap-2">
          {hasActiveFilters && (
            <button
              onClick={clearFilters}
              className="px-3 py-1.5 text-sm bg-gray-600 hover:bg-gray-700 text-white rounded transition-colors"
            >
              Clear All
            </button>
          )}
          {onClose && (
            <button
              onClick={onClose}
              className="p-1 hover:bg-dark-bg rounded transition-colors"
            >
              <X size={18} className="text-gray-400" />
            </button>
          )}
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
        {/* Search */}
        <div className="lg:col-span-2">
          <label className="block text-xs text-gray-400 mb-1 flex items-center gap-1">
            <Search size={14} />
            Search
          </label>
          <input
            type="text"
            value={filters.search}
            onChange={(e) => updateFilter('search', e.target.value)}
            placeholder="IP, vendor, model, CVE..."
            className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white text-sm placeholder-gray-500 focus:outline-none focus:border-blue-500"
          />
        </div>

        {/* Country */}
        <div>
          <label className="block text-xs text-gray-400 mb-1">Country</label>
          <input
            type="text"
            value={filters.country}
            onChange={(e) => updateFilter('country', e.target.value)}
            placeholder="e.g., IN, US, CN"
            className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white text-sm placeholder-gray-500 focus:outline-none focus:border-blue-500"
            list="countries-list"
          />
          {countries.length > 0 && (
            <datalist id="countries-list">
              {countries.map((country) => (
                <option key={country} value={country} />
              ))}
            </datalist>
          )}
        </div>

        {/* Vendor */}
        <div>
          <label className="block text-xs text-gray-400 mb-1">Vendor</label>
          <input
            type="text"
            value={filters.vendor}
            onChange={(e) => updateFilter('vendor', e.target.value)}
            placeholder="e.g., Hikvision, Dahua"
            className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white text-sm placeholder-gray-500 focus:outline-none focus:border-blue-500"
            list="vendors-list"
          />
          {vendors.length > 0 && (
            <datalist id="vendors-list">
              {vendors.map((vendor) => (
                <option key={vendor} value={vendor} />
              ))}
            </datalist>
          )}
        </div>

        {/* Port */}
        <div>
          <label className="block text-xs text-gray-400 mb-1">Port</label>
          <input
            type="text"
            value={filters.port}
            onChange={(e) => updateFilter('port', e.target.value)}
            placeholder="e.g., 554, 80, 8080"
            className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white text-sm placeholder-gray-500 focus:outline-none focus:border-blue-500"
            list="ports-list"
          />
          {ports.length > 0 && (
            <datalist id="ports-list">
              {ports.map((port) => (
                <option key={port} value={port.toString()} />
              ))}
            </datalist>
          )}
        </div>

        {/* Risk Score Range */}
        <div className="lg:col-span-2">
          <label className="block text-xs text-gray-400 mb-1">
            Risk Score: {filters.minRisk} - {filters.maxRisk}
          </label>
          <div className="flex items-center gap-3">
            <input
              type="range"
              min="0"
              max="100"
              value={filters.minRisk}
              onChange={(e) => updateFilter('minRisk', parseInt(e.target.value))}
              className="flex-1"
            />
            <input
              type="range"
              min="0"
              max="100"
              value={filters.maxRisk}
              onChange={(e) => updateFilter('maxRisk', parseInt(e.target.value))}
              className="flex-1"
            />
          </div>
          <div className="flex justify-between text-xs text-gray-500 mt-1">
            <span>0</span>
            <span>50</span>
            <span>100</span>
          </div>
        </div>

        {/* Source */}
        <div>
          <label className="block text-xs text-gray-400 mb-1">Source</label>
          <select
            value={filters.source}
            onChange={(e) => updateFilter('source', e.target.value)}
            className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white text-sm focus:outline-none focus:border-blue-500"
          >
            <option value="all">All Sources</option>
            <option value="shodan">Shodan</option>
            <option value="global">Global Scan</option>
            <option value="onvif">ONVIF</option>
            <option value="merged">Merged</option>
          </select>
        </div>

        {/* Date Range */}
        <div>
          <label className="block text-xs text-gray-400 mb-1">Date From</label>
          <input
            type="date"
            value={filters.dateFrom || ''}
            onChange={(e) => updateFilter('dateFrom', e.target.value || undefined)}
            className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white text-sm focus:outline-none focus:border-blue-500"
          />
        </div>

        <div>
          <label className="block text-xs text-gray-400 mb-1">Date To</label>
          <input
            type="date"
            value={filters.dateTo || ''}
            onChange={(e) => updateFilter('dateTo', e.target.value || undefined)}
            className="w-full px-3 py-2 bg-dark-bg border border-dark-border rounded text-white text-sm focus:outline-none focus:border-blue-500"
          />
        </div>
      </div>

      {hasActiveFilters && (
        <div className="mt-4 pt-4 border-t border-dark-border">
          <div className="flex flex-wrap gap-2">
            {filters.country && (
              <span className="px-2 py-1 bg-blue-600/30 text-blue-300 text-xs rounded">
                Country: {filters.country}
              </span>
            )}
            {filters.vendor && (
              <span className="px-2 py-1 bg-blue-600/30 text-blue-300 text-xs rounded">
                Vendor: {filters.vendor}
              </span>
            )}
            {filters.port && (
              <span className="px-2 py-1 bg-blue-600/30 text-blue-300 text-xs rounded">
                Port: {filters.port}
              </span>
            )}
            {filters.source !== 'all' && (
              <span className="px-2 py-1 bg-blue-600/30 text-blue-300 text-xs rounded">
                Source: {filters.source}
              </span>
            )}
            {(filters.minRisk > 0 || filters.maxRisk < 100) && (
              <span className="px-2 py-1 bg-blue-600/30 text-blue-300 text-xs rounded">
                Risk: {filters.minRisk}-{filters.maxRisk}
              </span>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
