'use strict';
const $ = id => document.getElementById(id);
const statusTexto={ABERTO:'Aberto',EM_TRIAGEM:'Em triagem',AGUARDANDO_USUARIO:'Aguardando usuário',FECHADO:'Fechado',EM_ATENDIMENTO:'Em atendimento',RESOLVIDO:'Resolvido',CANCELADO:'Cancelado'};
const prioridadeTexto={BAIXA:'Baixa',MEDIA:'Média',ALTA:'Alta',CRITICA:'Crítica'};
let token=null,usuario=null,chamados=[],selecionado,operacao,paginaUsuarios=0,paginaChamados=0,versaoLista=0,versaoAcao=0;
const fotosTecnicos=new Map();let fotoEdicao;
function campoFoto(destino,perfil,fotoInicial=null){
 const box=elemento('section',undefined,'photo-editor'),titulo=elemento('span','Foto do técnico','photo-label'),preview=elemento('img'),entrada=elemento('input'),label=elemento('label','Selecionar foto'),remover=elemento('button','Remover foto','secondary'),nota=elemento('p','JPG ou PNG, até 1 MB. O recorte será quadrado.','meta'),erro=elemento('p',undefined,'photo-error');
 entrada.type='file';entrada.accept='image/jpeg,image/png';entrada.name='fotoArquivo';remover.type='button';preview.alt='Pré-visualização da foto do técnico';erro.setAttribute('role','alert');label.append(entrada);box.append(titulo,preview,label,nota,remover,erro);destino.append(box);
 const submit=destino.querySelector(':scope > button[type=submit]');if(submit)submit.before(box);
 let valor=null,pendente=Promise.resolve(),versao=0;
 function exibir(foto){preview.hidden=!foto;remover.hidden=!foto;if(foto)preview.src=foto;else preview.removeAttribute('src');}
 function atualizar(){box.hidden=perfil.value!=='TECNICO';entrada.disabled=box.hidden;}
 function limpar(){versao++;valor=null;entrada.value='';erro.textContent='';exibir(null);queueMicrotask(atualizar);}
 exibir(fotoInicial);atualizar();perfil.addEventListener('change',atualizar);
 entrada.onchange=()=>{const arquivo=entrada.files[0],v=++versao;erro.textContent='';if(!arquivo)return;
  pendente=(async()=>{try{if(!['image/jpeg','image/png'].includes(arquivo.type)||arquivo.size>1024*1024)throw new Error('Selecione uma foto JPG ou PNG de até 1 MB.');
   const foto=await new Promise((resolve,reject)=>{const r=new FileReader();r.onload=()=>resolve(r.result);r.onerror=()=>reject(new Error('Não foi possível ler a foto.'));r.readAsDataURL(arquivo);});
   if(v===versao){valor=foto;exibir(foto);}
  }catch(e){if(v===versao){erro.textContent=e.message;entrada.value='';remover.hidden=false;}}})();
 };
 remover.onclick=()=>{versao++;valor='';entrada.value='';erro.textContent='';exibir(null);};
 destino.closest('form')?.addEventListener('reset',limpar,{once:destino.id==='acao-campos'});
 return {ler:async()=>{if(perfil.value!=='TECNICO')return null;await pendente;if(erro.textContent)throw new Error(erro.textContent);return valor;}};
}
const equipe=()=>usuario&&['TECNICO','ADMIN'].includes(usuario.perfil);
function elemento(tag,texto,classe){const e=document.createElement(tag);if(texto!==undefined)e.textContent=texto;if(classe)e.className=classe;return e;}
function aviso(texto,erro=false){if(!usuario){$('login-erro').textContent=texto;$('login-erro').hidden=false;return;}$('aviso').textContent=texto;$('aviso').className=erro?'erro':'';$('aviso').hidden=true;document.dispatchEvent(new CustomEvent('chamadoti:aviso',{detail:{texto,erro}}));}
function limparSessao(){token=null;usuario=null;chamados=[];versaoLista++;clearTimeout(buscaTimer);$('aplicacao').hidden=true;$('login-panel').hidden=false;$('usuarios-painel').hidden=true;$('sair').hidden=true;$('senha-conta').hidden=true;$('identidade').textContent='Ambiente local';$('chamados').replaceChildren();$('usuarios-lista').replaceChildren();$('acao').close();$('form-acao').reset();$('abertura').reset();$('usuario-form').reset();$('busca').value='';$('filtro').value='';for(const id of ['total','abertos','atendimento','resolvidos'])$(id).textContent='—';limparModulos();$('acao-campos').replaceChildren();$('acao-titulo').textContent='';$('acao-descricao').textContent='';selecionado=undefined;operacao=undefined;document.dispatchEvent(new Event('chamadoti:sessao'));}
async function api(url,dados,metodo){
 const tokenUsado=token;const headers={};if(token)headers.Authorization=`Bearer ${token}`;
 if(dados!==undefined)headers['Content-Type']='application/json';
 const r=await fetch(url,{method:metodo||(dados===undefined?'GET':'POST'),headers,body:dados===undefined?undefined:JSON.stringify(dados),cache:'no-store'});
 if(tokenUsado!==token&&url!=='/api/auth/login')throw new Error('Sessão alterada.');
 if(!r.ok){let p;try{p=await r.json();}catch{}if(tokenUsado!==token&&url!=='/api/auth/login')throw new Error('Sessão alterada.');if(r.status===401&&url!=='/api/auth/login'){limparSessao();aviso('Sua sessão expirou ou foi revogada. Entre novamente.',true);}throw new Error(p?.detail||'Não foi possível concluir a operação.');}
 const resultado=r.status===204?null:r.headers.get('content-type')?.includes('text/csv')?await r.blob():await r.json();if(tokenUsado!==token&&url!=='/api/auth/login')throw new Error('Sessão alterada.');
 if(url.startsWith('/api/usuarios'))for(const u of (Array.isArray(resultado)?resultado:resultado?.content||[resultado]))if(u?.id&&u.perfil)fotosTecnicos.set(u.id,u.foto||null);
 return resultado;
}
function preencherIdentidade(){const f=$('abertura');f.elements.nome.value=usuario.nome;f.elements.email.value=usuario.email;}
$('login-form').onsubmit=async e=>{e.preventDefault();const f=e.currentTarget,b=f.querySelector('button');b.disabled=true;$('login-erro').hidden=true;
 try{const r=await api('/api/auth/login',Object.fromEntries(new FormData(f)));token=r.accessToken;usuario=r.usuario;f.reset();$('login-panel').hidden=true;$('aplicacao').hidden=false;$('sair').hidden=false;$('senha-conta').hidden=false;$('identidade').textContent=`${usuario.nome} · ${usuario.perfil}`;$('usuarios-painel').hidden=usuario.perfil!=='ADMIN';$('aviso').hidden=true;preencherIdentidade();await iniciarModulos();paginaChamados=0;document.dispatchEvent(new Event('chamadoti:sessao'));await carregar();}
 catch(e){aviso(e.message||'Falha de conexão.',true);}finally{b.disabled=false;}
};
$('sair').onclick=async()=>{let mensagem='Sessão encerrada.';try{await api('/api/auth/logout',{});}catch{mensagem='Sessão local encerrada. Não foi possível confirmar a revogação no servidor.';}finally{limparSessao();aviso(mensagem);}};
async function carregar(){
 sincronizarCardsStatus();
 const versao=++versaoLista;$('atualizar').disabled=true;document.dispatchEvent(new CustomEvent('chamadoti:carregando',{detail:'operacao'}));
 try{const q=new URLSearchParams({page:String(paginaChamados),size:'20'});if($('busca').value.trim())q.set('texto',$('busca').value.trim());if($('filtro').value)q.set('status',$('filtro').value);
 adicionarFiltros(q);
 const [p,...resumos]=await Promise.all([api('/api/chamados?'+q),...['','ABERTO','EM_ATENDIMENTO','RESOLVIDO'].map(status=>api('/api/chamados?size=1'+(status?'&status='+status:'')))]);
 if(versao!==versaoLista)return;
 chamados=p.content;$('chamados-pagina').textContent=`P\u00e1gina ${p.number+1} de ${Math.max(1,p.totalPages)}`;$('chamados-anterior').disabled=p.first;$('chamados-proximo').disabled=p.last;
 ['total','abertos','atendimento','resolvidos'].forEach((id,i)=>$(id).textContent=resumos[i].totalElements);renderizar();
 }finally{if(versao===versaoLista)$('atualizar').disabled=false;}
}
async function carregarCategorias(){const categorias=await api('/api/categorias');const select=$('abertura').elements.categoriaId;select.replaceChildren();for(const c of categorias.filter(c=>c.ativa)){const o=elemento('option',c.nome);o.value=String(c.id);select.append(o);}$('prioridade-abertura').hidden=!equipe();}
function renderizar(){
 sincronizarCardsStatus();
 const lista=[...chamados].sort((a,b)=>b.id-a.id);
 $('chamados').replaceChildren();if(!lista.length)$('chamados').append(elemento('p','Nenhum chamado encontrado. Ajuste os filtros ou abra uma nova solicitação.','empty'));
 for(const c of lista){const card=elemento('article',undefined,'ticket'),top=elemento('div',undefined,'ticket-top');top.append(elemento('span',`${c.protocolo} · ${prioridadeTexto[c.prioridade]}`,'id'),elemento('span',statusTexto[c.status],`badge ${c.status}`));
 card.append(top,elemento('h3',c.titulo),elemento('p',c.descricao,'description'),elemento('p',`${c.solicitante.nome} · ${c.solicitante.email}`),elemento('p',`Aberto em ${new Date(c.abertura).toLocaleString('pt-BR')}`));
 if(c.tecnico)card.append(elemento('p',`Técnico: ${c.tecnico.nome} · ${c.tecnico.especialidade}`));if(c.artigoSolucaoId){const link=elemento('button','Ler artigo da solução','secondary');link.onclick=()=>verArtigo(c.artigoSolucaoId).catch(e=>aviso(e.message,true));card.append(link);}if(c.resolucao)card.append(elemento('p',`Resolução: ${c.resolucao}`));
 const a=elemento('div',undefined,'actions');function botao(texto,op,classe){const b=elemento('button',texto,classe);b.type='button';b.onclick=()=>abrirAcao(c,op).catch(e=>aviso(e.message,true));a.append(b);}
 if(equipe()&&!['FECHADO','CANCELADO','RESOLVIDO'].includes(c.status))botao('Reclassificar prioridade','prioridade','secondary');
 if(equipe()&&c.status==='ABERTO')botao('Iniciar triagem','triagem','secondary');
 if(equipe()&&c.status==='EM_TRIAGEM')botao(usuario.perfil==='TECNICO'?'Assumir chamado':'Atribuir técnico','tecnico','secondary');
 if(equipe()&&c.status==='EM_ATENDIMENTO')botao('Resolver chamado','resolver','secondary');
 if(['ABERTO','EM_TRIAGEM','EM_ATENDIMENTO','AGUARDANDO_USUARIO'].includes(c.status))botao('Cancelar','cancelar','danger');if(equipe()&&c.status==='EM_ATENDIMENTO')botao('Aguardar usuário','aguardar','secondary');if(equipe()&&c.status==='AGUARDANDO_USUARIO')botao('Retomar','retomar','secondary');if(c.status==='RESOLVIDO'&&(usuario.perfil==='ADMIN'||c.solicitante.id===usuario.id))botao('Confirmar fechamento','fechar','secondary');if(!['FECHADO','CANCELADO'].includes(c.status))botao('Comentar','comentario','secondary');botao('Histórico','historico','secondary');const estados=[c.slaPrimeiraResposta.situacao,c.slaResolucao.situacao];const slaClasse=estados.includes('VIOLADO')?'VIOLADO':estados.includes('PROXIMO_VENCER')?'PROXIMO_VENCER':'NO_PRAZO';card.append(elemento('p',`${c.categoria.nome} · ${tipoTexto[c.tipo]} · Impacto ${nivelTexto[c.impacto]} / urgência ${nivelTexto[c.urgencia]}`));card.append(elemento('p',c.slaAplicavel?`SLA resposta: ${slaTexto[c.slaPrimeiraResposta.situacao]} · SLA resolução: ${slaTexto[c.slaResolucao.situacao]}`:'SLA não aplicável (cancelado ou legado sem datas).','sla '+(c.slaAplicavel?slaClasse:'NA')));adicionarPrazos(card,c);card.append(a);$('chamados').append(card);}
 document.dispatchEvent(new Event('chamadoti:lista'));
}
function prepararAcao(titulo,descricao){versaoAcao++;acaoExtra=null;$('acao-titulo').textContent=titulo;$('acao-descricao').textContent=descricao;$('acao-campos').replaceChildren();$('acao-erro').hidden=true;$('confirmar').textContent='Salvar';$('confirmar').hidden=false;}
function campo(nome,titulo,tipo='text',valor='',opcoes){const l=elemento('label',titulo),i=elemento(opcoes?'select':tipo==='textarea'?'textarea':'input');i.name=nome;i.required=true;
 if(opcoes){for(const[v,t]of opcoes){const o=elemento('option',t);o.value=v;i.append(o);}}else if(tipo!=='textarea'){i.type=tipo;i.maxLength=tipo==='password'?72:160;if(tipo==='password')i.autocomplete='new-password';}else{i.maxLength=10000;}
 i.value=valor;l.append(i);$('acao-campos').append(l);return i;}
