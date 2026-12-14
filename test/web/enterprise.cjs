'use strict';
const {chromium}=require('../../.tools/browser/node_modules/playwright');
const assert=require('node:assert/strict'),path=require('node:path');
const {iniciar,root}=require('../suporte.cjs');
let servidor,browser;const erros=[];
async function rodar(){
 servidor=await iniciar({nome:'enterprise-web',argumentos:['--spring.flyway.locations=classpath:db/migration,classpath:db/demo','--spring.datasource.url=jdbc:h2:mem:enterpriseweb;MODE=PostgreSQL;DB_CLOSE_DELAY=-1','--chamadoti.jwt.secret-base64=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=']});
 browser=await chromium.launch({channel:'msedge',headless:true});
 async function entrar(perfil,width=1440){const ctx=await browser.newContext({viewport:{width,height:1050},reducedMotion:'reduce'});await ctx.route('https://cdn.jsdelivr.net/**',route=>route.abort());const p=await ctx.newPage();p.on('pageerror',e=>erros.push(e.message));await p.goto(servidor.base);await p.locator('#login-form [name=email]').fill(perfil+'@chamadoti.local');await p.locator('#login-form [name=senha]').fill('ChamadoTI@2026');await p.locator('#login-form button').click();await p.locator('body.authenticated').waitFor();await p.waitForFunction(()=>!document.querySelector('#atualizar').disabled);return p;}
 async function tela(p,nome){if(await p.locator('#sidebar-toggle').isVisible()&&await p.evaluate(()=>innerWidth<1000))await p.locator('#sidebar-toggle').click();await p.locator(`[data-tela=${nome}]`).click();await p.locator(nome==='usuarios'?'#usuarios-painel':'#tela-'+nome).waitFor({state:'visible'});}
 async function salvar(p){await p.locator('#confirmar').click();await p.locator('#acao').waitFor({state:'hidden'});await p.waitForFunction(()=>!document.querySelector('#atualizar').disabled);}
 async function detalhe(p){await p.locator('#operacao').getByRole('button',{name:'Ver detalhes'}).first().click();await p.locator('#acao .ticket').waitFor();}
 async function acao(p,texto,preencher){await detalhe(p);await p.locator('#acao .ticket').getByRole('button',{name:texto,exact:true}).click();if(preencher)await preencher();await salvar(p);}
 const admin=await entrar('admin'),sol=await entrar('solicitante',390),tec=await entrar('tecnico');
 assert.equal(await sol.locator('[data-tela=indicadores]').isVisible(),false);
 assert.equal(await sol.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
 const tema=await admin.locator('html').getAttribute('data-theme');await admin.locator('#theme-toggle').click();assert.notEqual(await admin.locator('html').getAttribute('data-theme'),tema);
 await admin.evaluate(()=>localStorage.setItem('chamadoti.theme','dark'));await admin.reload();await admin.locator('#login-panel').waitFor();assert.equal(await admin.locator('html').getAttribute('data-theme'),'dark');
 await admin.locator('#login-form [name=email]').fill('admin@chamadoti.local');await admin.locator('#login-form [name=senha]').fill('ChamadoTI@2026');await admin.locator('#login-form button').click();await admin.locator('body.authenticated').waitFor();
 await tela(admin,'conhecimento');await admin.locator('#novo-artigo').click();await admin.locator('#acao [name=titulo]').fill('Conexão — solução publicada');await admin.locator('#acao [name=conteudo]').fill('Reconfigure o adaptador. <script>erro()</script>');await admin.locator('#acao [name=publicado]').selectOption('true');await salvar(admin);
 const artigo=admin.locator('.knowledge-card').filter({has:admin.getByRole('heading',{name:'Conexão — solução publicada',exact:true})});await artigo.waitFor();await artigo.getByRole('button',{name:'Editar',exact:true}).click();await admin.locator('#acao [name=conteudo]').fill('Reconfigure o adaptador de conexão. <script>erro()</script>');await salvar(admin);
 await sol.locator('#abertura [name=titulo]').fill('Conexão não funciona');await sol.locator('#abertura [name=descricao]').fill('Sem acesso à conexão de rede.');await sol.locator('.suggestions').getByRole('button',{name:'Conexão — solução publicada'}).waitFor();
 await sol.locator('#abertura button').click();await sol.locator('.tickets-table h3').filter({hasText:'Conexão não funciona'}).waitFor();
 await tec.locator('#atualizar').click();await tec.locator('.tickets-table h3').filter({hasText:'Conexão não funciona'}).waitFor();
 await tec.locator('[data-view=kanban]').click();await tec.locator('.kanban-card h3').filter({hasText:'Conexão não funciona'}).waitFor();await tec.locator('[data-view=tabela]').click();
 await acao(tec,'Iniciar triagem');await acao(tec,'Assumir chamado');
 await acao(tec,'Reclassificar prioridade',async()=>{await tec.locator('#acao [name=prioridade]').selectOption('ALTA');await tec.locator('#acao [name=justificativa]').fill('Serviço essencial indisponível.');});
 await acao(tec,'Comentar',async()=>{await tec.locator('#acao [name=conteudo]').fill('Diagnóstico restrito');await tec.locator('#acao [name=interno]').selectOption('true');});
 await acao(tec,'Aguardar usuário');await sol.locator('#atualizar').click();await sol.locator('.tickets-table').getByText('Aguardando usuário',{exact:true}).waitFor();
 await acao(sol,'Comentar',async()=>{assert.equal(await sol.locator('#acao [name=interno]').count(),0);await sol.locator('#acao [name=conteudo]').fill('Teste realizado.');});
 await detalhe(sol);await sol.locator('#acao .ticket').getByRole('button',{name:'Histórico',exact:true}).click();await sol.locator('.timeline-item').first().waitFor();assert.doesNotMatch(await sol.locator('#acao-campos').textContent(),/Diagnóstico restrito/);await sol.locator('#fechar').click();
 await tec.locator('#atualizar').click();await acao(tec,'Resolver chamado',async()=>{await tec.locator('#acao [name=resolucao]').fill('Adaptador reconfigurado.');await tec.locator('#acao [name=artigoId]').selectOption({label:'Conexão — solução publicada'});});
 await sol.locator('#atualizar').click();await sol.locator('.tickets-table').getByText('Resolvido',{exact:true}).waitFor();await acao(sol,'Confirmar fechamento');await sol.locator('.tickets-table').getByText('Fechado',{exact:true}).waitFor();
 await admin.keyboard.press('Control+k');await admin.locator('#command-palette').waitFor();await admin.locator('#command-input').fill('Conexão');await admin.locator('.command-result').first().waitFor();assert.ok(await admin.locator('.command-result').count()>=2);await admin.locator('#command-close').click();
 const download=sol.waitForEvent('download');await sol.locator('#exportar').click();const arquivo=await download;assert.equal(arquivo.suggestedFilename(),'chamadoti-relatorio.csv');
 await tela(admin,'indicadores');await admin.locator('#dashboard-cards strong').first().waitFor();assert.equal(await admin.locator('#dashboard-cards strong').first().textContent(),'1');await admin.waitForFunction(()=>window.Chart&&window.Chart.getChart(document.querySelector('#chart-status')));await admin.waitForFunction(()=>window.Chart.getChart(document.querySelector('#chart-prioridade'))?.data.datasets.find(d=>d.label==='Dentro do prazo')?.data.reduce((a,b)=>a+b,0)===2);
 await admin.locator('[data-periodo=TODOS]').click();await admin.locator('#dashboard-periodo').getByText(/Aberturas/).waitFor();await admin.waitForFunction(()=>document.querySelector('#dashboard-cards strong')?.textContent==='1');
 await admin.waitForTimeout(600);await admin.screenshot({path:path.join(root,'.tools/enterprise-dark.png'),fullPage:true});await admin.locator('#theme-toggle').click();await admin.waitForTimeout(600);await admin.screenshot({path:path.join(root,'.tools/enterprise-light.png'),fullPage:true});
 assert.equal(await sol.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false,'Sem overflow no celular com tabela preenchida');assert.equal(await sol.locator('#prioridade-abertura').isVisible(),false);await sol.locator('#toast-region button').evaluateAll(bs=>bs.forEach(b=>b.click()));await sol.evaluate(()=>scrollTo(0,0));await sol.screenshot({path:path.join(root,'.tools/enterprise-mobile.png'),fullPage:true});
 await tela(admin,'catalogo');await admin.locator('#nova-categoria').click();await admin.locator('#acao [name=nome]').fill('Categoria executiva');await admin.locator('#acao [name=descricao]').fill('Homologação visual');await salvar(admin);
 const categoria=admin.locator('.knowledge-card').filter({has:admin.getByRole('heading',{name:'Categoria executiva',exact:true})});await categoria.getByRole('button',{name:'Configurar SLA'}).click();await admin.locator('#acao [name=prioridade]').selectOption('CRITICA');await admin.locator('#acao [name=primeiraRespostaMinutos]').fill('10');await admin.locator('#acao [name=resolucaoMinutos]').fill('100');await salvar(admin);
 await tela(admin,'usuarios');await admin.locator('.user-row').first().waitFor();
 const swagger=await admin.context().newPage();await swagger.goto(servidor.base+'/swagger-ui/index.html');await swagger.locator('.swagger-ui .info .title').waitFor();
 await sol.locator('#sair').click();await sol.locator('#login-panel').waitFor({state:'visible'});assert.equal(await sol.locator('#sidebar').isVisible(),false);
 assert.deepEqual(erros,[]);assert.equal(await sol.evaluate(()=>Object.keys(sessionStorage).length),0);
 console.log('Navegador aprovado: três perfis, tabela/Kanban, busca Ctrl+K, sugestões, CSV, temas persistentes, celular, ciclo completo, notas internas, dashboard/gráficos offline, categorias/SLA, usuários, Swagger e logout.');
}
rodar().catch(e=>{console.error(e);process.exitCode=1;}).finally(async()=>{if(browser)await browser.close();servidor?.encerrar();});
