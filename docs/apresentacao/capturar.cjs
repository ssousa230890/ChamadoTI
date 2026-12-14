'use strict';
// Capturas de uma instância temporária com dados de demonstração em memória.
const fs=require('node:fs'),path=require('node:path');
const {chromium}=require('../../.tools/browser/node_modules/playwright');
const {iniciar,root}=require('../../test/suporte.cjs');
const assets=path.join(__dirname,'assets');
fs.mkdirSync(assets,{recursive:true});
let servidor,browser,pagina;
(async()=>{try{
 servidor=await iniciar({nome:'apresentacao',argumentos:['--spring.profiles.active=demo','--spring.datasource.url=jdbc:h2:mem:apresentacao;MODE=PostgreSQL;DB_CLOSE_DELAY=-1']});
 browser=await chromium.launch({channel:'msedge',headless:true});
 const contexto=await browser.newContext({viewport:{width:1440,height:1000},deviceScaleFactor:1.5,reducedMotion:'reduce'});
 await contexto.route('https://cdn.jsdelivr.net/**',r=>r.abort());
 pagina=await contexto.newPage();pagina.setDefaultTimeout(90000);const erros=[];
 pagina.on('pageerror',e=>erros.push(e.message));
 await pagina.goto(servidor.base,{waitUntil:'networkidle'});
 await pagina.screenshot({path:path.join(root,'.tools/apresentacao-login.png')});
 console.log('Login carregado: '+JSON.stringify(await pagina.locator('#login-panel').evaluate(e=>({hidden:e.hidden,display:getComputedStyle(e).display,visibility:getComputedStyle(e).visibility,body:document.body.className}))));
 await pagina.locator('#login-form [name=email]').fill('admin@chamadoti.local');
 await pagina.locator('#login-form [name=senha]').fill('ChamadoTI@2026');
 await pagina.locator('#login-form button').click();
 await pagina.locator('body.authenticated').waitFor();
 await pagina.waitForFunction(()=>document.querySelectorAll('.tickets-table tbody tr').length>0);
 const renovacao=await pagina.evaluate(()=>window.chamadoApp.api('/api/admin/demo/renovar-cenarios',{}));
 await pagina.locator('#atualizar').click();
 await pagina.waitForFunction(()=>document.querySelectorAll('.tickets-table tbody tr').length>0);
 await pagina.locator('.list-panel').evaluate(e=>window.scrollTo(0,window.scrollY+e.getBoundingClientRect().top-80));
 const fila=await pagina.locator('.list-panel').boundingBox();
 await pagina.screenshot({path:path.join(assets,'tela-fila.png'),clip:{x:fila.x,y:fila.y,width:fila.width,height:Math.min(720,fila.height)}});
 await pagina.locator('[data-view=kanban]').click();
 await pagina.locator('.kanban-card').first().waitFor();
 await pagina.locator('.kanban').evaluate(e=>window.scrollTo(0,window.scrollY+e.getBoundingClientRect().top-110));
 const quadro=await pagina.locator('.kanban').boundingBox();
 await pagina.screenshot({path:path.join(assets,'tela-kanban.png'),clip:{x:quadro.x,y:quadro.y,width:quadro.width,height:Math.min(330,quadro.height)}});
 await pagina.locator('[data-tela=indicadores]').click();
 await pagina.waitForFunction(()=>window.Chart&&['chart-evolucao','chart-status','chart-categoria','chart-prioridade'].every(id=>window.Chart.getChart(id)));
 // Detalhe real do dashboard: alertas e primeira linha dos gráficos, em proporção de slide.
 await pagina.locator('.dashboard-charts').evaluate(e=>window.scrollTo(0,window.scrollY+e.getBoundingClientRect().top-150));
 const grade=await pagina.locator('.dashboard-charts').boundingBox();
 const primeiro=await pagina.locator('.dashboard-charts .chart-card').first().boundingBox();
 await pagina.screenshot({path:path.join(assets,'tela-dashboard.png'),clip:{x:grade.x,y:Math.max(0,grade.y-130),width:grade.width,height:primeiro.height+150}});
 const painel=await pagina.evaluate(()=>window.chamadoApp.api('/api/indicadores?periodo=30D'));
 fs.writeFileSync(path.join(assets,'capturas.json'),JSON.stringify({data:new Date().toISOString(),ambiente:'H2 em memória; profile demo',renovacao,kpis:painel.kpis,errosJavaScript:erros},null,2));
 if(erros.length)throw new Error('Erros JavaScript nas capturas: '+erros.join('; '));
 console.log('Capturas reais concluídas: fila, Kanban e dashboard. Cenários renovados: '+renovacao.renovados+'.');
}catch(e){if(pagina)await pagina.screenshot({path:path.join(root,'.tools/apresentacao-erro.png')}).catch(()=>{});throw e;}
finally{await browser?.close();servidor?.encerrar();}})().catch(e=>{console.error(e);process.exitCode=1;});