async function abrirAcao(c,op){selecionado=c.id;operacao=op;prepararAcao({tecnico:'Atribuir técnico',resolver:'Resolver chamado',cancelar:'Cancelar chamado',triagem:'Iniciar triagem',aguardar:'Aguardar usuário',retomar:'Retomar atendimento',fechar:'Confirmar fechamento',comentario:'Nova interação',historico:'Histórico',prioridade:'Reclassificar prioridade'}[op],`Chamado #${c.id} · ${c.titulo}`);
 $('acao').showModal();$('confirmar').disabled=true;const versao=versaoAcao;
 try {
 if(op==='tecnico'&&usuario.perfil==='ADMIN'){const tecnicos=await api('/api/usuarios/tecnicos');if(versao!==versaoAcao)return;campo('tecnicoId','Responsável','text','',tecnicos.map(t=>[String(t.id),`${t.nome} · ${t.perfil}`]));}
 if(op==='tecnico'&&usuario.perfil==='TECNICO')$('acao-descricao').textContent=`Assumir o chamado #${c.id} para sua conta?`;
 if(op==='resolver'){campo('resolucao','Resolução','textarea');await selecionarArtigo(c);}
 if(op==='comentario'){campo('conteudo','Texto','textarea');if(equipe())campo('interno','Visibilidade','text','false',[['false','Público'],['true','Nota interna']]);}
 if(op==='historico'){$('confirmar').hidden=true;await carregarHistorico(c.id,0);}
 if(op==='prioridade'){campo('prioridade','Prioridade','text',c.prioridade,Object.entries(prioridadeTexto));campo('justificativa','Justificativa','textarea').maxLength=1000;}
 if(op==='cancelar'){$('acao-descricao').textContent=`Cancelar o chamado #${c.id}? Essa ação encerra a solicitação.`;$('confirmar').textContent='Confirmar cancelamento';}
 }finally{$('confirmar').disabled=false;}
}

