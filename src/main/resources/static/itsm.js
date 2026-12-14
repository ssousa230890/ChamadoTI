'use strict';
// O JWT permanece somente em memória. Recarregar a página exige novo login.
let acaoExtra=null,categoriasCatalogo=[],paginaArtigos=0,telaAtual='chamados';
const slaTexto={NO_PRAZO:'No prazo',PROXIMO_VENCER:'Próximo do vencimento',VIOLADO:'Violado'};
const tipoTexto={INCIDENTE:'Incidente',REQUISICAO_SERVICO:'Requisição de serviço',DUVIDA:'Dúvida'};
const nivelTexto={BAIXO:'baixo',BAIXA:'baixa',MEDIO:'médio',MEDIA:'média',ALTO:'alto',ALTA:'alta'};
const formatarData=v=>v?new Date(v).toLocaleString('pt-BR'):'—';
const executar=fn=>async()=>{try{await fn();}catch(e){aviso(e.message||'Falha de conexão.',true);}};

function botaoAcao(texto,fn,classe='secondary') {
 const b=elemento('button',texto,classe);b.type='button';b.onclick=executar(fn);return b;
}
function paginacao(destino,p,carregarPagina) {
 destino.replaceChildren();
 const anterior=botaoAcao('Anterior',()=>carregarPagina(p.number-1));anterior.disabled=p.first;
 const proxima=botaoAcao('Próxima',()=>carregarPagina(p.number+1));proxima.disabled=p.last;
 destino.append(anterior,elemento('span',`Página ${p.number+1} de ${Math.max(1,p.totalPages)} · ${p.totalElements} registros`),proxima);
}
function preencherSelect(select,categorias,todas=true) {
 select.replaceChildren();if(todas){const o=elemento('option','Todas');o.value='';select.append(o);}
 for(const c of categorias){const o=elemento('option',c.nome+(c.ativa?'':' (inativa)'));o.value=String(c.id);select.append(o);}
}
function limparModulos() {
 fotosTecnicos.clear();
 acaoExtra=null;categoriasCatalogo=[];paginaArtigos=0;telaAtual='chamados';
 document.querySelectorAll('[data-admin],[data-equipe]').forEach(e=>e.hidden=true);
 document.querySelectorAll('[data-modulo]').forEach(e=>e.hidden=true);
 for(const id of ['artigos-lista','artigos-paginacao','dashboard-cards','dashboard-status','dashboard-amostras','dashboard-periodo','categorias-lista','chart-tabelas'])$(id).replaceChildren();
 for(const id of ['artigos-filtros','dashboard-filtros'])$(id).reset();$('dashboard-filtros').dataset.todos='false';
 for(const id of ['filtro-protocolo','filtro-prioridade','filtro-categoria','filtro-tecnico'])$(id).value='';
}
async function iniciarModulos() {
 $('prioridade-abertura').hidden=!equipe();if(!equipe())$('abertura').elements.prioridade.value='';
 document.querySelectorAll('[data-admin]').forEach(e=>e.hidden=usuario.perfil!=='ADMIN');
 document.querySelectorAll('[data-equipe]').forEach(e=>e.hidden=!equipe());
 await atualizarCatalogo();
 $('filtro-tecnico-label').hidden=!equipe();
 if(equipe()){
  const tecnicos=await api('/api/usuarios/tecnicos');const s=$('filtro-tecnico');s.replaceChildren();
  const todos=elemento('option','Todos');todos.value='';s.append(todos);
  for(const t of tecnicos){const o=elemento('option',t.nome);o.value=String(t.id);s.append(o);}$('dashboard-tecnico').replaceChildren(...[...s.options].map(o=>o.cloneNode(true)));
 }
 await mostrarTela('chamados');
}
async function atualizarCatalogo() {
 categoriasCatalogo=await api('/api/categorias');
 for(const id of ['filtro-categoria','artigos-categoria','dashboard-categoria']){const s=$(id),valor=s.value;preencherSelect(s,categoriasCatalogo);s.value=valor;}
 const s=$('abertura').elements.categoriaId,valor=s.value;preencherSelect(s,categoriasCatalogo.filter(c=>c.ativa),false);if([...s.options].some(o=>o.value===valor))s.value=valor;
}
async function mostrarTela(tela) {
 if(['indicadores','catalogo','usuarios'].includes(tela)&&usuario?.perfil!=='ADMIN')return;
 telaAtual=tela;
 document.querySelectorAll('[data-modulo]').forEach(e=>e.hidden=e.id!==(tela==='usuarios'?'usuarios-painel':'tela-'+tela));
 document.querySelectorAll('[data-tela]').forEach(b=>{if(b.dataset.tela===tela)b.setAttribute('aria-current','page');else b.removeAttribute('aria-current');});
 if(tela==='conhecimento')await carregarArtigos(0);
 if(tela==='chamados'&&chamados.length)renderizar();
 if(tela==='indicadores')await carregarDashboard();
 if(tela==='catalogo')await carregarCatalogo();
 if(tela==='usuarios'){paginaUsuarios=0;await carregarUsuarios();}
}
document.querySelectorAll('[data-tela]').forEach(b=>b.onclick=executar(()=>mostrarTela(b.dataset.tela)));

