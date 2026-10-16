import axios from 'axios';

import { ApiError } from './api-error';
export { ApiError } from './api-error';
import { normalizeApiPayload } from './api-error-payload';
export const apiClient = axios.create({
  baseURL: '/', timeout: 30_000, headers: { Accept: 'application/json' },
});
// Tokens are held by the HttpOnly BFF; the browser never receives them.
apiClient.interceptors.response.use((response) => response, async (error: unknown) => {
  if (!axios.isAxiosError(error)) return Promise.reject(error);
  const status = error.response?.status ?? 0;
  if (status === 401 && typeof window !== 'undefined' && !error.config?.url?.includes('/api/auth/')) window.dispatchEvent(new Event('auth:expired'));
  let body: unknown = error.response?.data;
  if (typeof Blob !== 'undefined' && body instanceof Blob) {
    try { body = JSON.parse(await body.text()); } catch { body = undefined; }
  }
  const { message, fields, code } = normalizeApiPayload(status, body);
  return Promise.reject(new ApiError(message, status, code,
    fields, error.response?.headers['x-trace-id']));
});