$('abertura').onsubmit=async e=>{e.preventDefault();const f=e.currentTarget,b=f.querySelector('button');b.disabled=true;try{const dados=Object.fromEntries(new FormData(f));delete dados.nome;delete dados.email;if(!dados.prioridade||!equipe())delete dados.prioridade;dados.categoriaId=Number(dados.categoriaId);const c=await api('/api/chamados',dados);f.reset();preencherIdentidade();aviso(`Chamado #${c.id} aberto.`);await carregar();}catch(e){aviso(e.message,true);}finally{b.disabled=false;}};
$('form-acao').onsubmit=async e=>{e.preventDefault();$('confirmar').disabled=true;try{
 const d=Object.fromEntries(new FormData(e.currentTarget));
 if(acaoExtra){await acaoExtra(d);$('acao').close();aviso('Alteração salva.');return;}
 if(operacao==='usuario-editar'){delete d.fotoArquivo;d.foto=await fotoEdicao.ler();d.ativo=d.ativo==='true';await api(`/api/usuarios/${selecionado}`,d,'PUT');}
 else if(operacao==='usuario-senha')await api(`/api/usuarios/${selecionado}/senha`,d,'PUT');
 else if(operacao==='minha-senha'){await api('/api/auth/senha',d,'PUT');limparSessao();aviso('Senha alterada. Entre novamente.');return;}
 else if(['triagem','aguardar','retomar','fechar'].includes(operacao))await api(`/api/chamados/${selecionado}/status`,{status:{triagem:'EM_TRIAGEM',aguardar:'AGUARDANDO_USUARIO',retomar:'EM_ATENDIMENTO',fechar:'FECHADO'}[operacao]});
 else if(operacao==='prioridade')await api(`/api/chamados/${selecionado}/prioridade`,d,'PUT');
 else if(operacao==='comentario'){d.interno=d.interno==='true';await api(`/api/chamados/${selecionado}/comentarios`,d);}
 else{if('artigoId' in d){if(d.artigoId)d.artigoId=Number(d.artigoId);else delete d.artigoId;}if(d.tecnicoId)d.tecnicoId=Number(d.tecnicoId);await api(`/api/chamados/${selecionado}/${operacao}`,d);}
 $('acao').close();$('form-acao').reset();aviso('Alteração salva.');if(operacao.startsWith('usuario-')){if(selecionado===usuario.id){limparSessao();aviso('Conta atualizada. Entre novamente.');return;}await carregarUsuarios();}else await carregar();
 }catch(e){$('acao-erro').textContent=e.message||'Falha de conexão.';$('acao-erro').hidden=false;}finally{$('confirmar').disabled=false;}};