function adicionarFiltros(q) {
 for(const [id,nome]of [['filtro-protocolo','protocolo'],['filtro-prioridade','prioridade'],['filtro-categoria','categoriaId'],['filtro-tecnico','tecnicoId']]) {
  if($(id).value.trim()&&(nome!=='tecnicoId'||equipe()))q.set(nome,$(id).value.trim());
 }
}
for(const id of ['filtro-protocolo','filtro-prioridade','filtro-categoria','filtro-tecnico'])$(id).onchange=executar(async()=>{paginaChamados=0;await carregar();});
$('limpar-filtros').onclick=executar(async()=>{for(const id of ['busca','filtro','filtro-protocolo','filtro-prioridade','filtro-categoria','filtro-tecnico'])$(id).value='';paginaChamados=0;await carregar();});

function adicionarPrazos(card,c) {
 const box=elemento('details',undefined,'sla-detalhes');box.append(elemento('summary','Prazos e classificação'));
 box.append(elemento('p',`${tipoTexto[c.tipo]} · Impacto ${nivelTexto[c.impacto]} · Urgência ${nivelTexto[c.urgencia]}`));
 if(c.slaAplicavel)for(const [titulo,indicador]of [['Primeira resposta',c.slaPrimeiraResposta],['Resolução',c.slaResolucao]]) {
  box.append(elemento('p',`${titulo}: ${slaTexto[indicador.situacao]}\nLimite: ${formatarData(indicador.prazo)}${indicador.concluidoEm?' · Concluído: '+formatarData(indicador.concluidoEm):''}`,'sla '+indicador.situacao));
 }
 if(c.resolvidoEm)box.append(elemento('p','Resolvido em '+formatarData(c.resolvidoEm)));
 if(c.fechadoEm)box.append(elemento('p','Fechado em '+formatarData(c.fechadoEm)));
 card.append(box);
}

async function selecionarArtigo(c) {
 const select=campo('artigoId','Artigo de solução (opcional)','text','',[['','Sem artigo vinculado']]);select.required=false;
 const label=elemento('label','Buscar artigo nesta categoria'),busca=elemento('input');busca.type='search';busca.maxLength=160;label.append(busca);
 const lista=elemento('div',undefined,'article-picker');lista.append(label);
 let pagina=0,consulta='',geracao=0;
 const mais=botaoAcao('Carregar mais artigos',()=>buscar(pagina+1,false));mais.hidden=true;
 const estado=elemento('p','Somente artigos publicados da mesma categoria.','meta');
 async function buscar(n,limpar) {
  const atual=++geracao;
  const q=new URLSearchParams({categoriaId:String(c.categoria.id),page:String(n),size:'25',texto:consulta});
  const p=await api('/api/artigos?'+q);if(atual!==geracao)return;pagina=p.number;
  if(limpar){select.replaceChildren();const o=elemento('option','Sem artigo vinculado');o.value='';select.append(o);}
  for(const a of p.content.filter(a=>a.publicado)){const o=elemento('option',a.titulo);o.value=String(a.id);select.append(o);}
  mais.hidden=p.last;estado.textContent=`${select.options.length-1} artigos publicados disponíveis. A vinculação é opcional.`;
 }
 lista.append(botaoAcao('Buscar artigos',()=>{consulta=busca.value.trim();return buscar(0,true);}),mais,estado);$('acao-campos').append(lista);
 await buscar(0,true);
}

