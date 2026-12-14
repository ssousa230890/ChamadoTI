export function iniciarTema() {
 let tema='light';try{tema=localStorage.getItem('chamadoti.theme')||'light';}catch{}
 if(!['light','dark'].includes(tema))tema='light';
 function aplicar(valor){document.documentElement.dataset.theme=valor;document.querySelector('#theme-toggle').setAttribute('aria-label',valor==='dark'?'Ativar tema claro':'Ativar tema escuro');}
 aplicar(tema);
 document.querySelector('#theme-toggle').addEventListener('click',()=>{tema=document.documentElement.dataset.theme==='dark'?'light':'dark';aplicar(tema);try{localStorage.setItem('chamadoti.theme',tema);}catch{}document.dispatchEvent(new Event('tema-alterado'));});
}
