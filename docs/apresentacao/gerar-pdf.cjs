'use strict';
const fs=require('node:fs'),path=require('node:path');
const {pathToFileURL}=require('node:url');
const {chromium}=require('../../.tools/browser/node_modules/playwright');
const root=path.resolve(__dirname,'../..'),assets=path.join(__dirname,'assets');
const escape=s=>s.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;');
function java(s){
 const exp=/("(?:\\.|[^"\\])*"|\/\/[^\n]*|\b(?:public|private|static|final|record|if|return|throw|new|switch|case|default|null)\b|@[A-Za-z]+|\b(?:Set|StatusChamado|TipoChamado|Impacto|Urgencia|Prioridade|RegraNegocioException)\b)/g;
 let resultado='',ultimo=0;
 for(const m of s.matchAll(exp)){
  resultado+=escape(s.slice(ultimo,m.index));
  const classe=m[0].startsWith('"')?'string':m[0].startsWith('//')?'comment':m[0].startsWith('@')?'annotation':/^[A-Z]/.test(m[0])?'type':'keyword';
  resultado+=`<span class="${classe}">${escape(m[0])}</span>`;ultimo=m.index+m[0].length;
 }
 return resultado+escape(s.slice(ultimo));
}
function trecho(arquivo,inicio,fim){
 const linhas=fs.readFileSync(path.join(root,arquivo),'utf8').split(/\r?\n/);
 const a=linhas.findIndex(l=>l.includes(inicio)),b=linhas.findIndex((l,i)=>i>a&&l.includes(fim));
 if(a<0||b<0)throw new Error('Trecho não encontrado: '+arquivo);
 return {arquivo,linhas:linhas.slice(a,b).map((texto,i)=>({numero:a+i+1,texto}))};
}
async function imprimirCodigo(pagina,recorte,nome){
 const html=`<!doctype html><html lang="pt-BR"><meta charset="utf-8"><style>*{box-sizing:border-box}body{margin:0;background:#0e192b;color:#e5edf8;font-family:Consolas,monospace;width:1120px}.window{padding:0 25px 22px}.title{font:600 17px 'Segoe UI',sans-serif;color:#b9c8dc;padding:19px 0;border-bottom:1px solid #30405a;margin-bottom:17px}.line{display:grid;grid-template-columns:37px 1fr;gap:15px;font-size:19px;line-height:29px}.number{color:#70849f;text-align:right;user-select:none}.code{white-space:pre-wrap;overflow-wrap:anywhere;tab-size:4}.keyword{color:#c9a6ff}.string{color:#b4dca1}.annotation{color:#f0cd8b}.type{color:#84d7e4}.comment{color:#9aadc5}</style><div class="window"><div class="title">${escape(path.basename(recorte.arquivo))} · Java · trecho real do projeto</div>${recorte.linhas.map(l=>`<div class="line"><span class="number">${l.numero}</span><span class="code">${java(l.texto)}</span></div>`).join('')}</div></html>`;
 await pagina.setViewportSize({width:1120,height:800});await pagina.setContent(html);await pagina.locator('.window').screenshot({path:path.join(assets,nome)});
}
(async()=>{let browser;try{
 browser=await chromium.launch({channel:'msedge',headless:true});
 const pagina=await browser.newPage({deviceScaleFactor:2});
 await imprimirCodigo(pagina,trecho('src/main/java/br/com/chamadoti/application/dto/ItsmDto.java','public record Abertura','public record Chamado'),'codigo-record.png');
 await imprimirCodigo(pagina,trecho('src/main/java/br/com/chamadoti/domain/chamado/CicloVidaChamado.java','Set<StatusChamado> permitidos','if(Set.of(StatusChamado.EM_ATENDIMENTO'),'codigo-switch.png');
 for(const nome of ['tela-fila.png','tela-kanban.png','tela-dashboard.png'])if(!fs.existsSync(path.join(assets,nome)))throw new Error('Execute capturar.cjs primeiro: '+nome);
 await pagina.setViewportSize({width:1280,height:720});
 await pagina.goto(pathToFileURL(path.join(__dirname,'slides.html')).href);await pagina.emulateMedia({media:'print'});
 await pagina.evaluate(()=>document.fonts.ready);await pagina.waitForFunction(()=>Array.from(document.images).every(i=>i.complete&&i.naturalWidth>0));
 const problemas=await pagina.locator('.slide').evaluateAll(slides=>slides.flatMap((s,i)=>{
  const r=s.getBoundingClientRect(),footer=s.querySelector('.footer').getBoundingClientRect();
  return Array.from(s.querySelectorAll('h1,h2,h3,.subtitle,.three,.code-layout,.data-layout,.closing-grid,.hero,.code-inline')).filter(e=>{const a=e.getBoundingClientRect();return a.right>r.right+1||a.left<r.left-1||a.bottom>footer.top-4;}).map(e=>({slide:i+1,elemento:e.className||e.tagName}));
 }));
 if(problemas.length)throw new Error('Conteúdo fora da área útil: '+JSON.stringify(problemas));
 const pdf=path.join(__dirname,'ChamadoTI_Apresentacao_Java.pdf');
 await pagina.pdf({path:pdf,printBackground:true,preferCSSPageSize:true,tagged:true,displayHeaderFooter:false});
 const preview=path.join(root,'.tools/apresentacao-previas');fs.mkdirSync(preview,{recursive:true});
 for(const [i,slide] of (await pagina.locator('.slide').all()).entries())await slide.screenshot({path:path.join(preview,`slide-${i+1}.png`)});
 console.log('PDF gerado: '+pdf+'; '+await pagina.locator('.slide').count()+' slides; fontes e imagens carregadas; layout verificado.');
}finally{await browser?.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
