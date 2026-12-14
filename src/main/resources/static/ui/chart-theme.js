/* Lê os tokens em cada atualização; não captura o tema da primeira carga. */
const instancias=new Map();
export function lerTema(){
 const css=getComputedStyle(document.documentElement),cor=nome=>css.getPropertyValue('--'+nome).trim();
 return {cor,fonte:getComputedStyle(document.body).fontFamily,texto:cor('chart-text'),titulo:cor('ink'),grade:cor('line'),superficie:cor('surface')};
}
export function aplicarPadroes(Chart,tema=lerTema()){
 Chart.defaults.font.family=tema.fonte;Chart.defaults.font.size=12;Chart.defaults.color=tema.texto;
 Chart.defaults.responsive=true;Chart.defaults.maintainAspectRatio=false;
 Chart.defaults.interaction.mode='index';Chart.defaults.interaction.intersect=false;
 Object.assign(Chart.defaults.plugins.tooltip,tooltip(tema));
}
export function tooltip(t){return {enabled:true,backgroundColor:t.cor('tooltip-bg'),titleColor:t.cor('tooltip-ink'),bodyColor:t.cor('tooltip-ink'),borderColor:t.cor('chart-tooltip-border'),borderWidth:1,padding:10,cornerRadius:8,boxPadding:6};}
export function base(t){return {
 responsive:true,maintainAspectRatio:false,color:t.texto,
 animation:matchMedia('(prefers-reduced-motion: reduce)').matches?false:{duration:250},
 interaction:{mode:'index',intersect:false},
 plugins:{legend:{labels:{color:t.texto,boxWidth:10,usePointStyle:true,padding:16}},tooltip:tooltip(t)},
 scales:{x:{border:{display:false},grid:{display:false},ticks:{color:t.texto,maxRotation:0}},
 y:{beginAtZero:true,border:{display:false,dash:[4,4]},grid:{color:t.grade,drawTicks:false},ticks:{color:t.texto,precision:0}}}
};}
export function registrar(chart,aplicar){instancias.set(chart,aplicar);}
export function remover(chart){instancias.delete(chart);}
function atualizar(){
 const t=lerTema();if(typeof window.Chart!=='undefined')aplicarPadroes(window.Chart,t);
 for(const [chart,aplicar]of instancias){aplicar(chart,t);chart.update('none');}
}
document.addEventListener('tema-alterado',atualizar);
window.ChamadoTIChartTheme=Object.freeze({read:lerTema,update:atualizar,get activeCount(){return instancias.size;}});
