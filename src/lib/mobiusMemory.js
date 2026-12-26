import { collection, deleteDoc, doc, getDocs, limit, orderBy, query, setDoc } from 'firebase/firestore';
import { auth, db } from './firebase';

const localKey = uid => 'helix.mobius.tasks.v1.' + uid;
const allowedStatuses = new Set(['planning','awaiting_approval','running','completed','failed','cancelled']);

function cleanTask(task, uid) {
  const status = allowedStatuses.has(task.status) ? task.status : 'planning';
  return {
    userId: uid,
    title: String(task.title || task.prompt || 'Mobius task').slice(0, 120),
    prompt: String(task.prompt || '').slice(0, 4000),
    status,
    reply: String(task.reply || '').slice(0, 2000),
    createdAt: Number(task.createdAt) || Date.now(),
    updatedAt: Number(task.updatedAt) || Date.now(),
    platform: String(task.platform || 'web').slice(0, 20)
  };
}

function readLocal(uid) {
  try {
    const value = JSON.parse(localStorage.getItem(localKey(uid)) || '[]');
    return Array.isArray(value) ? value.slice(0, 50) : [];
  } catch { return []; }
}

function writeLocal(uid, tasks) {
  try { localStorage.setItem(localKey(uid), JSON.stringify(tasks.slice(0, 50))); } catch {}
}

export async function loadMobiusTasks() {
  const uid = auth?.currentUser?.uid;
  if (!uid) return [];
  const local = readLocal(uid);
  if (!db) return local.sort((a,b) => b.updatedAt - a.updatedAt);
  try {
    const snapshot = await getDocs(query(collection(db, 'users', uid, 'mobiusTasks'), orderBy('updatedAt', 'desc'), limit(50)));
    const remote = snapshot.docs.map(item => ({ id: item.id, ...item.data() }));
    writeLocal(uid, remote);
    return remote;
  } catch {
    return local.sort((a,b) => b.updatedAt - a.updatedAt);
  }
}

export async function saveMobiusTask(task) {
  const uid = auth?.currentUser?.uid;
  if (!uid || !task?.id) return false;
  const safe = cleanTask(task, uid);
  const local = readLocal(uid).filter(item => item.id !== task.id);
  writeLocal(uid, [{ id: task.id, ...safe }, ...local].sort((a,b) => b.updatedAt - a.updatedAt));
  if (!db) return false;
  try {
    await setDoc(doc(db, 'users', uid, 'mobiusTasks', task.id), safe, { merge: true });
    return true;
  } catch { return false; }
}

export async function deleteMobiusTask(taskId) {
  const uid = auth?.currentUser?.uid;
  if (!uid || !taskId) return;
  writeLocal(uid, readLocal(uid).filter(item => item.id !== taskId));
  if (db) {
    try { await deleteDoc(doc(db, 'users', uid, 'mobiusTasks', taskId)); } catch {}
  }
}