async function carregarArtigos(pagina=paginaArtigos) {
 const q=new URLSearchParams(new FormData($('artigos-filtros')));if(!q.get('categoriaId'))q.delete('categoriaId');q.set('page',String(pagina));q.set('size','10');
 $('artigos-estado').textContent='Carregando artigos…';
 try{const p=await api('/api/artigos?'+q);paginaArtigos=p.number;$('artigos-lista').replaceChildren();
  for(const a of p.content){const row=elemento('article',undefined,'knowledge-card');const categoria=categoriasCatalogo.find(c=>c.id===a.categoriaId);
   row.append(elemento('p',`${categoria?.nome||'Categoria'} · ${a.publicado?'Publicado':'Rascunho'}`,'eyebrow'),elemento('h2',a.titulo),elemento('p',a.conteudo.slice(0,240)+(a.conteudo.length>240?'…':''),'article-preview'),elemento('p','Atualizado em '+formatarData(a.atualizadoEm),'meta'));
   const acoes=elemento('div',undefined,'actions');acoes.append(botaoAcao('Ler artigo',()=>verArtigo(a.id)));
   if(equipe())acoes.append(botaoAcao('Editar',()=>editarArtigo(a)),botaoAcao('Excluir',()=>excluirArtigo(a),'danger'));
   row.append(acoes);$('artigos-lista').append(row);
  }
  $('artigos-estado').textContent=p.content.length?'': 'Nenhum artigo encontrado para estes filtros.';
  paginacao($('artigos-paginacao'),p,carregarArtigos);
 }catch(e){$('artigos-estado').textContent='Não foi possível carregar os artigos.';throw e;}
}
$('artigos-filtros').onsubmit=e=>{e.preventDefault();executar(()=>carregarArtigos(0))();};
async function verArtigo(id) {
 const a=await api('/api/artigos/'+id);prepararAcao(a.titulo,`${categoriasCatalogo.find(c=>c.id===a.categoriaId)?.nome||'Artigo'} · ${a.publicado?'Publicado':'Rascunho'}`);
 $('acao-campos').append(elemento('div',a.conteudo,'article-body'));$('confirmar').hidden=true;$('acao').showModal();
}
function editarArtigo(a=null) {
 prepararAcao(a?'Editar artigo':'Novo artigo','Compartilhe instruções claras. O conteúdo é exibido como texto.');
 campo('titulo','Título','text',a?.titulo||'').maxLength=200;
 const opcoes=categoriasCatalogo.filter(c=>c.ativa||c.id===a?.categoriaId).map(c=>[String(c.id),c.nome+(c.ativa?'':' (inativa)')]);
 campo('categoriaId','Categoria','text',String(a?.categoriaId||opcoes[0]?.[0]||''),opcoes);
 campo('conteudo','Conteúdo','textarea',a?.conteudo||'').maxLength=50000;
 campo('publicado','Publicação','text',String(a?.publicado??false),[['false','Rascunho — visível somente para a equipe'],['true','Publicado — visível aos solicitantes']]);
 acaoExtra=async d=>{d.categoriaId=Number(d.categoriaId);d.publicado=d.publicado==='true';await api('/api/artigos'+(a?'/'+a.id:''),d,a?'PUT':'POST');await carregarArtigos(a?paginaArtigos:0);};
 $('acao').showModal();
}
$('novo-artigo').onclick=()=>editarArtigo();
function excluirArtigo(a) {
 prepararAcao('Excluir artigo',`Excluir “${a.titulo}”? Artigos vinculados a chamados devem ser despublicados em vez de excluídos.`);
 $('confirmar').textContent='Confirmar exclusão';acaoExtra=async()=>{await api('/api/artigos/'+a.id,undefined,'DELETE');await carregarArtigos(0);};$('acao').showModal();
}

async function carregarDashboard() {
 return (await import('./ui/dashboard.js')).carregar(window.chamadoApp);
}
$('dashboard-filtros').onsubmit=e=>{e.preventDefault();executar(carregarDashboard)();};

