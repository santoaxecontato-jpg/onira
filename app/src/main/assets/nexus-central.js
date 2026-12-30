/* Speed and abilities: measured numbers only, inside the settings screen. */
(()=>{
'use strict';
const NX=window.NX,UI=window.NXui,$=id=>document.getElementById(id);if(!NX||!UI)return;const {esc}=UI;
const anchor=$('aiList')?.closest('.set');if(!anchor)return;
const mk=(html)=>{const d=document.createElement('div');d.className='set';d.innerHTML=html;return d};
const cap=mk('<h3>O que as inteligências sabem fazer</h3><p>Além de conversar. Peça com suas palavras; o NEXUS escolhe o serviço certo.</p><div id="capList"></div>');
const lat=mk('<h3>Velocidade das respostas</h3><p>Medido neste tablet, nas últimas 60 respostas. “Metade” é o tempo típico; “pior caso” é o que 95 de cada 100 respostas não passam.</p><div id="latList"></div><div class="mission-actions"><button class="btn primary" id="latBench">Comparar inteligências</button><button class="btn" id="latClear">Zerar medidas</button></div><div id="benchList" style="margin-top:10px"></div>');
anchor.after(cap,lat);
const s=ms=>ms>=950?(ms/1000).toFixed(1).replace('.',',')+' s':ms+' ms';
const NAMES={voz:'Entender a sua fala',primeira:'Até a primeira palavra da resposta',fala:'Da primeira palavra até começar a falar',total:'Da sua última palavra até o NEXUS falar',decisao:'Escolher a ferramenta',ferramentas:'Executar a ferramenta',resposta:'Escrever o resto da resposta'};
let sig='';
window.NXcentral=v=>{
 if(!v)return;const now=JSON.stringify([v.caps,v.lat,v.paid_ok,(v.providers||[]).map(p=>[p.p50,p.p95,p.n,p.used,p.bench,p.on])]);if(now===sig)return;sig=now;
 $('capList').innerHTML=(v.caps||[]).map(c=>`<div class="set-row ${c.ready?'ok':''}"><div><b>${esc(c.name)}</b><small>${esc(c.provider)} · ${esc(c.model)}. ${esc(c.limit)}. ${esc(c.terms)}${c.last?'<br>Último uso: '+esc(c.last):''}${c.ready?'':'<br>Falta conectar '+esc(c.provider)+' acima.'}</small></div></div>`).join('')+
  `<div class="set-row"><div><b>Permitir serviços pagos</b><small>Desligado, o NEXUS nunca chama a DeepSeek, que cobra por uso.</small></div><button class="btn" id="paidBtn">${v.paid_ok?'Desligar':'Permitir'}</button></div>`;
 $('paidBtn').onclick=()=>NX.nativeSend('ai_paid',{on:!v.paid_ok});
 const L=v.lat||{},rows=Object.keys(NAMES).filter(k=>L[k]?.n);
 $('latList').innerHTML=rows.length?`<table class="nx-tab"><thead><tr><th>Etapa</th><th>Metade</th><th>Pior caso</th><th>Medições</th></tr></thead><tbody>${rows.map(k=>`<tr><td>${NAMES[k]}</td><td>${s(L[k].p50)}</td><td>${s(L[k].p95)}</td><td>${L[k].n}</td></tr>`).join('')}</tbody></table>`:'<p class="nx-src">As medidas aparecem depois das primeiras conversas.</p>';
 const P=(v.providers||[]).filter(p=>p.ready&&p.id!=='pc');
 $('benchList').innerHTML=P.length?`<table class="nx-tab"><thead><tr><th>Inteligência</th><th>1ª palavra</th><th>Pior caso</th><th>Acertos no teste</th><th>Pedidos hoje</th></tr></thead><tbody>${P.map(p=>{const b=p.bench||{};return `<tr><td>${esc(p.name)}${b.model?'<br><small>'+esc(b.model)+'</small>':''}</td><td>${p.n?s(p.p50):b.first?.n?s(b.first.p50):'—'}</td><td>${p.n?s(p.p95):b.first?.n?s(b.first.p95):'—'}</td><td>${b.of?b.right+' de '+b.of+(b.error?' · '+esc(b.error):''):'—'}</td><td>${p.used||0}</td></tr>`}).join('')}</tbody></table><p class="nx-src">O teste faz três pedidos curtos a cada uma: escolher uma ferramenta, uma conta e uma frase em português. Usa 3 pedidos do limite grátis de cada serviço.</p>`:'';
};
$('latBench').onclick=()=>{NX.toast('Medindo cada inteligência…');NX.nativeSend('ai_bench')};$('latClear').onclick=()=>NX.nativeSend('lat_clear');
window.NXlast=v=>{if(NX.view==='settings')NX.nativeSend('ai_list')};
NX.nativeSend('media_list');
})();
