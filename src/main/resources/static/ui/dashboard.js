import {desenharGraficos,limparGraficos,carregarGraficos,falharGraficos} from './charts.js';

const $=id=>document.getElementById(id);
const el=(tag,texto,classe)=>{const n=document.createElement(tag);if(texto!==undefined)n.textContent=String(texto);if(classe)n.className=classe;return n;};
const numero=n=>Number(n).toLocaleString('pt-BR',{maximumFractionDigits:1});
const percentual=n=>n==null?'Sem amostra':numero(n)+'%';
const data=d=>new Date(d).toLocaleString('pt-BR');
let app,iniciado=false,periodo='30D',serie='dia',versao=0,painel=null,consultaAplicada='';
const paths={volume:'M4 4h16v16H4z M8 8h8 M8 12h8 M8 16h4',fila:'M4 6h16 M4 12h12 M4 18h8',equipe:'M8 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8 M2 21v-2a6 6 0 0 1 12 0v2 M17 5a4 4 0 0 1 0 8 M18 16a5 5 0 0 1 4 5',sla:'M12 3 3 7v6c0 5 9 9 9 9s9-4 9-9V7z M8 12l3 3 5-6',tempo:'M12 8v5l3 2 M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18',resposta:'M4 4h16v12H9l-5 4z M8 8h8 M8 12h5'};
function icone(nome){const box=el('span',undefined,'kpi-icon');box.setAttribute('aria-hidden','true');const svg=document.createElementNS('http://www.w3.org/2000/svg','svg');svg.setAttribute('viewBox','0 0 24 24');svg.setAttribute('fill','none');svg.setAttribute('stroke','currentColor');svg.setAttribute('stroke-width','1.7');svg.setAttribute('stroke-linecap','round');svg.setAttribute('stroke-linejoin','round');const p=document.createElementNS(svg.namespaceURI,'path');p.setAttribute('d',paths[nome]);svg.append(p);box.append(svg);return box;}
function tabela(titulo,colunas,linhas){const t=el('table');t.append(el('caption',titulo));const h=el('thead'),r=el('tr');for(const c of colunas){const th=el('th',c);th.scope='col';r.append(th);}h.append(r);t.append(h);const b=el('tbody');for(const linha of linhas){const tr=el('tr');for(const v of linha)tr.append(el('td',v??'Sem amostra'));b.append(tr);}t.append(b);return t;}
function filtros(){const f=$('dashboard-filtros'),q=new URLSearchParams({periodo});for(const nome of ['categoriaId','tecnicoId','inicio','fim'])if(f.elements[nome].value)q.set(nome,f.elements[nome].value);return q;}
function seguro(fn){return async()=>{try{await fn();}catch(e){app.aviso(e.message,true);}};}
function iniciar(adapter){
 app=adapter;if(iniciado)return;iniciado=true;
 document.querySelectorAll('[data-periodo]').forEach(b=>b.onclick=seguro(async()=>{
  periodo=b.dataset.periodo;for(const campo of ['inicio','fim'])$('dashboard-filtros').elements[campo].value='';
  document.querySelectorAll('[data-periodo]').forEach(x=>x.setAttribute('aria-pressed',String(x===b)));await carregar(app);
 }));
 for(const nome of ['categoriaId','tecnicoId'])$('dashboard-filtros').elements[nome].addEventListener('change',seguro(()=>carregar(app)));
 for(const nome of ['inicio','fim'])$('dashboard-filtros').elements[nome].addEventListener('input',()=>{document.querySelectorAll('[data-periodo]').forEach(b=>b.setAttribute('aria-pressed','false'));});
 document.querySelectorAll('[data-serie]').forEach(b=>b.onclick=seguro(async()=>{serie=b.dataset.serie;document.querySelectorAll('[data-serie]').forEach(x=>x.setAttribute('aria-pressed',String(x===b)));if(painel)await graficos();}));
 $('dashboard-exportar').onclick=seguro(exportar);
 document.addEventListener('chamadoti:sessao',()=>{if(!app.sessao()){versao++;painel=null;consultaAplicada='';periodo='30D';serie='dia';limparGraficos();$('dashboard-ranking').replaceChildren();$('dashboard-alerta').textContent='';$('dashboard-exportar').disabled=true;document.querySelectorAll('[data-periodo]').forEach(b=>b.setAttribute('aria-pressed',String(b.dataset.periodo===periodo)));document.querySelectorAll('[data-serie]').forEach(b=>b.setAttribute('aria-pressed',String(b.dataset.serie===serie)));}});
}
function carregarSkeleton(){
 carregarGraficos();$('dashboard-exportar').disabled=true;
 for(const id of ['dashboard-cards','dashboard-ranking','chart-tabelas']){const n=$(id);n.replaceChildren();n.setAttribute('aria-busy','true');for(let i=0;i<(id==='dashboard-cards'?6:2);i++){const s=el('div',undefined,'skeleton');s.setAttribute('aria-hidden','true');n.append(s);}}
 $('tela-indicadores').setAttribute('aria-busy','true');$('chart-estado').textContent='Atualizando gráficos…';$('dashboard-alerta').textContent='';
}
export async function carregar(adapter){
 iniciar(adapter);const pedido=++versao,q=filtros();carregarSkeleton();$('dashboard-periodo').textContent='Atualizando indicadores…';
 try{
  const novo=await app.api('/api/indicadores?'+q);if(pedido!==versao||!app.sessao())return;
  painel=novo;consultaAplicada=q.toString();renderizar();await graficos();
 }catch(e){if(pedido!==versao)return;painel=null;falharGraficos();for(const id of ['dashboard-cards','dashboard-ranking','chart-tabelas'])$(id).replaceChildren(el('p','Não foi possível carregar. Atualize para tentar novamente.','dashboard-empty'));$('dashboard-periodo').textContent='Falha ao atualizar os indicadores.';$('chart-estado').textContent='Gráficos indisponíveis até a próxima atualização.';throw e;}
 finally{if(pedido===versao){$('tela-indicadores').removeAttribute('aria-busy');for(const id of ['dashboard-cards','dashboard-ranking','chart-tabelas'])$(id).removeAttribute('aria-busy');$('dashboard-exportar').disabled=!painel;}}
}
function cards(){
 const k=painel.kpis,destino=$('dashboard-cards');destino.replaceChildren();
 const itens=[
  ['Volume de chamados',numero(k.total),'total','volume','Aberturas no período',false],
  ['Fila em aberto',numero(k.abertos),'abertos','fila',`${k.criticos} de prioridade alta ou crítica`,true],
  ['Em atendimento',numero(k.emAtendimento),'emAtendimento','equipe','Dentre os abertos no período',null],
  ['Cumprimento global de SLA',percentual(k.slaGlobalPercentual),'slaGlobalPercentual','sla',`${k.slaCumpridos} de ${k.slaAvaliados} metas avaliadas`,false],
  ['Tempo médio de resolução',k.mttrFormatado,'mttrMinutos','tempo',`${k.resolucoesAvaliadas} resoluções no período`,true],
  ['Primeiro atendimento · FRT',k.frtFormatado,'frtMinutos','resposta',`${k.frtAvaliados} inícios de atendimento registrados`,true]
 ];
 for(const [titulo,valor,chave,simbolo,descricao,menorMelhor]of itens){
  const card=el('article'),top=el('div',undefined,'kpi-top');if(chave==='slaGlobalPercentual'&&k.slaGlobalPercentual!=null&&k.slaGlobalPercentual<95)card.classList.add('kpi-below');top.append(el('span',titulo,'kpi-label'),icone(simbolo));card.append(top,el('strong',valor));
  if(chave==='slaGlobalPercentual'){if(k.slaGlobalPercentual!=null){const p=el('progress',undefined,'kpi-progress');p.max=100;p.value=k.slaGlobalPercentual;p.setAttribute('aria-label','Cumprimento de SLA, referência visual de 95%');card.append(p);}card.append(el('span','Referência: 95% das metas avaliadas','sla-note'));}
  const rodape=el('div',undefined,'kpi-foot'),v=painel.variacoes[chave];let classe='neutral';
  if(v!=null&&v!==0&&menorMelhor!=null&&chave!=='total')classe=(menorMelhor?v<0:v>0)?'good':'bad';
  rodape.append(el('span',v==null?'Sem base comparável':`${v>0?'+':''}${numero(v)}${chave==='slaGlobalPercentual'?' p.p.':'%'} vs. anterior`,'trend '+classe),el('span',descricao));card.append(rodape);destino.append(card);
 }
}
function ranking(){
 const destino=$('dashboard-ranking');destino.replaceChildren();if(!painel.tecnicos.length){destino.append(el('p','Nenhum técnico neste filtro.','dashboard-empty'));return;}
 const t=tabela('Produtividade dos técnicos',['Posição','Técnico','Resolvidos / fechados','Carga ativa','MTTR','SLA'],[]);t.querySelector('caption').className='sr-only';const corpo=t.querySelector('tbody'),max=Math.max(1,...painel.tecnicos.map(t=>t.resolvidos));
 painel.tecnicos.forEach((tec,i)=>{
  const tr=el('tr'),pos=el('td'),top=i<3&&tec.resolvidos>0;pos.append(el('span','#'+(i+1),'rank-position'+(top?' top-'+(i+1):'')));tr.append(pos);
  const pessoa=el('td'),identidade=el('div',undefined,'rank-person'),nome=el('div'),avatar=el('span',tec.iniciais,'rank-avatar');nome.append(el('strong',tec.nome),el('small',tec.especialidade||'Suporte técnico'));const foto=app.fotoTecnico(tec.id);if(foto){const img=el('img');img.src=foto;img.alt='';avatar.replaceChildren(img);}identidade.append(avatar,nome);pessoa.append(identidade);tr.append(pessoa);
  const volume=el('td',undefined,'rank-volume'),progresso=el('progress',undefined,'rank-progress');progresso.max=max;progresso.value=tec.resolvidos;progresso.setAttribute('aria-label',`${tec.resolvidos} resolvidos por ${tec.nome}`);volume.append(el('strong',numero(tec.resolvidos)),progresso);tr.append(volume,el('td',numero(tec.cargaAtiva)));
  const mttr=el('td'),comparavel=tec.mttrMinutos!=null&&painel.kpis.mttrMinutos!=null;mttr.append(el('span',tec.mttrFormatado,'mttr-badge '+(comparavel?(tec.mttrMinutos<=painel.kpis.mttrMinutos?'mttr-good':'mttr-slow'):'')));mttr.title=comparavel?'Comparado ao MTTR global do período':'Sem amostra comparável';tr.append(mttr,el('td',percentual(tec.slaPercentual),'rank-sla'+(tec.slaPercentual!=null&&tec.slaPercentual<95?' low':'')));corpo.append(tr);
 });destino.append(t);
}
function tabelas(){
 const p=painel,destino=$('chart-tabelas');destino.replaceChildren(
  tabela('Evolução diária',['Data','Abertos','Resolvidos'],p.evolucaoDiaria.map(d=>[d.data,d.abertos,d.resolvidos])),
  tabela('Evolução mensal',['Mês','Abertos','Resolvidos','SLA de resolução'],p.evolucaoMensal.map(m=>[m.rotulo,m.abertos,m.resolvidos,percentual(m.slaPercentual)])),
  tabela('Demanda por categoria',['Categoria','Total','Participação','Em aberto'],p.categorias.map(c=>[c.nome,c.total,percentual(c.percentual),c.abertos])),
  tabela('SLA por prioridade',['Prioridade','Metas cumpridas','Metas violadas','Pendentes (fora do percentual)','Em risco (pendentes)','Metas avaliadas','Cumprimento (%)'],p.slaPorPrioridade.map(s=>[app.prioridadeTexto[s.prioridade],s.noPrazo,s.violados,s.pendentes,s.proximosVencimento,s.avaliados,percentual(s.percentual)])),
  tabela('Distribuição por status',['Status','Total'],Object.entries(p.porStatus).map(([s,n])=>[app.statusTexto[s],n])),
  tabela('Distribuição por prioridade',['Prioridade','Total'],Object.entries(p.porPrioridade).map(([s,n])=>[app.prioridadeTexto[s],n]))
 );
}
function renderizar(){
 cards();ranking();tabelas();$('dashboard-periodo').textContent=`Aberturas de ${data(painel.inicio)} até ${data(painel.fim)} (exclusivo).`;
 const k=painel.kpis,alerta=$('dashboard-alerta');alerta.className=k.violados||k.proximosVencimento?'has-warning':'';alerta.textContent=`${k.violados} ${k.violados===1?'chamado ativo':'chamados ativos'} com SLA violado · ${k.proximosVencimento} ${k.proximosVencimento===1?'próximo':'próximos'} do vencimento. Cancelados são excluídos das avaliações.`;
 $('dashboard-amostras').textContent=painel.metodologia;
}
async function graficos(){
 if(!painel)return;
 $('dashboard-janela').textContent=serie==='dia'?`Visão diária: de ${painel.inicioSerieDiaria.split('-').reverse().join('/')} até o fim do intervalo (até 30 dias).`:`Últimos 12 meses até o fim selecionado; valores restritos ao intervalo filtrado. SLA mensal no tooltip.`;
 await desenharGraficos(painel,{...app,serie,filtrarCategoria:async id=>{const f=$('dashboard-filtros');await app.filtrarDashboard({categoriaId:String(id),tecnicoId:f.elements.tecnicoId.value,inicio:painel.inicio,fim:painel.fim});},filtrarStatus:status=>{const f=$('dashboard-filtros');return app.filtrarDashboard({status,categoriaId:f.elements.categoriaId.value,tecnicoId:f.elements.tecnicoId.value,inicio:painel.inicio,fim:painel.fim});}});
}
function exportar(){
 if(!painel||filtros().toString()!==consultaAplicada)throw new Error('Atualize os indicadores antes de exportar os filtros alterados.');
 const k=painel.kpis,f=$('dashboard-filtros');
 const linhas=[['Resumo executivo ChamadoTI'],['Metodologia',painel.metodologia],['Início',painel.inicio],['Fim exclusivo',painel.fim],['Categoria selecionada',f.elements.categoriaId.selectedOptions[0].textContent],['Técnico selecionado',f.elements.tecnicoId.selectedOptions[0].textContent],['Indicador','Valor'],
  ['Total de chamados',k.total],['Fila em aberto',k.abertos],['Em atendimento',k.emAtendimento],['Alta ou crítica em aberto',k.criticos],['SLA global (%)',k.slaGlobalPercentual??'Sem amostra'],['Metas avaliadas',k.slaAvaliados],['Metas cumpridas',k.slaCumpridos],['Ativos com SLA violado',k.violados],['Próximos do vencimento',k.proximosVencimento],['Tempo médio de resolução',k.mttrFormatado],['MTTR em minutos',k.mttrMinutos??'Sem amostra'],['Resoluções avaliadas',k.resolucoesAvaliadas],['Primeiro atendimento médio',k.frtFormatado],['FRT em minutos',k.frtMinutos??'Sem amostra'],['Inícios de atendimento avaliados',k.frtAvaliados],
  [],['Técnico','Especialidade','Resolvidos','Carga ativa','MTTR','SLA de resolução (%)'],...painel.tecnicos.map(t=>[t.nome,t.especialidade,t.resolvidos,t.cargaAtiva,t.mttrFormatado,t.slaPercentual??'Sem amostra']),[],['Categoria','Total','Percentual','Em aberto'],...painel.categorias.map(c=>[c.nome,c.total,c.percentual,c.abertos]),[],['Mês','Abertos','Resolvidos','SLA (%)'],...painel.evolucaoMensal.map(m=>[m.rotulo,m.abertos,m.resolvidos,m.slaPercentual??'Sem amostra']),[],['Data','Abertos','Resolvidos'],...painel.evolucaoDiaria.map(d=>[d.data,d.abertos,d.resolvidos]),[],['Status','Total'],...Object.entries(painel.porStatus).map(([s,n])=>[app.statusTexto[s],n]),[],['Prioridade','Total'],...Object.entries(painel.porPrioridade).map(([s,n])=>[app.prioridadeTexto[s],n])];
 linhas.push([],['SLA por prioridade: metas de resposta + resolução; pendentes fora do percentual'],['Prioridade','Metas cumpridas','Metas violadas','Pendentes (inclui risco)','Em risco','Metas avaliadas','Cumprimento (%)'],...painel.slaPorPrioridade.map(s=>[app.prioridadeTexto[s.prioridade],s.noPrazo,s.violados,s.pendentes,s.proximosVencimento,s.avaliados,s.percentual??'Sem amostra']));
 const celula=v=>{let s=typeof v==='number'?v.toLocaleString('pt-BR',{useGrouping:false,maximumFractionDigits:2}):String(v??'');if(/^[\s]*[=+\-@]/.test(s))s="'"+s;return '"'+s.replaceAll('"','""')+'"';};
 const blob=new Blob(['\uFEFF'+linhas.map(l=>l.map(celula).join(';')).join('\r\n')],{type:'text/csv;charset=utf-8'}),url=URL.createObjectURL(blob),a=el('a');a.href=url;a.download='chamadoti-resumo-executivo.csv';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);app.aviso('Resumo executivo exportado.');
}
