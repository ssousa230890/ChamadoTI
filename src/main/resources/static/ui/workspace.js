import {iniciarTema} from './theme.js';
import {desenharGraficos,limparGraficos} from './charts.js';

iniciarTema();
const app=window.chamadoApp||await new Promise(resolve=>window.addEventListener('chamadoti:ready',()=>resolve(window.chamadoApp),{once:true}));
const $=id=>document.getElementById(id);
const el=(tag,texto,classe)=>{const e=document.createElement(tag);if(texto!==undefined)e.textContent=texto;if(classe)e.className=classe;return e;};
const seguro=fn=>async()=>{try{await fn();}catch(e){app.aviso(e.message||'Não foi possível concluir a operação.',true);}};
let visualizacao='tabela',cartoes=new Map(),buscaTimer,sugestaoTimer,buscaVersao=0,sugestaoVersao=0;

function sessao(){
 const u=app.sessao(),ativa=!!u;document.body.classList.toggle('authenticated',ativa);
 for(const id of ['sidebar','sidebar-toggle','quick-search','avatar'])$(id).hidden=!ativa;
 if(u){$('avatar').textContent=u.nome.split(' ').filter(Boolean).slice(0,2).map(n=>n[0]).join('').toUpperCase();}
 else{visualizacao='tabela';cartoes.clear();$('operacao').replaceChildren();$('command-palette').close();$('command-results').replaceChildren();$('command-input').value='';buscaVersao++;sugestaoVersao++;clearTimeout(buscaTimer);clearTimeout(sugestaoTimer);limparGraficos();}
}
document.addEventListener('chamadoti:sessao',sessao);sessao();
const icons={chamados:'▤',conhecimento:'▣',indicadores:'◴',catalogo:'⚙',usuarios:'♙'};
document.querySelectorAll('[data-tela]').forEach(b=>{b.dataset.icon=icons[b.dataset.tela];b.title=b.textContent;b.setAttribute('aria-label',b.textContent);const span=el('span',b.textContent);b.replaceChildren(span);b.addEventListener('click',()=>{if(innerWidth<1000)document.body.classList.remove('sidebar-open');});});
$('sidebar-toggle').onclick=()=>{if(innerWidth<1000){document.body.classList.toggle('sidebar-open');$('sidebar-toggle').setAttribute('aria-expanded',String(document.body.classList.contains('sidebar-open')));}else{document.body.classList.toggle('sidebar-collapsed');$('sidebar-toggle').setAttribute('aria-expanded',String(!document.body.classList.contains('sidebar-collapsed')));}};

document.addEventListener('chamadoti:aviso',e=>{
 const toast=el('div',undefined,'toast '+(e.detail.erro?'toast-error':'toast-success'));toast.setAttribute('role',e.detail.erro?'alert':'status');toast.append(el('span',e.detail.erro?'!':'✓','toast-icon'),el('p',e.detail.texto));
 const fechar=el('button','×');fechar.type='button';fechar.setAttribute('aria-label','Dispensar notificação');fechar.onclick=()=>toast.remove();toast.append(fechar);$('toast-region').append(toast);setTimeout(()=>toast.remove(),e.detail.erro?12000:6000);
});
function skeleton(destino){if(!destino)return;destino.replaceChildren();for(let i=0;i<3;i++){const s=el('div',undefined,'skeleton');s.setAttribute('aria-hidden','true');destino.append(s);}destino.setAttribute('aria-busy','true');}
document.addEventListener('chamadoti:carregando',e=>{const destino=$(e.detail);skeleton(destino);});

