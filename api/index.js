// Vercel Node serverless entrypoint
import 'dotenv/config';
import express from 'express';
import { chat, council, planAgentX, runAgentXAgent, reviewAgentX, getAIStatus } from '../server/src/ai.js';
import { initializeApp, applicationDefault, getApps } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
if (!getApps().length) initializeApp({ credential: applicationDefault(), projectId: process.env.GOOGLE_CLOUD_PROJECT || 'gen-lang-client-0422625744' });
async function requireUser(req,res,next){try{const token=(req.headers.authorization||'').replace(/^Bearer\s+/i,'');if(!token)return res.status(401).json({error:'Sign in is required.'});req.firebaseUser=await getAuth().verifyIdToken(token);next();}catch{return res.status(401).json({error:'Your session is invalid or expired.'});}}
const app=express();
app.use(express.json({limit:'1mb'}));
app.get('/api/health',(_req,res)=>res.json({ok:true,service:'hitler-ai-api',ai:getAIStatus()}));
app.get('/api/ai/status',(_req,res)=>{const status=getAIStatus();res.json({...status,ready:status.configured});});
const requestWindows=new Map();
function aiRateLimit(req,res,next){
 const key=req.firebaseUser?.uid||req.ip;const now=Date.now();
 const entry=requestWindows.get(key)||{start:now,count:0};
 if(now-entry.start>=60000){entry.start=now;entry.count=0;}
 entry.count++;requestWindows.set(key,entry);
 if(entry.count>Number(process.env.AI_REQUESTS_PER_MINUTE||20))return res.status(429).json({error:'AI request limit reached. Please wait a minute and retry.'});
 next();
}
app.post('/api/chat',requireUser,aiRateLimit,async(req,res)=>{try{const b=req.body||{};if(!b.prompt?.trim())return res.status(400).json({error:'A prompt is required.'});res.json({answer:await chat({...b,messages:b.messages||[]})});}catch(e){res.status(e.status||500).json({error:e.message});}});
app.post('/api/council',requireUser,aiRateLimit,async(req,res)=>{try{if(!req.body?.prompt?.trim())return res.status(400).json({error:'A prompt is required.'});res.json(await council(req.body.prompt,req.body.mode));}catch(e){res.status(e.status||500).json({error:e.message});}});
app.post('/api/agentx/plan',requireUser,aiRateLimit,async(req,res)=>{try{const {prompt='',mode='deep'}=req.body||{};if(typeof prompt!=='string'||!prompt.trim()||prompt.length>20000)return res.status(400).json({error:'A task objective between 1 and 20,000 characters is required.'});res.json({plan:await planAgentX({prompt,mode})});}catch(e){console.error('AGENTX plan failed:',e);res.status(e.status||500).json({error:e.message||'AGENTX planning failed.'});}});
app.post('/api/agentx/agent',requireUser,aiRateLimit,async(req,res)=>{try{const {agent,objective,task,plan,priorOutputs={},mode='balanced'}=req.body||{};if(typeof objective!=='string'||!objective.trim()||!task)return res.status(400).json({error:'The approved objective and assigned task are required.'});res.json({agent,output:await runAgentXAgent({agent,objective,task,plan,priorOutputs,mode})});}catch(e){console.error('AGENTX specialist failed:',e);res.status(e.status||500).json({error:e.message||'AGENTX specialist failed.'});}});
app.post('/api/agentx/review',requireUser,aiRateLimit,async(req,res)=>{try{const {objective='',plan,outputs,mode='deep'}=req.body||{};if(typeof objective!=='string'||!objective.trim()||!plan||!outputs)return res.status(400).json({error:'The completed task and deliverables are required for review.'});res.json({review:await reviewAgentX({objective,plan,outputs,mode})});}catch(e){console.error('AGENTX review failed:',e);res.status(e.status||500).json({error:e.message||'AGENTX review failed.'});}});
export default app;