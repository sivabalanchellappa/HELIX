import React,{useEffect,useRef,useState} from 'react';
import {createPortal} from 'react-dom';
import './AttachmentPicker.css';
import {Camera,FileText,Film,Image as ImageIcon,Music2,Plus,X,FileArchive,Check} from 'lucide-react';
import {deleteAttachment,downloadAttachment,uploadAttachment} from '../lib/mediaAttachments';
const ACCEPT='.png,.jpg,.jpeg,.webp,.gif,.mp4,.mov,.webm,.pdf,.docx,.txt,.csv,.js,.ts,.py,.java,.zip,.mp3,.wav,.m4a,.tar,.gz';
function formatSize(bytes){if(bytes<1048576)return `${Math.max(1,Math.round(bytes/1024))} KB`;return `${(bytes/1048576).toFixed(bytes>=104857600?0:1)} MB`;}
function AttachmentIcon({category}){if(category==='image')return <ImageIcon size={15}/>;if(category==='video')return <Film size={15}/>;if(category==='audio')return <Music2 size={15}/>;if(category==='archive')return <FileArchive size={15}/>;return <FileText size={15}/>;}
export function AttachmentPicker({attachments=[],setAttachments,onUploadingChange=()=>{},notify}){
 const cameraRef=useRef(null),photosRef=useRef(null),filesRef=useRef(null),buttonRef=useRef(null),previewsRef=useRef({});
 const [menuOpen,setMenuOpen]=useState(false),[menuRect,setMenuRect]=useState(null),[uploads,setUploads]=useState([]),[previews,setPreviews]=useState({});
 const busy=uploads.length>0;
 useEffect(()=>{if(!menuOpen)return;const close=e=>{if(e.key==='Escape')setMenuOpen(false)};const reposition=()=>{const r=buttonRef.current?.getBoundingClientRect();if(r)setMenuRect({left:Math.max(12,Math.min(r.left,window.innerWidth-352)),top:Math.max(12,r.top-250)})};window.addEventListener('keydown',close);window.addEventListener('resize',reposition);window.addEventListener('scroll',reposition,true);reposition();return()=>{window.removeEventListener('keydown',close);window.removeEventListener('resize',reposition);window.removeEventListener('scroll',reposition,true)}},[menuOpen]);
 useEffect(()=>()=>{Object.values(previewsRef.current).forEach(url=>URL.revokeObjectURL(url))},[]);
 useEffect(()=>{const active=new Set(attachments.map(item=>item.id));setPreviews(current=>{let changed=false;const next={...current};for(const [id,url] of Object.entries(next)){if(!active.has(id)){URL.revokeObjectURL(url);delete next[id];delete previewsRef.current[id];changed=true}}return changed?next:current})},[attachments]);
 const chooseFiles=async event=>{
  const files=Array.from(event.target.files||[]);event.target.value='';setMenuOpen(false);if(!files.length)return;
  if(attachments.length+files.length>10){notify('A message can contain up to 10 attachments.');return;}
  onUploadingChange(true);
  try{for(const file of files){
   const key=`${file.name}-${file.lastModified}-${file.size}`,previewUrl=file.type.startsWith('image/')?URL.createObjectURL(file):null;
   setUploads(current=>[...current,{key,name:file.name,previewUrl,progress:0}]);
   try{const result=await uploadAttachment(file,{onProgress:progress=>setUploads(current=>current.map(item=>item.key===key?{...item,progress}:item))});if(previewUrl){previewsRef.current[result.id]=previewUrl;setPreviews(current=>({...current,[result.id]:previewUrl}))}setAttachments(current=>[...current,result]);}
   catch(error){if(previewUrl)URL.revokeObjectURL(previewUrl);notify(error.message||`Could not upload ${file.name}.`)}
   finally{setUploads(current=>current.filter(item=>item.key!==key))}
  }}finally{onUploadingChange(false)}
 };
 const remove=async attachment=>{setAttachments(current=>current.filter(item=>item.id!==attachment.id));try{await deleteAttachment(attachment)}catch(error){notify(error.message||'Could not remove attachment.')}};
 return <div className="helix-attachment-picker">
  <input ref={cameraRef} type="file" accept="image/*" capture="environment" hidden onChange={chooseFiles}/>
  <input ref={photosRef} type="file" accept="image/*" multiple hidden onChange={chooseFiles}/>
  <input ref={filesRef} type="file" accept={ACCEPT} multiple hidden onChange={chooseFiles}/>
  <button ref={buttonRef} className="attach-btn" type="button" title="Add photos or files" aria-label="Add attachment" aria-expanded={menuOpen} onClick={()=>{const r=buttonRef.current?.getBoundingClientRect();if(r)setMenuRect({left:Math.max(12,Math.min(r.left,window.innerWidth-352)),top:Math.max(12,r.top-250)});setMenuOpen(value=>!value)}} disabled={busy}><Plus size={21}/></button>
  {menuOpen&&createPortal(<><button className="helix-attach-dismiss" type="button" aria-label="Close attachment menu" onClick={()=>setMenuOpen(false)}/><div className="helix-attach-menu" style={{left:menuRect?.left??12,top:menuRect?.top??12}} role="menu" aria-label="Choose attachment source">
   <div className="helix-attach-menu-head"><span>Add to your message</span><button type="button" aria-label="Close menu" onClick={()=>setMenuOpen(false)}><X size={17}/></button></div>
   <button type="button" role="menuitem" onClick={()=>cameraRef.current?.click()}><span className="helix-attach-option-icon"><Camera size={21}/></span><span><b>Camera</b><small>Take a new photo</small></span></button>
   <button type="button" role="menuitem" onClick={()=>photosRef.current?.click()}><span className="helix-attach-option-icon"><ImageIcon size={21}/></span><span><b>Photos</b><small>Choose images from your device</small></span></button>
   <button type="button" role="menuitem" onClick={()=>filesRef.current?.click()}><span className="helix-attach-option-icon"><FileText size={21}/></span><span><b>Files</b><small>Documents, video, audio and more</small></span></button>
  </div></>,document.body)}
  {(attachments.length>0||uploads.length>0)&&<div className="helix-attachment-draft" aria-live="polite">
   {attachments.map(item=><div className="helix-attachment-preview" key={item.id}>
    {previews[item.id]&&item.category==='image'?<img src={previews[item.id]} alt={item.name}/>:<span className="helix-attachment-preview-icon"><AttachmentIcon category={item.category}/></span>}
    <span className="helix-attachment-preview-meta"><b title={item.name}>{item.name}</b><small>{formatSize(item.size)} · <Check size={10}/> Ready</small></span>
    <button type="button" aria-label={`Remove ${item.name}`} onClick={()=>remove(item)}><X size={14}/></button>
   </div>)}
   {uploads.map(item=><div className="helix-attachment-preview uploading" key={item.key}>
    {item.previewUrl?<img src={item.previewUrl} alt=""/>:<span className="helix-attachment-preview-icon"><FileText size={17}/></span>}
    <span className="helix-attachment-preview-meta"><b title={item.name}>{item.name}</b><small>Uploading · {item.progress}%</small><i className="helix-attachment-progress"><i style={{width:`${item.progress}%`}}/></i></span>
   </div>)}
  </div>}
 </div>;
}
function AttachmentItem({item}){
 const [url,setUrl]=useState(''),[error,setError]=useState('');
 useEffect(()=>{let active=true,objectUrl='';downloadAttachment(item.id).then(value=>{objectUrl=value;if(active)setUrl(value);else URL.revokeObjectURL(value)}).catch(reason=>{if(active)setError(reason.message||'Attachment unavailable.')});return()=>{active=false;if(objectUrl)URL.revokeObjectURL(objectUrl)}},[item.id]);
 if(error)return <div className="helix-file-attachment" role="status"><AttachmentIcon category={item.category}/><span>{item.name}</span><small>{error}</small></div>;
 if(!url)return <div className="helix-file-attachment" aria-busy="true"><AttachmentIcon category={item.category}/><span>{item.name}</span><small>Loading…</small></div>;
 if(item.category==='image')return <a className="helix-image-attachment" href={url} target="_blank" rel="noreferrer"><img src={url} alt={item.name} loading="lazy"/></a>;
 if(item.category==='video')return <video className="helix-video-attachment" src={url} controls preload="metadata"/>;
 if(item.category==='audio')return <audio className="helix-audio-attachment" src={url} controls preload="metadata"/>;
 return <a className="helix-file-attachment" href={url} target="_blank" rel="noreferrer" download={item.name}><AttachmentIcon category={item.category}/><span>{item.name}</span><small>{formatSize(item.size)}</small></a>;
}
export function AttachmentMessage({attachments=[]}){if(!attachments.length)return null;return <div className="helix-message-attachments">{attachments.map(item=><AttachmentItem key={item.id} item={item}/>)}</div>}
