const configuredBase = String(import.meta.env.VITE_API_BASE_URL || '').trim();
const API_BASE_URL = configuredBase.replace(/\/+$/, '');

export function apiUrl(path) {
  const normalizedPath = String(path || '').startsWith('/') ? String(path) : '/' + String(path || '');
  return API_BASE_URL + normalizedPath;
}

export { API_BASE_URL };

/**
 * Send an API request to the configured backend. If that host is unreachable
 * (including browser CORS/network failures), retry the same authenticated
 * request through the Vercel same-origin API route.
 */
export async function apiFetch(path, options = {}) {
  const primaryUrl = apiUrl(path);
  try {
    return await fetch(primaryUrl, options);
  } catch (primaryError) {
    let sameOrigin = false;
    try {
      sameOrigin = new URL(primaryUrl, window.location.origin).origin === window.location.origin;
    } catch {}
    if (sameOrigin) {
      throw new Error('HELIX API is unreachable. Check the network connection and backend health.');
    }
    try {
      return await fetch(path, options);
    } catch {
      throw new Error('HELIX could not reach the configured API server or its same-origin API route. Check the API base URL, CORS allowed origins, and backend health.');
    }
  }
}
