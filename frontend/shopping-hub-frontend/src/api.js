import axios from 'axios';
import { getAuthToken, logout } from './authUtils';

/**
 * One pre-configured HTTP client for the whole app.
 * - Base URL comes from the VITE_API_URL environment variable (see .env.example).
 * - A request interceptor attaches "Authorization: Bearer <jwt>" to every call.
 * - A response interceptor logs the user out when the server says the token is invalid/expired.
 */
const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || 'http://localhost:8081/api',
  headers: { 'Content-Type': 'application/json' },
  timeout: 15000,
});

api.interceptors.request.use((config) => {
  const token = getAuthToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status;
    const isAuthCall = error.config?.url?.startsWith('/auth/');
    if (status === 401 && !isAuthCall && getAuthToken()) {
      logout();
      window.dispatchEvent(new Event('auth:expired'));
    }
    return Promise.reject(error);
  }
);

/** Turns any API error into a human-readable sentence (uses the backend's ApiError JSON). */
export const getErrorMessage = (error, fallback = 'Something went wrong. Please try again.') => {
  const data = error?.response?.data;
  if (data?.fieldErrors) {
    return Object.entries(data.fieldErrors)
      .map(([field, msg]) => `${field}: ${msg}`)
      .join('\n');
  }
  if (data?.message) return data.message;
  if (error?.code === 'ERR_NETWORK') return 'Cannot reach the server. Is the backend running?';
  return fallback;
};

export default api;
