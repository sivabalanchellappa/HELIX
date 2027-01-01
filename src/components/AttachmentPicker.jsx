import React,{useEffect,useRef,useState} from 'react';
import './AttachmentPicker.css';
import {FileText,Film,Image as ImageIcon,Music2,Plus,X,FileArchive} from 'lucide-react';
import {deleteAttachment,downloadAttachment,uploadAttachment} from '../lib/mediaAttachments';
const ACCEPT='.png,.jpg,.jpeg,.webp,.gif,.mp4,.mov,.webm,.pdf,.docx,.txt,.csv,.js,.ts,.py,.java,.zip,.mp3,.wav,.m4a,.tar,.gz';
function formatSize(bytes){if(bytes<1048576)return `${Math.max(1,Math.round(bytes/1024))} KB`;return `${(bytes/1048576).toFixed(bytes>=104857600?0:1)} MB`;}
function AttachmentIcon({category}){if(category==='image')return <ImageIcon size={15}/>;if(category==='video')return <Film size={15}/>;if(category==='audio')return <Music2 size={15}/>;if(category==='archive')return <FileArchive size={15}/>;return <FileText size={15}/>;}
export function AttachmentPicker({attachments=[],setAttachments,onUploadingChange=()=>{},notify}) {
 const inputRef=useRef(null);const [uploads,setUploads]=useState([]);const busy=uploads.length>0;
 const chooseFiles=async event=>{
  const files=Array.from(event.target.files||[]);event.target.value='';if(!files.length)return;
  if(attachments.length+files.length>10){notify('A message can contain up to 10 attachments.');return;}
  onUploadingChange(true);
  try {
  for(const file of files){
   const key=`${file.name}-${file.lastModified}-${file.size}`;setUploads(current=>[...current,{key,name:file.name,progress:0}]);
   try{const result=await uploadAttachment(file,{onProgress:progress=>setUploads(current=>current.map(item=>item.key===key?{...item,progress}:item))});setAttachments(current=>[...current,result]);setUploads(current=>current.filter(item=>item.key!==key));}
   catch(error){setUploads(current=>current.filter(item=>item.key!==key));notify(error.message||`Could not upload ${file.name}.`);}
  }
  } finally { onUploadingChange(false); }
 };
 const remove=async attachment=>{setAttachments(current=>current.filter(item=>item.id!==attachment.id));try{await deleteAttachment(attachment);}catch(error){notify(error.message||'Could not remove attachment.');}};
 return <div className="helix-attachment-picker">
  <input ref={inputRef} type="file" accept={ACCEPT} multiple hidden onChange={chooseFiles}/>
  <button className="attach-btn" type="button" title="Attach image, video, document, code, audio or archive" aria-label="Attach files" onClick={() => inputRef.current?.click()} disabled={busy}><Plus size={20}/></button>
  {(attachments.length>0||uploads.length>0)&&<div className="helix-attachment-draft" aria-live="polite">
   {attachments.map(item=><div className="helix-attachment-chip" key={item.id}><AttachmentIcon category={item.category}/><span title={item.name}>{item.name}</span><small>{formatSize(item.size)}</small><button type="button" aria-label={`Remove ${item.name}`} onClick={() => remove(item)}><X size={13}/></button></div>)}
   {uploads.map(item=><div className="helix-attachment-chip uploading" key={item.key}><FileText size={15}/><span title={item.name}>{item.name}</span><small>{item.progress}%</small><div className="helix-attachment-progress"><i style={{width:`${item.progress}%`}}/></div></div>)}
  </div>}
 </div>;}
function AttachmentItem({item}) {
 const [url,setUrl]=useState('');
 const [error,setError]=useState('');
 useEffect(()=>{
  let active=true,objectUrl='';
  downloadAttachment(item.id).then(value=>{objectUrl=value;if(active)setUrl(value);else URL.revokeObjectURL(value);})
   .catch(reason=>{if(active)setError(reason.message||'Attachment unavailable.');});
  return ()=>{active=false;if(objectUrl)URL.revokeObjectURL(objectUrl);};
 },[item.id]);
 if(error)return <div className="helix-file-attachment" role="status"><AttachmentIcon category={item.category}/><span>{item.name}</span><small>{error}</small></div>;
 if(!url)return <div className="helix-file-attachment" aria-busy="true"><AttachmentIcon category={item.category}/><span>{item.name}</span><small>Loading…</small></div>;
 if(item.category==='image')return <a className="helix-image-attachment" href={url} target="_blank" rel="noreferrer"><img src={url} alt={item.name} loading="lazy"/></a>;
 if(item.category==='video')return <video className="helix-video-attachment" src={url} controls preload="metadata"/>;
 if(item.category==='audio')return <audio className="helix-audio-attachment" src={url} controls preload="metadata"/>;
 return <a className="helix-file-attachment" href={url} target="_blank" rel="noreferrer" download={item.name}><AttachmentIcon category={item.category}/><span>{item.name}</span><small>{formatSize(item.size)}</small></a>;
}
export function AttachmentMessage({attachments=[]}) {
 if(!attachments.length)return null;
 return <div className="helix-message-attachments">{attachments.map(item=><AttachmentItem key={item.id} item={item}/>)}</div>;
}
