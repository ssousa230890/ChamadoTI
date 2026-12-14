'use strict';
const {chromium}=require('../../.tools/browser/node_modules/playwright');
const {iniciar,root}=require('../suporte.cjs');
const assert=require('node:assert/strict'),path=require('node:path');
let servidor,browser;
(async()=>{try{
 servidor=await iniciar({nome:'cards-status',argumentos:['--spring.datasource.url=jdbc:h2:mem:cardsstatus;MODE=PostgreSQL;DB_CLOSE_DELAY=-1']});
 browser=await chromium.launch({channel:'msedge',headless:true});const p=await browser.newPage({viewport:{width:1440,height:1050},reducedMotion:'reduce'}),erros=[];p.on('pageerror',e=>erros.push(e.message));
 await p.goto(servidor.base);await p.locator('#login-form [name=email]').fill('admin@chamadoti.local');await p.locator('#login-form [name=senha]').fill('ChamadoTI@2026');await p.locator('#login-form button').click();await p.locator('.tickets-table tbody tr').first().waitFor();
 const card=s=>p.locator(`[data-status-filter="${s}"]`);
 const pronto=()=>p.waitForFunction(()=>!document.querySelector('#atualizar').disabled);
 const resposta=status=>p.waitForResponse(r=>{const u=new URL(r.url());return u.pathname==='/api/chamados'&&u.searchParams.get('size')==='20'&&(u.searchParams.get('status')||'')===status&&r.status()===200;});
 async function selecionado(status){assert.equal(await p.locator('#filtro').inputValue(),status);assert.equal(await p.locator('[data-status-filter][aria-pressed=true]').count(),['','ABERTO','EM_ATENDIMENTO','RESOLVIDO'].includes(status)?1:0);if(['','ABERTO','EM_ATENDIMENTO','RESOLVIDO'].includes(status)){assert.equal(await card(status).getAttribute('aria-pressed'),'true');assert.ok((await card(status).getAttribute('class')).includes('active'));}}
 async function clicar(status,esperado,tecla){const r=resposta(esperado);if(tecla){await card(status).focus();await p.keyboard.press(tecla);}else await card(status).click();const response=await r;await pronto();await selecionado(esperado);return new URL(response.url());}
 const contadores=await p.locator('#tela-chamados .metrics strong').allTextContents();await selecionado('');
 await p.locator('#chamados-proximo').click();await pronto();assert.match(await p.locator('#chamados-pagina').textContent(),/Página 2/);
 const q=await clicar('EM_ATENDIMENTO','EM_ATENDIMENTO');assert.equal(q.searchParams.get('page'),'0');assert.match(await p.locator('#chamados-pagina').textContent(),/Página 1/);assert.equal(await p.locator('.tickets-table .badge:not(.EM_ATENDIMENTO)').count(),0);
 await clicar('EM_ATENDIMENTO','');
 await p.locator('#busca').fill('rede');await pronto();await p.locator('.advanced').evaluate(e=>e.open=true);await p.locator('#filtro-prioridade').selectOption('CRITICA');await pronto();
 const f=await clicar('RESOLVIDO','RESOLVIDO');assert.equal(f.searchParams.get('texto'),'rede');assert.equal(f.searchParams.get('prioridade'),'CRITICA');assert.deepEqual(await p.locator('#tela-chamados .metrics strong').allTextContents(),contadores);
 let r=resposta('FECHADO');await p.locator('#filtro').selectOption('FECHADO');await r;await pronto();await selecionado('FECHADO');
 r=resposta('ABERTO');await p.locator('#filtro').selectOption('ABERTO');await r;await pronto();await selecionado('ABERTO');
 r=resposta('');await p.locator('#limpar-filtros').click();await r;await pronto();await selecionado('');
 await clicar('RESOLVIDO','RESOLVIDO','Enter');await clicar('RESOLVIDO','','Space');
 await p.locator('[data-view=kanban]').click();await clicar('EM_ATENDIMENTO','EM_ATENDIMENTO');await p.locator('.kanban').waitFor();assert.equal(await p.locator('.kanban-card').count(),6);
 await p.screenshot({path:path.join(root,'.tools/cards-status-light.png')});await p.locator('#theme-toggle').click();await p.screenshot({path:path.join(root,'.tools/cards-status-dark.png')});
 await p.setViewportSize({width:390,height:844});assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);await p.screenshot({path:path.join(root,'.tools/cards-status-mobile.png')});await clicar('','');
 await p.locator('#busca').fill('sem-resultados-xyz');await p.waitForTimeout(450);await pronto();await clicar('ABERTO','ABERTO');await p.locator('.empty-state').waitFor();await selecionado('ABERTO');
 assert.deepEqual(erros,[]);console.log('Cards aprovados: filtro real no backend, toggle/Total, sincronia do select, filtros preservados, paginação reiniciada, contadores estáveis, Enter/Espaço, Kanban, vazio, temas e celular.');
}finally{await browser?.close();servidor?.encerrar();}})().catch(e=>{console.error(e);process.exitCode=1;});
