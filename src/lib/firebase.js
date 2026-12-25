import { initializeApp } from 'firebase/app';
import { getAuth, GoogleAuthProvider, signInWithPopup, signOut, createUserWithEmailAndPassword, signInWithEmailAndPassword, sendPasswordResetEmail, updateProfile } from 'firebase/auth';
import { getFirestore } from 'firebase/firestore';
import { getStorage, ref, uploadBytes, getDownloadURL } from 'firebase/storage';

// Firebase Web app config supplied for project gen-lang-client-0422625744.
// This is public client configuration, not a server secret.
const config = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY || 'AIzaSyAsSdSyF1K9N8-DRr1nElnkrPxtE1cI4NI',
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN || 'gen-lang-client-0422625744.firebaseapp.com',
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID || 'gen-lang-client-0422625744',
  storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET || 'gen-lang-client-0422625744.firebasestorage.app',
  messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID || '365675848704',
  appId: import.meta.env.VITE_FIREBASE_APP_ID || '1:365675848704:web:f454074bef1569188ea4e5',
};

export const firebaseEnabled = Boolean(config.apiKey && config.appId);
export const app = firebaseEnabled ? initializeApp(config) : null;
export const auth = app ? getAuth(app) : null;
export const db = app
  ? getFirestore(app, 'ai-studio-android-hitlerai-d5ec51c2-7788-41d2-b4d7-7d248c648e62')
  : null;
export const storage = app ? getStorage(app) : null;

export async function googleSignIn() {
  if (!auth) throw new Error('Firebase is not configured.');
  return signInWithPopup(auth, new GoogleAuthProvider());
}
export async function emailSignUp(email, password, displayName) {
  if (!auth) throw new Error('Firebase is not configured.');
  const credential = await createUserWithEmailAndPassword(auth, email, password);
  if (displayName?.trim()) await updateProfile(credential.user, { displayName: displayName.trim() });
  return credential;
}
export async function emailSignIn(email, password) {
  if (!auth) throw new Error('Firebase is not configured.');
  return signInWithEmailAndPassword(auth, email, password);
}
export async function resetPassword(email) {
  if (!auth) throw new Error('Firebase is not configured.');
  return sendPasswordResetEmail(auth, email);
}
export async function googleSignOut() {
  if (auth) await signOut(auth);
}

export async function getAuthToken() { return auth?.currentUser ? auth.currentUser.getIdToken() : null; }


export async function updateUserProfile({ displayName, photoFile } = {}) {
  if (!auth?.currentUser) throw new Error('Sign in before editing your profile.');
  const next = {};
  if (typeof displayName === 'string') {
    const cleanName = displayName.trim().slice(0, 80);
    if (!cleanName) throw new Error('Enter a profile name.');
    next.displayName = cleanName;
  }
  if (photoFile) {
    if (!photoFile.type?.startsWith('image/')) throw new Error('Choose an image file.');
    if (photoFile.size > 2 * 1024 * 1024) throw new Error('Profile images must be 2 MB or smaller.');
    if (!storage) throw new Error('Firebase Storage is not configured for profile images.');
    const photoRef = ref(storage, `profilePhotos/${auth.currentUser.uid}/avatar`);
    await uploadBytes(photoRef, photoFile, { contentType: photoFile.type });
    next.photoURL = await getDownloadURL(photoRef);
  }
  if (Object.keys(next).length) await updateProfile(auth.currentUser, next);
  return auth.currentUser;
}
