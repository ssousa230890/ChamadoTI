'use strict';
const fs=require('node:fs'),path=require('node:path'),net=require('node:net');
const {spawn}=require('node:child_process');
const root=path.resolve(__dirname,'..');
const pausa=ms=>new Promise(r=>setTimeout(r,ms));
async function portaLivre(){const s=net.createServer();await new Promise(r=>s.listen(0,'127.0.0.1',r));const p=s.address().port;await new Promise(r=>s.close(r));return p;}
async function iniciar({argumentos=[],ambiente={},nome='enterprise',java}={}){
 const porta=await portaLivre(),base=`http://127.0.0.1:${porta}`;
 java=java||(process.env.JAVA_HOME?path.join(process.env.JAVA_HOME,'bin/java.exe'):path.join(process.env.LOCALAPPDATA,'Java/jdk-21/bin/java.exe'));
 const log=fs.openSync(path.join(root,`.tools/${nome}-servidor.log`),'w');
 const processo=spawn(java,['-Xms32m','-Xmx192m','-XX:+UseSerialGC','-Dfile.encoding=UTF-8','-jar','target/chamadoti-1.0.0.jar',`--server.port=${porta}`,'--debug=false','--logging.level.root=WARN',...argumentos],{cwd:root,env:{...process.env,DEBUG:'false',...ambiente},stdio:['ignore',log,log],windowsHide:true});fs.closeSync(log);
 try{
  for(let i=0;i<360;i++){if(processo.exitCode!==null)throw new Error(`Servidor encerrou. Consulte .tools/${nome}-servidor.log`);try{if((await fetch(base+'/health',{signal:AbortSignal.timeout(2000)})).ok)return {base,processo,encerrar:()=>processo.kill()};}catch{}await pausa(500);}
  throw new Error('Tempo de inicialização excedido.');
 }catch(e){processo.kill();throw e;}
}
module.exports={iniciar,root,pausa};