$('senha-conta').onclick=()=>{operacao='minha-senha';prepararAcao('Alterar minha senha','A alteração encerra suas sessões. Use ao menos 12 caracteres (máximo de 72 bytes UTF-8).');campo('senhaAtual','Senha atual','password').autocomplete='current-password';campo('novaSenha','Nova senha','password').minLength=12;$('acao').showModal();};
async function carregarUsuarios(){if(usuario?.perfil!=='ADMIN')return;const p=await api(`/api/usuarios?page=${paginaUsuarios}&size=10`);$('usuarios-lista').replaceChildren();
 for(const u of p.content){const row=elemento('div',undefined,'user-row');if(u.foto){const img=elemento('img',undefined,'user-photo');img.src=u.foto;img.alt='Foto de '+u.nome;row.append(img);}row.append(elemento('strong',u.nome),elemento('span',`${u.email} · ${u.perfil} · ${u.ativo?'Ativo':'Inativo'}`));const a=elemento('div',undefined,'actions');
 const editar=elemento('button','Editar','secondary');editar.onclick=()=>{selecionado=u.id;operacao='usuario-editar';prepararAcao('Editar usuário',u.email);campo('nome','Nome','text',u.nome);campo('perfil','Perfil','text',u.perfil,['SOLICITANTE','TECNICO','ADMIN'].map(x=>[x,x]));const esp=campo('especialidade','Especialidade','text',u.especialidade||'');esp.required=false;campo('ativo','Situação','text',String(u.ativo),[['true','Ativo'],['false','Inativo']]);$('acao').showModal();};
 editar.addEventListener('click',()=>{fotoEdicao=campoFoto($('acao-campos'),$('acao-campos').querySelector('[name=perfil]'),u.foto);});
 const senha=elemento('button','Redefinir senha','secondary');senha.onclick=()=>{selecionado=u.id;operacao='usuario-senha';prepararAcao('Redefinir senha',`Defina uma nova senha para ${u.nome}. As sessões serão revogadas.`);campo('senha','Nova senha','password').minLength=12;$('acao').showModal();};a.append(editar,senha);row.append(a);$('usuarios-lista').append(row);}
 $('usuarios-pagina').textContent=`Página ${p.number+1} de ${Math.max(1,p.totalPages)}`;$('usuarios-anterior').disabled=p.first;$('usuarios-proximo').disabled=p.last;
}
const fotoCadastro=campoFoto($('usuario-form'),$('usuario-form').elements.perfil);
$('usuario-form').onsubmit=async e=>{e.preventDefault();const f=e.currentTarget,b=f.querySelector('button[type=submit]');b.disabled=true;try{const dados=Object.fromEntries(new FormData(f));delete dados.fotoArquivo;dados.foto=await fotoCadastro.ler();await api('/api/usuarios',dados);f.reset();aviso('Usuário cadastrado.');await carregarUsuarios();}catch(e){aviso(e.message,true);}finally{b.disabled=false;}};
$('usuarios-anterior').onclick=()=>{paginaUsuarios=Math.max(0,paginaUsuarios-1);carregarUsuarios().catch(e=>aviso(e.message,true));};$('usuarios-proximo').onclick=()=>{paginaUsuarios++;carregarUsuarios().catch(e=>aviso(e.message,true));};
$('fechar').onclick=()=>{$('acao').close();$('form-acao').reset();};let buscaTimer;$('busca').oninput=()=>{clearTimeout(buscaTimer);buscaTimer=setTimeout(()=>{paginaChamados=0;carregar().catch(e=>aviso(e.message,true));},350);};$('filtro').onchange=()=>{paginaChamados=0;carregar().catch(e=>aviso(e.message,true));};$('atualizar').onclick=()=>carregar().catch(e=>aviso(e.message,true));
$('chamados-anterior').onclick=()=>{paginaChamados=Math.max(0,paginaChamados-1);carregar().catch(e=>aviso(e.message,true));};
$('chamados-proximo').onclick=()=>{paginaChamados++;carregar().catch(e=>aviso(e.message,true));};
async function carregarHistorico(id,pagina){
 const versao=versaoAcao;const p=await api(`/api/chamados/${id}/historico?page=${pagina}&size=10`);if(versao!==versaoAcao)return;$('acao-campos').replaceChildren();
 if(!p.content.length)$('acao-campos').append(elemento('p','Nenhuma intera\u00e7\u00e3o registrada.'));
 for(const h of p.content){const item=elemento('article',undefined,'timeline-item '+(h.visibilidade==='INTERNO'?'interna':''));item.append(elemento('strong',`${h.autor} \u00b7 ${h.visibilidade==='INTERNO'?'Nota interna':'P\u00fablico'}`),elemento('p',`${formatarData(h.criadoEm)} \u00b7 ${h.tipo}`,'meta'),elemento('p',h.conteudo));if(h.valorNovo)item.append(elemento('p',`${h.valorAnterior||'\u2014'} \u2192 ${h.valorNovo}`));$('acao-campos').append(item);}
 const nav=elemento('div',undefined,'actions');paginacao(nav,p,n=>carregarHistorico(id,n));$('acao-campos').append(nav);
}

$('acao').addEventListener('close',()=>{versaoAcao++;});
function sincronizarCardsStatus(){
 for(const card of document.querySelectorAll('[data-status-filter]')){const ativo=card.dataset.statusFilter===$('filtro').value;card.classList.toggle('active',ativo);card.setAttribute('aria-pressed',String(ativo));}
}
for(const card of document.querySelectorAll('[data-status-filter]'))card.addEventListener('click',()=>{
 const status=card.dataset.statusFilter;$('filtro').value=!status||$('filtro').value===status?'':status;
 $('filtro').dispatchEvent(new Event('change',{bubbles:true}));
});
document.addEventListener('chamadoti:sessao',sincronizarCardsStatus);
sincronizarCardsStatus();
