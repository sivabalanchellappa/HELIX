import { initializeApp, applicationDefault, cert, getApps } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';

export function getFirebaseAuth() {
  if (!getApps().length) {
    const projectId = process.env.GOOGLE_CLOUD_PROJECT || 'gen-lang-client-0422625744';
    const raw = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;
    const credential = raw ? cert(JSON.parse(raw)) : applicationDefault();
    initializeApp({ credential, projectId });
  }
  return getAuth();
}

export async function authenticateApiRequest(req, res) {
  const token = String(req.headers.authorization || '').replace(/^Bearer\s+/i, '');
  if (!token) {
    res.status(401).json({ error: 'Sign in is required.' });
    return null;
  }
  try {
    return await getFirebaseAuth().verifyIdToken(token);
  } catch {
    res.status(401).json({ error: 'Your session is invalid or expired. Please sign in again.' });
    return null;
  }
}
