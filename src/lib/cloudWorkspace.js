import {
  collection, doc, getDoc, getDocs, orderBy, query, serverTimestamp, setDoc, updateDoc, writeBatch
} from 'firebase/firestore';
import { db, storage } from './firebase';
import { getDownloadURL, ref } from 'firebase/storage';

const userRoot = uid => collection(db, 'users', uid, 'conversations');
export async function loadCloudConversations(uid) {
  if (!db || !uid) return [];
  const snapshot = await getDocs(query(userRoot(uid), orderBy('updatedAt', 'desc')));
  const conversations = await Promise.all(snapshot.docs.map(async item => {
    const messageSnap = await getDocs(query(collection(item.ref, 'messages'), orderBy('createdAt', 'asc')));
    return {
      id: item.id,
      title: item.data().title,
      updatedAt: item.data().updatedAt?.toMillis?.() ?? Date.now(),
      messages: await Promise.all(messageSnap.docs.map(async m => {
        const data = m.data();
        const attachmentIds = Array.isArray(data.attachmentIds) ? data.attachmentIds.slice(0, 10) : [];
        const attachments = await Promise.all(attachmentIds.map(async id => {
          try {
            const attachmentSnap = await getDoc(doc(db, 'users', uid, 'attachments', id));
            if (!attachmentSnap.exists()) return null;
            const metadata = attachmentSnap.data();
            const downloadUrl = await getDownloadURL(ref(storage, metadata.storagePath));
            return { id, name: metadata.fileName, contentType: metadata.contentType, size: metadata.size, category: metadata.category, storagePath: metadata.storagePath, downloadUrl };
          } catch { return null; }
        }));
        return { role: data.role, content: data.content, ...(data.role === 'assistant' ? { agent: data.senderLabel } : {}), attachmentIds, attachments: attachments.filter(Boolean) };
      }))
    };
  }));
  return conversations;
}

// Conversation metadata and messages follow the user-scoped schema in firestore.rules.
export async function saveCloudConversation(uid, conversation, activeAgent = 'Head') {
  if (!db || !uid || !conversation?.id) return;
  const ref = doc(db, 'users', uid, 'conversations', conversation.id);
  const prior = await getDoc(ref);
  const metadata = {
    userId: uid,
    title: String(conversation.title || 'New conversation').slice(0, 120),
    activeAgent: String(activeAgent || 'Head').slice(0, 40),
    lastMessagePreview: String(conversation.messages?.at(-1)?.content || '').slice(0, 300),
    messageCount: Math.min(conversation.messages?.length || 0, 10000),
    updatedAt: serverTimestamp(),
  };
  if (prior.exists()) await updateDoc(ref, metadata);
  else await setDoc(ref, { ...metadata, createdAt: serverTimestamp() });

  // Delete old immutable message docs first, then write the current ordered snapshot.
  const oldMessages = await getDocs(collection(ref, 'messages'));
  for (let offset = 0; offset < oldMessages.docs.length; offset += 450) {
    const batch = writeBatch(db);
    oldMessages.docs.slice(offset, offset + 450).forEach(message => batch.delete(message.ref));
    await batch.commit();
  }
  const current = (conversation.messages || []).slice(0, 200);
  for (let offset = 0; offset < current.length; offset += 450) {
    const batch = writeBatch(db);
    current.slice(offset, offset + 450).forEach((message, index) => {
      const absoluteIndex = offset + index;
      const messageRef = doc(ref, 'messages', `m_${String(absoluteIndex).padStart(4, '0')}`);
      batch.set(messageRef, {
        userId: uid,
        role: message.role === 'assistant' ? 'assistant' : 'user',
        senderLabel: String(message.agent || (message.role === 'assistant' ? activeAgent : 'You')).slice(0, 40),
        content: String(message.content || '').slice(0, 16000),
        ...(Array.isArray(message.attachmentIds) && message.attachmentIds.length ? { attachmentIds: message.attachmentIds.slice(0, 10) } : {}),
        createdAt: serverTimestamp(),
      });
    });
    await batch.commit();
  }
}

export async function deleteCloudConversation(uid, conversationId) {
  if (!db || !uid) return;
  const ref = doc(db, 'users', uid, 'conversations', conversationId);
  const messages = await getDocs(collection(ref, 'messages'));
  const batch = writeBatch(db);
  messages.docs.forEach(message => batch.delete(message.ref));
  batch.delete(ref);
  await batch.commit();
}