async function carregarCatalogo() {
 await atualizarCatalogo();$('categorias-lista').replaceChildren();
 for(const c of categoriasCatalogo){const row=elemento('article',undefined,'knowledge-card');row.append(elemento('h2',c.nome),elemento('p',c.descricao),elemento('p',c.ativa?'Ativa':'Inativa','badge'));
  const a=elemento('div',undefined,'actions');a.append(botaoAcao('Editar categoria',()=>editarCategoria(c)),botaoAcao('Configurar SLA',()=>editarSla(c)));row.append(a);$('categorias-lista').append(row);}
 if(!categoriasCatalogo.length)$('categorias-lista').append(elemento('p','Nenhuma categoria cadastrada.','empty'));
}
function editarCategoria(c=null) {
 prepararAcao(c?'Editar categoria':'Nova categoria','Desativar preserva os chamados existentes e impede novas aberturas nesta categoria.');
 campo('nome','Nome','text',c?.nome||'').maxLength=120;campo('descricao','Descrição','textarea',c?.descricao||'').maxLength=500;
 campo('ativa','Situação','text',String(c?.ativa??true),[['true','Ativa'],['false','Inativa']]);
 acaoExtra=async d=>{d.ativa=d.ativa==='true';await api('/api/categorias'+(c?'/'+c.id:''),d,c?'PUT':'POST');await carregarCatalogo();};$('acao').showModal();
}
$('nova-categoria').onclick=()=>editarCategoria();
async function editarSla(c) {
 const regras=await api(`/api/categorias/${c.id}/sla`);prepararAcao('Configurar SLA',c.nome+' · Prazos em minutos corridos.');
 const tabela=elemento('table'),cabecalho=elemento('thead'),linha=elemento('tr');
 for(const texto of ['Prioridade','Primeira resposta','Resolução']){const th=elemento('th',texto);th.scope='col';linha.append(th);}cabecalho.append(linha);tabela.append(cabecalho);const corpo=elemento('tbody');
 for(const r of regras){const tr=elemento('tr');for(const v of [prioridadeTexto[r.prioridade],r.primeiraRespostaMinutos+' min',r.resolucaoMinutos+' min'])tr.append(elemento('td',String(v)));corpo.append(tr);}tabela.append(corpo);$('acao-campos').append(tabela);
 const prioridade=campo('prioridade','Prioridade a configurar','text',regras[0]?.prioridade||'BAIXA',Object.entries(prioridadeTexto));
 const resposta=campo('primeiraRespostaMinutos','Primeira resposta (minutos)','number');resposta.min=1;resposta.max=525600;
 const resolucao=campo('resolucaoMinutos','Resolução (minutos)','number');resolucao.min=1;resolucao.max=5256000;
 function preencher(){const r=regras.find(r=>r.prioridade===prioridade.value);resposta.value=r?.primeiraRespostaMinutos||60;resolucao.value=r?.resolucaoMinutos||480;}
 prioridade.onchange=preencher;preencher();
 acaoExtra=async d=>{d.primeiraRespostaMinutos=Number(d.primeiraRespostaMinutos);d.resolucaoMinutos=Number(d.resolucaoMinutos);if(d.resolucaoMinutos<d.primeiraRespostaMinutos)throw new Error('O prazo de resolução deve ser igual ou maior que o de primeira resposta.');await api(`/api/categorias/${c.id}/sla`,d,'PUT');await carregarCatalogo();};$('acao').showModal();
}

window.chamadoApp={api,aviso,prepararAcao,verArtigo,mostrarTela,carregarDashboard,renderizar,statusTexto,prioridadeTexto,slaTexto,equipe,
 fotoTecnico:id=>fotosTecnicos.get(Number(id)),
 sessao:()=>usuario?{id:usuario.id,nome:usuario.nome,perfil:usuario.perfil}:null,chamados:()=>[...chamados],
 filtros:()=>{const q=new URLSearchParams();if($('busca').value)q.set('texto',$('busca').value);if($('filtro').value)q.set('status',$('filtro').value);adicionarFiltros(q);return q;},
 filtrarDashboard:async filtros=>{for(const id of ['busca','filtro','filtro-protocolo','filtro-prioridade','filtro-categoria','filtro-tecnico'])$(id).value='';
  if(filtros.status)$('filtro').value=filtros.status;if(filtros.categoriaId)$('filtro-categoria').value=filtros.categoriaId;if(filtros.tecnicoId)$('filtro-tecnico').value=filtros.tecnicoId;
  paginaChamados=0;await mostrarTela('chamados');await carregar();aviso('Fila atual filtrada. O intervalo do dashboard permanece na tela de indicadores.');},
 filtrarStatus:async status=>{await mostrarTela('chamados');$('filtro').value=status;paginaChamados=0;await carregar();},
 mostrarChamado:async c=>{for(const id of ['busca','filtro','filtro-prioridade','filtro-categoria','filtro-tecnico'])$(id).value='';$('filtro-protocolo').value=c.protocolo;paginaChamados=0;await carregar();document.dispatchEvent(new CustomEvent('chamadoti:abrir',{detail:c.id}));}
};
window.dispatchEvent(new Event('chamadoti:ready'));
