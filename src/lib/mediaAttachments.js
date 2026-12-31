import { deleteDoc, doc, getDoc, serverTimestamp, setDoc } from 'firebase/firestore';
import { deleteObject, getDownloadURL, ref, uploadBytesResumable } from 'firebase/storage';
import { auth, db, storage } from './firebase';

export const MAX_ATTACHMENT_BYTES = 1024 * 1024 * 1024;
export const MAX_ATTACHMENTS_PER_MESSAGE = 10;
const MIME_BY_EXTENSION = {
  png:'image/png',jpg:'image/jpeg',jpeg:'image/jpeg',webp:'image/webp',gif:'image/gif',
  mp4:'video/mp4',mov:'video/quicktime',webm:'video/webm',
  pdf:'application/pdf',docx:'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
  txt:'text/plain',csv:'text/csv',js:'text/javascript',ts:'text/typescript',
  py:'text/x-python',java:'text/x-java-source',zip:'application/zip',tar:'application/x-tar',gz:'application/gzip',
  mp3:'audio/mpeg',wav:'audio/wav',m4a:'audio/mp4'
};
const CATEGORY_BY_EXTENSION = {
  png:'image',jpg:'image',jpeg:'image',webp:'image',gif:'image',mp4:'video',mov:'video',webm:'video',
  pdf:'document',docx:'document',txt:'document',csv:'document',js:'code',ts:'code',py:'code',java:'code',
  mp3:'audio',wav:'audio',m4a:'audio',zip:'archive',tar:'archive',gz:'archive'
};
const SAFE_MIME_TYPES = new Set(Object.values(MIME_BY_EXTENSION));
const extensionOf = name => String(name || '').split('.').pop()?.toLowerCase() || '';
function safeFileName(name) {
  const ext=extensionOf(name);
  const base=String(name || 'attachment').replace(/\\.[^.]*$/,'').normalize('NFKD').replace(/[^a-zA-Z0-9_-]+/g,'-').replace(/^-+|-+$/g,'').slice(0,100)||'attachment';
  return ext ? `${base}.${ext.replace(/[^a-z0-9]/g,'').slice(0,10)}` : base;
}
function describeFile(file) {
  const ext=extensionOf(file.name),category=CATEGORY_BY_EXTENSION[ext],expected=MIME_BY_EXTENSION[ext];
  if(!category||!expected)throw new Error('This file type is not supported by HELIX Universal Attachments.');
  const contentType=file.type&&SAFE_MIME_TYPES.has(file.type)?file.type:expected;
  if(contentType!==expected&&!(ext==='js'&&contentType==='application/javascript')&&!(ext==='ts'&&contentType==='application/typescript'))throw new Error('The selected file type does not match its extension.');
  if(!Number.isFinite(file.size)||file.size<=0)throw new Error('The selected file is empty.');
  if(file.size>MAX_ATTACHMENT_BYTES)throw new Error('HELIX supports files up to 1 GB each.');
  return {category,contentType};
}
export async function uploadAttachment(file,{onProgress=()=>{}}={}) {
  const user=auth?.currentUser;
  if(!user||!db||!storage)throw new Error('Sign in to HELIX before uploading files.');
  const {category,contentType}=describeFile(file),id=crypto.randomUUID();
  const storagePath=`media/${user.uid}/${id}/${safeFileName(file.name)}`,objectRef=ref(storage,storagePath);
  const task=uploadBytesResumable(objectRef,file,{contentType,customMetadata:{ownerUid:user.uid,attachmentId:id,category}});
  await new Promise((resolve,reject)=>task.on('state_changed',snapshot=>onProgress(Math.round(snapshot.bytesTransferred/snapshot.totalBytes*100)),reject,resolve));
  try {
    const metadata={userId:user.uid,fileName:String(file.name).slice(0,180),storagePath,contentType,size:file.size,category,createdAt:serverTimestamp()};
    await setDoc(doc(db,'users',user.uid,'attachments',id),metadata);
    const downloadUrl=await getDownloadURL(objectRef);
    return {id,name:metadata.fileName,contentType,size:file.size,category,storagePath,downloadUrl};
  } catch(error) {
    await deleteObject(objectRef).catch(()=>{});
    throw error;
  }
}
export async function loadAttachment(uid,id) {
  if(!db||!storage||!uid||!id)return null;
  const snapshot=await getDoc(doc(db,'users',uid,'attachments',id));
  if(!snapshot.exists())return null;
  const metadata=snapshot.data(),downloadUrl=await getDownloadURL(ref(storage,metadata.storagePath));
  return {id,name:metadata.fileName,contentType:metadata.contentType,size:metadata.size,category:metadata.category,storagePath:metadata.storagePath,downloadUrl};
}
export async function deleteAttachment(attachment) {
  const user=auth?.currentUser;
  if(!user||!attachment?.id||!attachment.storagePath)throw new Error('Sign in to manage attachments.');
  await deleteObject(ref(storage,attachment.storagePath)).catch(error=>{if(error?.code!=='storage/object-not-found')throw error;});
  await deleteDoc(doc(db,'users',user.uid,'attachments',attachment.id));
}