function detalhes(c){
 const card=cartoes.get(c.id);if(!card)return;
 const acoes=card.querySelector('.actions'),prazos=card.querySelector('.sla-detalhes'),artigo=[...card.querySelectorAll('button')].find(b=>b.textContent==='Ler artigo da solução');
 const topo=el('div',undefined,'ticket-detail-badges');topo.append(el('span',app.statusTexto[c.status],'badge '+c.status),el('span',app.prioridadeTexto[c.prioridade],'priority '+c.prioridade),el('span',c.categoria.nome,'ticket-category'));
 const descricao=el('section',undefined,'ticket-detail-section');descricao.append(el('h3','Descrição da solicitação'),el('p',c.descricao,'description'));
 const infos=el('dl',undefined,'ticket-facts');for(const [nome,valor]of [['Solicitante',c.solicitante.nome],['E-mail',c.solicitante.email],['Responsável',c.tecnico?.nome||'Aguardando atribuição'],['Abertura',data(c.abertura)],['Categoria',c.categoria.nome],['Prioridade',app.prioridadeTexto[c.prioridade]]]){const par=el('div');par.append(el('dt',nome),el('dd',valor));infos.append(par);}
 card.replaceChildren(topo,descricao,infos);
 if(prazos)card.append(prazos);
 if(c.resolucao||artigo){const solucao=el('section',undefined,'ticket-solution');solucao.append(el('h3','Solução registrada'));if(c.resolucao)solucao.append(el('p',c.resolucao));if(artigo)solucao.append(artigo);card.append(solucao);}
 if(acoes){const secao=el('section',undefined,'ticket-detail-section');secao.append(el('h3','Ações do atendimento'),acoes);card.append(secao);}
 app.prepararAcao(c.protocolo,c.titulo);$('confirmar').hidden=true;$('acao-campos').append(card);sugestoes(c.categoria.id,c.titulo+' '+c.descricao,$('acao-campos'));$('acao').showModal();
}
const data=valor=>valor?new Date(valor).toLocaleString('pt-BR',{day:'2-digit',month:'2-digit',year:'numeric',hour:'2-digit',minute:'2-digit'}):'—';
function responsavel(c){const pessoa=el('span',undefined,'ticket-person'),nome=c.tecnico?.nome,foto=app.fotoTecnico(c.tecnico?.usuarioId);const avatar=el('span',nome?nome.split(' ').filter(Boolean).slice(0,2).map(n=>n[0]).join(''):'—','ticket-avatar');if(foto){const img=el('img');img.src=foto;img.alt='';avatar.replaceChildren(img);}avatar.setAttribute('aria-hidden','true');pessoa.append(avatar,el('span',nome||'Não atribuído'));return pessoa;}
function prazo(c){const box=el('div',undefined,'ticket-deadline');box.append(el('span',c.slaAplicavel?app.slaTexto[c.slaResolucao.situacao]:'Não aplicável','sla-pill '+(c.slaAplicavel?c.slaResolucao.situacao:'NA')));if(c.slaAplicavel&&c.slaResolucao.prazo)box.append(el('small',(c.slaResolucao.concluidoEm?'Concluído: ':'Limite: ')+data(c.slaResolucao.concluidoEm||c.slaResolucao.prazo)));return box;}
function botao(texto,fn,classe='secondary'){const b=el('button',texto,classe);b.type='button';b.onclick=seguro(fn);return b;}
function montarOperacao(){
 const dados=app.chamados();cartoes=new Map([...$('chamados').querySelectorAll('.ticket')].map((c,i)=>[dados[i]?.id,c]));
 const destino=$('operacao');destino.replaceChildren();destino.removeAttribute('aria-busy');$('chamados').hidden=true;
 if(!dados.length){const vazio=el('div',undefined,'empty-state');vazio.append(el('div','▤','empty-symbol'),el('h3','Nenhum chamado por aqui'),el('p','Ajuste os filtros ou abra uma solicitação para começar.'),botao('Nova solicitação',()=>{$('novo').scrollIntoView({behavior:'smooth'});$('abertura').elements.titulo.focus();}));destino.append(vazio);return;}
 if(visualizacao==='kanban'&&app.equipe()){
  const quadro=el('div',undefined,'kanban');quadro.tabIndex=0;quadro.setAttribute('aria-label','Quadro de chamados. Role horizontalmente para ver todas as etapas.');for(const status of ['ABERTO','EM_TRIAGEM','EM_ATENDIMENTO','AGUARDANDO_USUARIO','RESOLVIDO','FECHADO','CANCELADO']){const titulo=app.statusTexto[status],coluna=el('section',undefined,'kanban-column'),itens=dados.filter(c=>c.status===status);coluna.dataset.status=status;const cabecalho=el('h3',titulo);cabecalho.append(el('span',String(itens.length),'kanban-count'));coluna.append(cabecalho);if(!itens.length)coluna.append(el('p','Nenhum chamado nesta etapa','kanban-empty'));for(const c of itens){const card=el('article',undefined,'kanban-card');card.dataset.priority=c.prioridade;const top=el('div',undefined,'kanban-card-top');top.append(el('span',c.protocolo,'ticket-protocol'),el('span',app.prioridadeTexto[c.prioridade],'priority '+c.prioridade));card.append(top,el('h3',c.titulo),el('span',c.categoria.nome,'ticket-category'),prazo(c));const rodape=el('div',undefined,'kanban-card-footer');rodape.append(responsavel(c),botao('Ver detalhes',()=>detalhes(c)));card.append(rodape);coluna.append(card);}quadro.append(coluna);}destino.append(quadro);
 }else{
  const wrap=el('div',undefined,'table-scroll'),table=el('table',undefined,'tickets-table'),thead=el('thead'),tr=el('tr');for(const t of ['Chamado','Status','Prioridade','Responsável','SLA de resolução','']){const th=el('th',t);th.scope='col';tr.append(th);}thead.append(tr);table.append(thead);const tbody=el('tbody');
  table.setAttribute('aria-label','Chamados de suporte');wrap.tabIndex=0;wrap.setAttribute('role','region');wrap.setAttribute('aria-label','Tabela de chamados, com rolagem horizontal em telas pequenas');
  for(const c of dados){const row=el('tr');row.dataset.chamado=c.id;const titulo=el('td');titulo.append(el('span',c.protocolo,'ticket-protocol'),el('h3',c.titulo),el('span',c.categoria.nome+' · '+c.solicitante.nome,'meta'));row.append(titulo);
   for(const [texto,classe]of [[app.statusTexto[c.status],'badge '+c.status],[app.prioridadeTexto[c.prioridade],'priority '+c.prioridade]]){const td=el('td');td.append(el('span',texto,classe));row.append(td);}const pessoa=el('td'),sla=el('td');pessoa.append(responsavel(c));sla.append(prazo(c));row.append(pessoa,sla);const acao=el('td'),abrir=botao('Ver detalhes',()=>detalhes(c));abrir.setAttribute('aria-label','Ver detalhes de '+c.protocolo);acao.append(abrir);row.append(acao);tbody.append(row);}
  table.append(tbody);wrap.append(table);destino.append(wrap);
 }
 $('view-hint').textContent=visualizacao==='kanban'?'Quadro da página atual. Use os filtros e a paginação para percorrer a fila.':'Resultados filtrados e paginados. Selecione um chamado para operar.';
}
document.addEventListener('chamadoti:lista',montarOperacao);document.addEventListener('chamadoti:abrir',e=>{const c=app.chamados().find(x=>x.id===e.detail);if(c)detalhes(c);});
document.querySelectorAll('[data-view]').forEach(b=>b.onclick=()=>{visualizacao=b.dataset.view;if(!app.equipe())visualizacao='tabela';document.querySelectorAll('[data-view]').forEach(x=>x.setAttribute('aria-pressed',String(x.dataset.view===visualizacao)));app.renderizar();});
$('exportar').onclick=seguro(async()=>{const b=$('exportar');b.disabled=true;try{const blob=await app.api('/api/chamados/exportar?'+app.filtros());const url=URL.createObjectURL(blob),a=el('a');a.href=url;a.download='chamadoti-relatorio.csv';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);app.aviso('Relatório exportado com os filtros atuais.');}finally{b.disabled=false;}});

