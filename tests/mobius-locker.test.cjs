'use strict';
const test=require('node:test');
const assert=require('node:assert/strict');
const {createMobiusLocker,IMAGE}=require('../desktop/mobius-locker.cjs');

test('Locker refuses to run without a selected workspace',async()=>{
 const locker=createMobiusLocker({dialog:{showMessageBox:async()=>({response:1})},getWorkspace:()=>null});
 await assert.rejects(locker.runTask({command:'node',args:['--version']}),/Select a Mobius project workspace/);
});
test('Locker requires native approval before Docker execution',async()=>{
 let calls=0;
 const locker=createMobiusLocker({dialog:{showMessageBox:async()=>({response:0})},getWorkspace:()=>process.cwd(),execFileImpl:async()=>{calls++;return{stdout:'',stderr:''}}});
 const result=await locker.runTask({command:'node',args:['--version']});
 assert.equal(result.cancelled,true);assert.equal(calls,0);
});
test('Locker blocks commands outside its allowlist',async()=>{
 let calls=0;
 const locker=createMobiusLocker({dialog:{showMessageBox:async()=>({response:1})},getWorkspace:()=>process.cwd(),execFileImpl:async()=>{calls++;return{stdout:'',stderr:''}}});
 await assert.rejects(locker.runTask({command:'bash',args:['-c','id']}),/not allowed/);
 assert.equal(calls,0);
});
test('Locker launches Docker with network disabled and restricted capabilities',async()=>{
 let invocation;
 const locker=createMobiusLocker({dialog:{showMessageBox:async()=>({response:1})},getWorkspace:()=>process.cwd(),execFileImpl:async(file,args,options)=>{invocation={file,args,options};return{stdout:'v22',stderr:''}}});
 const result=await locker.runTask({command:'node',args:['--version']});
 assert.equal(result.ok,true);assert.equal(invocation.file,'docker');
 assert.ok(invocation.args.includes('--network=none'));
 assert.ok(invocation.args.includes('--cap-drop=ALL'));
 assert.ok(invocation.args.includes('--read-only'));
 assert.ok(invocation.args.includes(IMAGE));
 assert.ok(invocation.args.some(x=>x.includes('readonly')));
});

test('Locker grants write access only when explicitly requested',async()=>{
 let invocation;
 const locker=createMobiusLocker({dialog:{showMessageBox:async()=>({response:1})},getWorkspace:()=>process.cwd(),execFileImpl:async(file,args)=>{invocation={file,args};return{stdout:'ok',stderr:''}}});
 await locker.runTask({command:'node',args:['--version'],writeAccess:true});
 const mountIndex=invocation.args.indexOf('--mount');
 assert.ok(mountIndex>=0);
 assert.equal(invocation.args[mountIndex+1].endsWith(',readonly'),false);
});
