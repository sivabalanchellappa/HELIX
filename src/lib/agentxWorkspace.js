import { collection, deleteDoc, doc, getDocs, limit, orderBy, query, setDoc } from 'firebase/firestore';
import { db } from './firebase';

const tasksRef = uid => collection(db, 'users', uid, 'agentTasks');

export async function loadAgentTasks(uid) {
  if (!db || !uid) return [];
  const snapshot = await getDocs(query(tasksRef(uid), orderBy('updatedAt', 'desc'), limit(30)));
  return snapshot.docs.map(item => ({ id: item.id, ...item.data() }));
}

export async function saveAgentTask(uid, task) {
  if (!db || !uid || !task?.id) return;
  const payload = {
    userId: uid,
    title: String(task.title || 'Untitled task').slice(0, 120),
    objective: String(task.objective || '').slice(0, 4000),
    mode: ['fast', 'balanced', 'deep'].includes(task.mode) ? task.mode : 'balanced',
    status: task.status || 'awaiting_approval',
    plan: task.plan && !Array.isArray(task.plan) && typeof task.plan === 'object' ? task.plan : { title: task.title, objective: task.objective, successCriteria: [], risks: [], tasks: Array.isArray(task.plan) ? task.plan.slice(0, 6) : [] },
    outputs: task.outputs && typeof task.outputs === 'object' ? task.outputs : {},
    agentStatuses: task.agentStatuses && typeof task.agentStatuses === 'object' ? task.agentStatuses : {},
    approved: Boolean(task.approved),
    activeAgent: String(task.activeAgent || '').slice(0, 40),
    review: task.review || null,
    error: String(task.error || '').slice(0, 1000),
    createdAt: Number(task.createdAt || Date.now()),
    updatedAt: Number(task.updatedAt || Date.now()),
    completedAt: task.completedAt ? Number(task.completedAt) : null
  };
  await setDoc(doc(db, 'users', uid, 'agentTasks', task.id), payload, { merge: true });
}

export async function deleteAgentTask(uid, taskId) {
  if (!db || !uid || !taskId) return;
  await deleteDoc(doc(db, 'users', uid, 'agentTasks', taskId));
}
