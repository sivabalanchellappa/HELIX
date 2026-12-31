import { deleteDoc, doc, getDoc, serverTimestamp, setDoc } from 'firebase/firestore';
import { deleteObject, getDownloadURL, ref, uploadBytesResumable } from 'firebase/storage';
import { auth, db, storage } from './firebase';

export { MAX_ATTACHMENT_BYTES, MAX_ATTACHMENTS_PER_MESSAGE } from './mediaAttachmentPolicy.js';
import { describeAttachment } from './mediaAttachmentPolicy.js';

const extensionOf = name => String(name || '').split('.').pop()?.toLowerCase() || '';
function safeFileName(name) {
  const ext=extensionOf(name);
  const base=String(name || 'attachment').replace(/\\.[^.]*$/,'').normalize('NFKD').replace(/[^a-zA-Z0-9_-]+/g,'-').replace(/^-+|-+$/g,'').slice(0,100)||'attachment';
  return ext ? `${base}.${ext.replace(/[^a-z0-9]/g,'').slice(0,10)}` : base;
}
function describeFile(file) {
  return describeAttachment(file.name, file.size);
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
