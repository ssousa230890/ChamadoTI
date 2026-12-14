import {lerTema,aplicarPadroes,base,registrar,remover} from './chart-theme.js';

const ids=['chart-evolucao','chart-status','chart-categoria','chart-prioridade'];
const instancias=new Map(),vazio='Sem dados suficientes para exibir o gráfico no período selecionado';
let carregamento,ultimo;
async function biblioteca(){
 if(typeof window.Chart!=='undefined')return window.Chart;
 if(!carregamento)carregamento=new Promise(resolve=>{
  let local=false,encerrado=false,escolhida=null,timerLocal;
  const finalizar=()=>{if(encerrado){if(escolhida)window.Chart=escolhida;return;}encerrado=true;escolhida=window.Chart||null;clearTimeout(timer);clearTimeout(timerLocal);resolve(escolhida);};
  const fallback=()=>{if(local)return;if(typeof window.Chart!=='undefined'){finalizar();return;}local=true;const s=document.createElement('script');s.src='/vendor/chart.umd.js';s.onload=finalizar;s.onerror=finalizar;document.head.append(s);timerLocal=setTimeout(finalizar,10000);};
  const s=document.createElement('script');s.src='https://cdn.jsdelivr.net/npm/chart.js@4.4.8/dist/chart.umd.js';s.crossOrigin='anonymous';s.integrity='sha384-sitkSLEO56SJYRloHWybrHos3JVvByQSlOZYJ1HiExytjxUlVOernDbpQcOgwtW8';s.onload=finalizar;s.onerror=fallback;
  const timer=setTimeout(fallback,2500);document.head.append(s);
 });
 const Chart=await carregamento;if(!Chart)carregamento=null;return Chart;
}
function estado(id,tipo,mensagem=''){
 const canvas=document.getElementById(id);if(!canvas)return;
 const box=canvas.parentElement;let feedback=box.querySelector('.chart-feedback');
 if(!feedback){feedback=document.createElement('div');box.append(feedback);}
 feedback.className='chart-feedback'+(tipo==='loading'?' skeleton':'');feedback.setAttribute('role',tipo==='error'?'alert':'status');feedback.textContent=mensagem;
 feedback.hidden=tipo==='ready'||tipo==='idle';canvas.hidden=tipo!=='ready';box.setAttribute('aria-busy',String(tipo==='loading'));
}
function destruir(){for(const chart of instancias.values()){remover(chart);chart.destroy();}instancias.clear();}
export function limparGraficos(){ultimo=null;destruir();for(const id of ids)estado(id,'idle');}
export function carregarGraficos(){limparGraficos();for(const id of ids)estado(id,'loading','Carregando gráfico…');}
export function falharGraficos(){limparGraficos();for(const id of ids)estado(id,'error','Não foi possível carregar o gráfico. Atualize para tentar novamente.');}
const temValores=datasets=>datasets.some(s=>s.data.some(n=>Number(n)>0));
const porcentagem=(parte,total)=>total?((parte/total)*100).toLocaleString('pt-BR',{minimumFractionDigits:1,maximumFractionDigits:1})+'%':'Sem amostra';
function gradiente(inicio,fim){return ({chart})=>{if(!chart.chartArea)return inicio;const g=chart.ctx.createLinearGradient(0,chart.chartArea.top,0,chart.chartArea.bottom);g.addColorStop(0,inicio);g.addColorStop(1,fim);return g;};}

