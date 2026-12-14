'use strict';
const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path'),crypto=require('node:crypto');
const {execFileSync}=require('node:child_process');
const {iniciar,root}=require('../suporte.cjs');
const env={};for(const l of fs.readFileSync(path.join(root,'.tools/homolog.env'),'utf8').split(/\r?\n/)){const i=l.indexOf('=');if(i>0)env[l.slice(0,i)]=l.slice(i+1);}
const banco='chamadoti_indicadores_'+Date.now();
const compose=['compose','--project-name','chamadoti-homolog','--env-file','.tools/homolog.env','exec','-T','postgres'];
let servidor,criado=false;
(async()=>{try{
 execFileSync('docker',[...compose,'createdb','-U',env.DB_USER,banco],{cwd:root,windowsHide:true});criado=true;
 servidor=await iniciar({nome:'indicadores-postgres',argumentos:['--spring.profiles.active=prod','--spring.flyway.locations=classpath:db/migration,classpath:db/demo,classpath:db/showcase'],ambiente:{DB_URL:`jdbc:postgresql://127.0.0.1:${env.DB_PORT}/${banco}`,DB_USER:env.DB_USER,DB_PASSWORD:env.DB_PASSWORD,JWT_SECRET_BASE64:crypto.randomBytes(32).toString('base64')}});
 const login=await fetch(servidor.base+'/api/auth/login',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email:'admin@chamadoti.local',senha:'ChamadoTI@2026'})});assert.equal(login.status,200);const {accessToken}=await login.json();
 for(const periodo of ['7D','30D','90D','MES_ATUAL','ANO_ATUAL','TODOS']){
  const r=await fetch(servidor.base+'/api/indicadores?periodo='+periodo,{headers:{Authorization:'Bearer '+accessToken}});assert.equal(r.status,200);const p=await r.json();assert.equal(p.periodo,periodo);assert.ok(p.evolucaoDiaria.length<=30);assert.equal(p.tecnicos.length,3);
  if(periodo==='TODOS'){assert.equal(p.kpis.total,24);assert.equal(p.kpis.resolucoesAvaliadas,14);assert.equal(p.kpis.proximosVencimento,2);assert.equal(p.kpis.violados,1);assert.ok(p.evolucaoMensal.length>=7);assert.ok(p.kpis.slaGlobalPercentual<100);assert.ok(p.kpis.frtMinutos>0);
   const categoria=p.categorias.find(c=>c.nome==='Redes').id,tecnico=p.tecnicos.find(t=>t.nome==='Camila Sousa').id;
   const filtro=await fetch(`${servidor.base}/api/indicadores?periodo=TODOS&categoriaId=${categoria}&tecnicoId=${tecnico}`,{headers:{Authorization:'Bearer '+accessToken}});assert.equal(filtro.status,200);const f=await filtro.json();assert.equal(f.categorias.length,1);assert.equal(f.tecnicos.length,1);assert.equal(f.tecnicos[0].nome,'Camila Sousa');
  }
 }
 console.log('PostgreSQL real: migrations V1–V5, 24 chamados, projeção JPQL/FRT, períodos, SLA, séries e ranking aprovados em banco descartável isolado.');
}finally{
 if(servidor){const p=servidor.processo;if(p.exitCode===null){const fim=new Promise(resolve=>p.once('exit',resolve));servidor.encerrar();await fim;}}
 if(criado){assert.match(banco,/^chamadoti_indicadores_\d+$/);execFileSync('docker',[...compose,'dropdb','--force','-U',env.DB_USER,banco],{cwd:root,windowsHide:true});}
}})().catch(e=>{console.error(e);process.exitCode=1;});
