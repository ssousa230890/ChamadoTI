'use strict';
const {chromium}=require('../../.tools/browser/node_modules/playwright');
const {iniciar,root}=require('../suporte.cjs');
const assert=require('node:assert/strict'),path=require('node:path');
let servidor,browser;
(async()=>{try{
 servidor=await iniciar({nome:'fotos',argumentos:['--spring.datasource.url=jdbc:h2:mem:fotosweb;MODE=PostgreSQL;DB_CLOSE_DELAY=-1']});
 browser=await chromium.launch({channel:'msedge',headless:true});const p=await browser.newPage({viewport:{width:1440,height:1050},reducedMotion:'reduce'}),erros=[];p.on('pageerror',e=>erros.push(e.message));
 await p.goto(servidor.base);await p.locator('#login-form [name=email]').fill('admin@chamadoti.local');await p.locator('#login-form [name=senha]').fill('ChamadoTI@2026');await p.locator('#login-form button').click();await p.locator('body.authenticated').waitFor();await p.locator('[data-tela=usuarios]').click();
 await p.locator('#usuarios-painel summary').click();const form=p.locator('#usuario-form');
 await form.locator('[name=nome]').fill('Técnica com foto');await form.locator('[name=email]').fill('fotobrowser@chamadoti.local');await form.locator('[name=senha]').fill('ChamadoTI@2026');await form.locator('[name=perfil]').selectOption('TECNICO');await form.locator('[name=especialidade]').fill('Redes');
 async function arquivo(cor,tipo='image/png'){const data=await p.evaluate(({cor,tipo})=>{const c=document.createElement('canvas');c.width=64;c.height=64;const g=c.getContext('2d');g.fillStyle=cor;g.fillRect(0,0,64,64);return c.toDataURL(tipo).split(',')[1];},{cor,tipo});return {name:tipo==='image/png'?'retrato.png':'retrato.jpg',mimeType:tipo,buffer:Buffer.from(data,'base64')};}
 await form.locator('[type=file]').setInputFiles(await arquivo('steelblue'));await form.locator('.photo-editor>img').waitFor({state:'visible'});await form.locator('[type=submit]').click();
 const row=p.locator('.user-row').filter({has:p.getByText('Técnica com foto',{exact:true})});await row.locator('.user-photo').waitFor();await p.waitForFunction(()=>[...document.querySelectorAll('.user-photo')].some(i=>i.complete&&i.naturalWidth===256));
 const foto=await row.locator('img').getAttribute('src');assert.ok(foto.startsWith('data:image/jpeg;base64,'));
 await row.getByRole('button',{name:'Editar',exact:true}).click();await p.locator('#acao .photo-editor>img').waitFor({state:'visible'});await p.screenshot({path:path.join(root,'.tools/tecnico-foto-edicao.png')});await p.locator('#confirmar').click();await p.locator('#acao').waitFor({state:'hidden'});assert.equal(await row.locator('img').getAttribute('src'),foto);
 await row.getByRole('button',{name:'Editar',exact:true}).click();await p.locator('#acao [type=file]').setInputFiles(await arquivo('seagreen','image/jpeg'));await p.waitForFunction(()=>document.querySelector('#acao .photo-editor>img').src.startsWith('data:image/jpeg'));await p.locator('#confirmar').click();await p.locator('#acao').waitFor({state:'hidden'});await p.waitForFunction(f=>document.querySelector('.user-photo')?.src!==f,foto);assert.notEqual(await row.locator('img').getAttribute('src'),foto);
 await p.locator('[data-tela=indicadores]').click();await p.locator('#dashboard-ranking img').waitFor();await p.locator('[data-tela=usuarios]').click();
 await row.getByRole('button',{name:'Editar',exact:true}).click();await p.locator('#acao').getByRole('button',{name:'Remover foto',exact:true}).click();await p.locator('#confirmar').click();await p.locator('#acao').waitFor({state:'hidden'});assert.equal(await row.locator('img').count(),0);
 await form.locator('[name=perfil]').selectOption('TECNICO');await form.locator('[type=file]').setInputFiles({name:'invalida.svg',mimeType:'image/svg+xml',buffer:Buffer.from('<svg/>')});await form.locator('.photo-error').getByText(/JPG ou PNG/).waitFor();await form.getByRole('button',{name:'Remover foto',exact:true}).click();
 await p.setViewportSize({width:390,height:844});assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);assert.deepEqual(erros,[]);
 console.log('Fotos aprovadas no navegador: cadastro, preview, persistência, edição sem perda, troca, remoção, ranking, arquivo inválido e celular.');
}finally{await browser?.close();servidor?.encerrar();}})().catch(e=>{console.error(e);process.exitCode=1;});
