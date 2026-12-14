'use strict';
const {chromium}=require('../../.tools/browser/node_modules/playwright');
const {iniciar,root}=require('../suporte.cjs');
const assert=require('node:assert/strict'),path=require('node:path');
let servidor,browser;
(async()=>{try{
 servidor=await iniciar({nome:'tema',argumentos:['--spring.datasource.url=jdbc:h2:mem:tema;MODE=PostgreSQL;DB_CLOSE_DELAY=-1']});
 browser=await chromium.launch({channel:'msedge',headless:true});
 const ctx=await browser.newContext({viewport:{width:1440,height:1050},colorScheme:'dark',reducedMotion:'reduce'});
 await ctx.route('https://cdn.jsdelivr.net/**',r=>r.abort());
 const page=await ctx.newPage(),erros=[];page.on('pageerror',e=>erros.push(e.message));
 await page.goto(servidor.base);await page.waitForFunction(()=>document.documentElement.dataset.theme);
 assert.equal(await page.locator('html').getAttribute('data-theme'),'light','Padrão claro mesmo com sistema operacional escuro');
 await page.locator('#login-form [name=email]').fill('admin@chamadoti.local');await page.locator('#login-form [name=senha]').fill('ChamadoTI@2026');await page.locator('#login-form button').click();await page.locator('.tickets-table tbody tr').first().waitFor();
 async function contraste(){
  const resultado=await page.evaluate(()=>{
   const rgb=valor=>{const probe=document.createElement('span');probe.style.color=valor;document.body.append(probe);const c=getComputedStyle(probe).color.match(/[\d.]+/g).map(Number);probe.remove();return c;};
   const alpha=(fg,bg)=>fg.slice(0,3).map((v,i)=>v*(fg[3]??1)+bg[i]*(1-(fg[3]??1)));
   const lum=c=>c.map(v=>{v/=255;return v<=.04045?v/12.92:((v+.055)/1.055)**2.4;}).reduce((s,v,i)=>s+v*[.2126,.7152,.0722][i],0);
   const ratio=(a,b)=>{const x=lum(a),y=lum(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);};
   const token=nome=>getComputedStyle(document.documentElement).getPropertyValue('--'+nome).trim();
   const surface=rgb(token('surface'));
   const pares=[['ink','surface'],['muted','surface'],['muted','bg'],['placeholder','input-bg'],['accent','surface'],['danger','danger-bg'],['warning','warning-bg'],['info','info-bg'],['success','success-bg'],['neutral','neutral-bg'],['on-primary','primary'],['tooltip-ink','tooltip-bg']];
   const checks=pares.map(([fg,bg])=>{const fundo=alpha(rgb(token(bg)),surface);return {par:fg+'/'+bg,ratio:ratio(alpha(rgb(token(fg)),fundo),fundo)};});
   for(const badge of document.querySelectorAll('#operacao .badge,#operacao .priority,#operacao .sla-pill')){const s=getComputedStyle(badge),bg=alpha(rgb(s.backgroundColor),surface);checks.push({par:badge.textContent,ratio:ratio(alpha(rgb(s.color),bg),bg)});}
   return checks;
  });
  for(const c of resultado)assert.ok(c.ratio>=4.5,`${c.par}: ${c.ratio.toFixed(2)}:1 abaixo de AA`);
  console.log(`${await page.locator('html').getAttribute('data-theme')}: ${resultado.length} pares com contraste mínimo 4,5:1.`);
 }
 for(const tema of ['light','dark']){
  if(await page.locator('html').getAttribute('data-theme')!==tema)await page.locator('#theme-toggle').click();
  await contraste();
  assert.equal(await page.evaluate(()=>getComputedStyle(document.body).backgroundImage),'none');
  await page.screenshot({path:path.join(root,`.tools/tema-${tema}-chamados.png`)});
  await page.locator('#operacao button').first().click();await page.locator('#acao .ticket-facts').waitFor();await page.screenshot({path:path.join(root,`.tools/tema-${tema}-detalhes.png`)});await page.locator('#fechar').click();
  await page.locator('[data-view=kanban]').click();await page.locator('.kanban-card').first().waitFor();await page.screenshot({path:path.join(root,`.tools/tema-${tema}-kanban.png`)});await page.locator('[data-view=tabela]').click();
  await page.locator('[data-tela=indicadores]').click();await page.waitForFunction(()=>window.Chart&&Chart.getChart('chart-evolucao'));
  await page.waitForFunction(()=>Chart.getChart('chart-evolucao').data.datasets[0].borderColor.toLowerCase()===getComputedStyle(document.documentElement).getPropertyValue('--chart-open').trim().toLowerCase());
  await page.screenshot({path:path.join(root,`.tools/tema-${tema}-dashboard.png`),fullPage:true});
  for(const tela of ['conhecimento','catalogo','usuarios']){await page.locator(`[data-tela=${tela}]`).click();await page.locator(tela==='usuarios'?'#usuarios-painel':'#tela-'+tela).waitFor({state:'visible'});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);}
  await page.locator('[data-tela=chamados]').click();await page.locator('.tickets-table tbody tr').first().waitFor();
  await page.setViewportSize({width:390,height:844});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);await page.screenshot({path:path.join(root,`.tools/tema-${tema}-mobile.png`)});await page.setViewportSize({width:1440,height:1050});
 }
 await page.reload();await page.locator('#login-panel').waitFor();assert.equal(await page.locator('html').getAttribute('data-theme'),'dark','Tema persistido');
 assert.deepEqual(erros,[]);console.log('Temas aprovados: padrão claro, preferência persistida, contraste AA de textos/badges, gráficos por tokens, módulos, modal, Kanban e celular.');
}finally{await browser?.close();servidor?.encerrar();}})().catch(e=>{console.error(e);process.exitCode=1;});