function abrirBusca(){if(!app.sessao())return;$('command-palette').showModal();$('command-input').focus();}
$('quick-search').onclick=abrirBusca;$('command-close').onclick=()=>$('command-palette').close();
document.addEventListener('keydown',e=>{if((e.ctrlKey||e.metaKey)&&e.key.toLowerCase()==='k'){e.preventDefault();abrirBusca();}});
$('command-input').oninput=()=>{clearTimeout(buscaTimer);const versao=++buscaVersao;buscaTimer=setTimeout(seguro(async()=>{
 const texto=$('command-input').value.trim();$('command-results').replaceChildren();if(texto.length<2){$('command-state').textContent='Digite pelo menos 2 caracteres.';return;}
 $('command-state').textContent='Buscando…';const dados=await app.api('/api/busca?'+new URLSearchParams({texto}));if(versao!==buscaVersao)return;
 $('command-state').textContent=dados.length?`${dados.length} resultados. Use Tab e Enter para abrir.`:'Nenhum resultado. Tente outro termo.';
 for(const r of dados){const b=botao(`${r.tipo==='ARTIGO'?'▣ Artigo':'▤ '+r.referencia} · ${r.titulo} — ${r.contexto}`,async()=>{$('command-palette').close();if(r.tipo==='ARTIGO')await app.verArtigo(r.id);else{await app.mostrarTela('chamados');const c=await app.api('/api/chamados/'+r.id);app.mostrarChamado(c);}},'command-result');$('command-results').append(b);}
 }),250);};

async function sugestoes(categoriaId,texto,destino){
 const v=++sugestaoVersao;let box=destino.querySelector('.suggestions');if(!box){box=el('aside',undefined,'suggestions');destino.append(box);}
 const dados=await app.api('/api/artigos/sugestoes?'+new URLSearchParams({categoriaId:categoriaId||'',texto:texto.slice(0,1000)}));if(v!==sugestaoVersao||!box.isConnected)return;box.replaceChildren();box.hidden=!dados.length;
 if(dados.length){box.append(el('p','Talvez a solução já esteja aqui','eyebrow'));for(const a of dados)box.append(botao(a.titulo,()=>{if($('acao').open)$('acao').close();return app.verArtigo(a.id);},'suggestion-link'));}
}
const abertura=$('abertura'),sugestoesBox=el('div');abertura.before(sugestoesBox);
for(const campo of ['titulo','descricao','categoriaId'])abertura.elements[campo].addEventListener(campo==='categoriaId'?'change':'input',()=>{clearTimeout(sugestaoTimer);sugestaoTimer=setTimeout(seguro(()=>sugestoes(abertura.elements.categoriaId.value,abertura.elements.titulo.value+' '+abertura.elements.descricao.value,sugestoesBox)),450);});

document.addEventListener('chamadoti:dashboard',e=>{desenharGraficos(e.detail,app);});
