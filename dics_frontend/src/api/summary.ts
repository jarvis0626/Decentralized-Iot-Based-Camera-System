import { apiClient } from './client';
import type { SummaryDto } from '../types';

export const summaryApi = {
  getSummary: async (): Promise<SummaryDto> => {
    const response = await apiClient.get<SummaryDto>('/api/summary');
    return response.data;
  },
};

