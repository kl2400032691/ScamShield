/**
 * Central API client for communicating ONLY with the Spring Boot backend.
 *
 * Interview note:
 * - React never talks directly to FastAPI or Gemini.
 * - JWT is attached automatically as "Authorization: Bearer <token>".
 * - On 401 (expired/invalid token), we trigger onUnauthorized so the user
 *   returns cleanly to the Login screen.
 */

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1').replace(/\/$/, '');
const TOKEN_KEY = 'scamshield_token';

export function getStoredToken() {
  return localStorage.getItem(TOKEN_KEY);
}

export function setStoredToken(token) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_KEY);
  }
}

export class ApiClientError extends Error {
  constructor(message, status, details = {}) {
    super(message);
    this.name = 'ApiClientError';
    this.status = status;
    this.details = details;
  }
}

let unauthorizedHandler = null;
export function setUnauthorizedHandler(fn) {
  unauthorizedHandler = fn;
}

async function request(path, { method = 'GET', body, auth = true } = {}) {
  const headers = {};
  const isForm = body instanceof FormData;
  if (body !== undefined && !isForm) {
    headers['Content-Type'] = 'application/json';
  }
  if (auth) {
    const token = getStoredToken();
    if (token) {
      headers.Authorization = `Bearer ${token}`;
    }
  }

  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      method,
      headers,
      body: isForm ? body : body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiClientError(
      'Could not reach the ScamShield backend. Check that the server is running.',
      0
    );
  }

  if (response.status === 204) {
    return null;
  }

  const contentType = response.headers.get('content-type') || '';
  const data = contentType.includes('application/json') ? await response.json() : null;

  if (!response.ok) {
    if (response.status === 401 && auth && unauthorizedHandler) {
      unauthorizedHandler();
    }
    throw new ApiClientError(
      data?.message || `Request failed (${response.status}).`,
      response.status,
      data?.details || {}
    );
  }

  return data;
}

export const api = {
  register: (payload) => request('/auth/register', { method: 'POST', body: payload, auth: false }),
  login: (payload) => request('/auth/login', { method: 'POST', body: payload, auth: false }),
  me: () => request('/auth/me'),

  createScan: (message, language = 'en') =>
    request('/scans', { method: 'POST', body: { message, language } }),

  scanScreenshot: (file) => {
    const form = new FormData();
    form.append('file', file);
    return request('/scans/screenshot', { method: 'POST', body: form });
  },

  listScans: ({ page = 0, size = 10, verdict = '' } = {}) => {
    const params = new URLSearchParams({ page: String(page), size: String(size) });
    if (verdict) params.set('verdict', verdict);
    return request(`/scans?${params.toString()}`);
  },

  getScan: (scanId) => request(`/scans/${scanId}`),
  deleteScan: (scanId) => request(`/scans/${scanId}`, { method: 'DELETE' }),

  submitFeedback: (scanId, payload) =>
    request(`/scans/${scanId}/feedback`, { method: 'POST', body: payload }),

  getDashboardSummary: () => request('/dashboard/summary'),
};
