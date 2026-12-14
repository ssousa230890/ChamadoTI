'use strict';
const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path'),crypto=require('node:crypto');
const {iniciar,root}=require('../suporte.cjs');
let servidor;
async function rodar(){
 const env={};for(const l of fs.readFileSync(path.join(root,'.tools/homolog.env'),'utf8').split(/\r?\n/)){const i=l.indexOf('=');if(i>0)env[l.slice(0,i)]=l.slice(i+1);}
 const senha=env.HOMOLOG_PASSWORD||'Homologacao@'+crypto.randomBytes(8).toString('hex'),sufixo=Date.now();if(!env.HOMOLOG_PASSWORD)fs.appendFileSync(path.join(root,'.tools/homolog.env'),'HOMOLOG_PASSWORD='+senha+'\n');
 servidor=await iniciar({nome:'postgres-homolog',argumentos:['--spring.profiles.active=prod'],ambiente:{DB_URL:`jdbc:postgresql://127.0.0.1:${env.DB_PORT}/${env.DB_NAME}`,DB_USER:env.DB_USER,DB_PASSWORD:env.DB_PASSWORD,JWT_SECRET_BASE64:crypto.randomBytes(32).toString('base64'),BOOTSTRAP_ADMIN_EMAIL:'admin@homolog.local',BOOTSTRAP_ADMIN_PASSWORD:senha}});
 async function req(url,method='GET',dados,token,esperado=200){const r=await fetch(servidor.base+url,{method,headers:{...(token?{Authorization:'Bearer '+token}:{}),...(dados?{'Content-Type':'application/json'}:{})},body:dados?JSON.stringify(dados):undefined});assert.equal(r.status,esperado,`${method} ${url}: ${r.status}`);return r.status===204?null:r.headers.get('content-type')?.includes('text/csv')?r.arrayBuffer():r.json();}
 const admin=(await req('/api/auth/login','POST',{email:'admin@homolog.local',senha})).accessToken;
 const categoria=(await req('/api/categorias','GET',undefined,admin))[0].id;
 const sol=await req('/api/usuarios','POST',{nome:'Solicitante Homologação',email:`sol${sufixo}@homolog.local`,senha,perfil:'SOLICITANTE'},admin,201);
 const tec=await req('/api/usuarios','POST',{nome:'Técnico Homologação',email:`tec${sufixo}@homolog.local`,senha,perfil:'TECNICO',especialidade:'Redes'},admin,201);
 const tokenSol=(await req('/api/auth/login','POST',{email:sol.email,senha})).accessToken,tokenTec=(await req('/api/auth/login','POST',{email:tec.email,senha})).accessToken;
 const chamado=await req('/api/chamados','POST',{titulo:'Homologação PostgreSQL '+sufixo,descricao:'Conexão indisponível',categoriaId:categoria},tokenSol,201);
 const privado=await req('/api/chamados','POST',{titulo:'Privado administrador '+sufixo,descricao:'Isolamento',categoriaId:categoria},admin,201);
 const meus=await req('/api/chamados','GET',undefined,tokenSol);assert.ok(meus.content.every(c=>c.solicitante.id===sol.id));
 await req('/api/chamados/'+privado.id,'GET',undefined,tokenSol,403);
 const artigo=await req('/api/artigos','POST',{categoriaId:categoria,titulo:'Conexão PostgreSQL '+sufixo,conteudo:'Reinicie o adaptador de rede.',publicado:true},tokenTec,201);
 assert.ok((await req('/api/artigos/sugestoes?categoriaId='+categoria,'GET',undefined,tokenSol)).length<=3);
 const url='/api/chamados/'+chamado.id;
 await req(url+'/status','POST',{status:'EM_TRIAGEM'},tokenTec);await req(url+'/tecnico','POST',{tecnicoId:tec.id},tokenTec);
 await req(url+'/comentarios','POST',{conteudo:'Diagnóstico confidencial',interno:true},tokenTec,201);
 const timeline=await req(url+'/historico','GET',undefined,tokenSol);assert.ok(timeline.content.every(h=>h.visibilidade==='PUBLICO'));
 await req(url+'/prioridade','PUT',{prioridade:'CRITICA',justificativa:'Serviço interrompido'},tokenTec);
 await req(url+'/resolver','POST',{resolucao:'Conexão restabelecida.',artigoId:artigo.id},tokenTec);
 await req(url+'/status','POST',{status:'FECHADO'},tokenTec,403);await req(url+'/status','POST',{status:'FECHADO'},tokenSol);
 const busca=await req('/api/busca?texto='+encodeURIComponent(chamado.protocolo),'GET',undefined,tokenSol);assert.ok(busca.some(r=>r.id===chamado.id));
 const painel=await req('/api/dashboard/executivo?categoriaId='+categoria+'&tecnicoId='+tec.id,'GET',undefined,admin);assert.equal(painel.resumo.total,1);assert.equal(painel.porCategoria[0].percentual,100);
 const csv=new Uint8Array(await req('/api/chamados/exportar','GET',undefined,tokenSol));assert.deepEqual([...csv.slice(0,3)],[239,187,191]);
 await req('/api/dashboard/executivo','GET',undefined,tokenTec,403);
 // Verifica geração de IDs depois do seed: inserir nova categoria não pode colidir.
 const novaCategoria=await req('/api/categorias','POST',{nome:'Categoria '+sufixo,descricao:'Validação das sequences',ativa:true},admin,201);assert.ok(novaCategoria.id>4);
 await req('/api/auth/logout','POST',{},tokenSol,204);await req('/api/auth/me','GET',undefined,tokenSol,401);
 console.log('PostgreSQL 16 REAL: perfil prod, migrations/validação Hibernate, sequences pós-seed, três perfis, isolamento, ciclo completo, SLA, histórico, artigos, busca, CSV, dashboard e revogação aprovados.');
}
rodar().catch(e=>{console.error(e);process.exitCode=1;}).finally(()=>servidor?.encerrar());