export async function desenharGraficos(dados,app){
 const pedido={dados,app};ultimo=pedido;const Chart=await biblioteca();if(ultimo!==pedido)return;
 destruir();if(Chart)aplicarPadroes(Chart);
 document.getElementById('chart-estado').textContent=Chart?'Passe o ponteiro ou toque para consultar valores. Clique em status ou categoria para abrir a fila atual.':'Gráficos indisponíveis. Consulte os mesmos dados nas tabelas abaixo.';
 const acao=fn=>Promise.resolve().then(fn).catch(e=>app.aviso(e.message,true));
 function criar(id,type,preparar,plugins=[]){
  const config=preparar(lerTema());
  if(!temValores(config.data.datasets)){estado(id,'empty',vazio);return;}
  if(!Chart){estado(id,'error','Gráfico indisponível. Consulte os dados na tabela abaixo.');return;}
  const canvas=document.getElementById(id);if(!canvas)return;
  const anterior=Chart.getChart(canvas);if(anterior){remover(anterior);anterior.destroy();}
  estado(id,'ready');let chart;try{chart=new Chart(canvas,{type,...config,plugins});}catch(e){Chart.getChart(canvas)?.destroy();throw e;}instancias.set(id,chart);
  registrar(chart,(c,t)=>{const novo=preparar(t);c.options=novo.options;novo.data.datasets.forEach((s,i)=>Object.assign(c.data.datasets[i],s));});
 }
 const serie=(app.serie==='mes'?dados.evolucaoMensal:dados.evolucaoDiaria)||[];
 criar('chart-evolucao','line',t=>{
  const b=base(t),linha={tension:.35,borderWidth:2.5,pointRadius:0,pointHoverRadius:5,pointHitRadius:12,pointHoverBorderWidth:2,pointHoverBackgroundColor:t.cor('chart-point-hover')};
  return {data:{labels:serie.map(p=>p.rotulo),datasets:[
   {...linha,label:'Chamados abertos',data:serie.map(p=>p.abertos),borderColor:t.cor('chart-open'),pointHoverBorderColor:t.cor('chart-open'),backgroundColor:gradiente(t.cor('chart-open-fill-top'),t.cor('chart-open-fill-bottom')),fill:true},
   {...linha,label:'Chamados resolvidos',data:serie.map(p=>p.resolvidos),borderColor:t.cor('chart-resolved'),pointHoverBorderColor:t.cor('chart-resolved'),backgroundColor:gradiente(t.cor('chart-resolved-fill-top'),t.cor('chart-resolved-fill-bottom')),fill:true}
  ]},options:{...b,plugins:{...b.plugins,tooltip:{...b.plugins.tooltip,callbacks:{afterBody:itens=>{if(app.serie!=='mes'||!itens.length)return '';const m=serie[itens[0].dataIndex];return m.slaPercentual==null?'SLA mensal: sem amostra':`SLA de resolução: ${porcentagem(m.slaCumpridos,m.slaAvaliados)} (${m.slaCumpridos}/${m.slaAvaliados})`;}}}}}};
 });
 const status=Object.keys(dados.porStatus||{}),tokens={ABERTO:'open',EM_TRIAGEM:'triage',EM_ATENDIMENTO:'progress',AGUARDANDO_USUARIO:'waiting',RESOLVIDO:'resolved',FECHADO:'closed',CANCELADO:'canceled'};
 const centro={id:'totalCentro',afterDraw:chart=>{const {chartArea,ctx}=chart;if(!chartArea)return;const t=lerTema(),x=(chartArea.left+chartArea.right)/2,y=(chartArea.top+chartArea.bottom)/2;ctx.save();ctx.textAlign='center';ctx.textBaseline='middle';ctx.fillStyle=t.titulo;ctx.font=`700 30px ${t.fonte}`;ctx.fillText(String(dados.kpis.total),x,y-8);ctx.fillStyle=t.texto;ctx.font=`12px ${t.fonte}`;ctx.fillText('Total',x,y+19);ctx.restore();}};
 criar('chart-status','doughnut',t=>{const b=base(t);return {data:{labels:status.map(s=>app.statusTexto[s]),datasets:[{data:status.map(s=>dados.porStatus[s]),backgroundColor:status.map(s=>t.cor('chart-status-'+tokens[s])),borderColor:t.superficie,borderWidth:2,hoverOffset:6}]},options:{...b,scales:{},cutout:'72%',interaction:{mode:'nearest',intersect:true},plugins:{...b.plugins,legend:{position:'bottom',labels:{color:t.texto,boxWidth:9,padding:13,usePointStyle:true}},tooltip:{...b.plugins.tooltip,callbacks:{label:c=>`${c.label}: ${porcentagem(c.raw,dados.kpis.total)} (${c.raw} chamados)`}}},onClick:(_,itens)=>{if(itens.length)acao(()=>app.filtrarStatus(status[itens[0].index]));}}};},[centro]);
 const categorias=dados.categorias||[];
 // Cores scriptable evitam o cache compartilhado dos elementos de barra na troca de tema.
 criar('chart-categoria','bar',t=>{const b=base(t);return {data:{labels:categorias.map(c=>c.nome),datasets:[{label:'Chamados',data:categorias.map(c=>c.total),backgroundColor:()=>t.cor('chart-open'),borderRadius:6,borderSkipped:false,barThickness:18}]},options:{...b,indexAxis:'y',interaction:{mode:'nearest',intersect:false},scales:{x:{...b.scales.x,beginAtZero:true,ticks:{color:t.texto,precision:0}},y:{...b.scales.y,ticks:{color:t.texto}}},plugins:{legend:{display:false},tooltip:{...b.plugins.tooltip,callbacks:{label:c=>`${porcentagem(c.raw,dados.kpis.total)} (${c.raw} chamados)`,afterLabel:c=>`${categorias[c.dataIndex].abertos} em aberto`}}},onClick:(_,itens)=>{if(itens.length)acao(()=>app.filtrarCategoria(categorias[itens[0].index].id));}}};});
 const prioridades=['CRITICA','ALTA','MEDIA','BAIXA'].map(p=>(dados.slaPorPrioridade||[]).find(s=>s.prioridade===p)).filter(Boolean);
 criar('chart-prioridade','bar',t=>{const b=base(t),barra={borderRadius:{topLeft:4,topRight:4,bottomLeft:0,bottomRight:0},maxBarThickness:28};return {data:{labels:prioridades.map(s=>app.prioridadeTexto[s.prioridade]),datasets:[
  {...barra,label:'Dentro do prazo',data:prioridades.map(s=>s.noPrazo),backgroundColor:()=>t.cor('chart-resolved')},
  {...barra,label:'Em risco',data:prioridades.map(s=>s.proximosVencimento||0),backgroundColor:()=>t.cor('chart-risk')},
  {...barra,label:'Pendentes sem risco',data:prioridades.map(s=>Math.max(0,s.pendentes-(s.proximosVencimento||0))),backgroundColor:()=>t.cor('chart-status-triage')},
  {...barra,label:'SLA violado',data:prioridades.map(s=>s.violados),backgroundColor:()=>t.cor('chart-danger')}
 ]},options:{...b,plugins:{...b.plugins,tooltip:{...b.plugins.tooltip,callbacks:{label:c=>{const s=prioridades[c.dataIndex];return c.datasetIndex===1||c.datasetIndex===2?`${c.dataset.label}: ${c.raw} metas (fora do percentual)`:`${c.dataset.label}: ${porcentagem(c.raw,s.avaliados)} (${c.raw} metas avaliadas)`;},afterBody:itens=>{if(!itens.length)return '';const s=prioridades[itens[0].dataIndex];return [`${s.pendentes} metas pendentes, incluindo ${s.proximosVencimento||0} em risco.`,`Resposta + resolução; pendentes fora do denominador, como no KPI global.`];}}}}}};});
}
