/* OFOM player: videos and sound of the tablet and https links, over the whole screen. Plyr draws the controls and hls.js reads .m3u8 streams
   (unchanged copies in vendor/, see docs/onira/TERCEIROS.md). Both are loaded on the first use; closed, nothing here runs. */
(function(){'use strict';
const NX=window.NX,UI=window.NXui;if(!NX||!UI)return;
const PLYR='vendor/plyr-3.8.5/',HLS='vendor/hls.js-1.7.4/hls.min.js',KEEP='nx-video-pos',calm=matchMedia('(prefers-reduced-motion: reduce)');
const KINDS={video:'mp4 m4v webm 3gp ogv mov mkv',audio:'mp3 m4a aac ogg oga opus wav flac',hls:'m3u8',dash:'mpd'};
const ext=n=>(String(n||'').split(/[?#]/)[0].match(/\.([a-z0-9]{2,5})$/i)||[,''])[1].toLowerCase();
const kind=n=>{const e=ext(n);for(const k in KINDS)if(KINDS[k].split(' ').includes(e))return k;return'no'};

const css=document.createElement('style');css.textContent=`
#nxVideo{position:fixed;inset:0;z-index:75;display:flex;flex-direction:column;background:#05080d;color:var(--mineral,#F4F5F2);font-family:Inter,sans-serif;animation:nxv-in .22s ease-out}
@keyframes nxv-in{from{opacity:0;transform:scale(.98)}}
#nxVideo header{display:flex;align-items:center;gap:10px;padding:10px 14px;background:var(--graphite,#151D2A);border-bottom:1px solid var(--outline,#354256)}
#nxVideo h2{flex:1;min-width:0;margin:0;font:700 17px Manrope,Inter,sans-serif;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
#nxVideo .nxv-b{min-height:48px;min-width:48px;padding:0 16px;border:1px solid var(--outline,#354256);border-radius:12px;background:var(--raised,#202B3B);color:inherit;font-size:15px}
#nxVideo .nxv-b.primary{background:var(--ember,#FF6B57);border-color:var(--ember,#FF6B57);color:#0B1018;font-weight:700}
#nxVideo button:focus-visible,#nxVideo input:focus-visible{outline:2px solid var(--info,#8CC4FF);outline-offset:2px}
#nxVideo .nxv-stage{flex:1;min-height:0;display:flex;align-items:center;justify-content:center;background:#000}
#nxVideo .plyr{width:100%;height:100%;--plyr-color-main:#FF6B57;--plyr-video-background:#000;--plyr-control-icon-size:22px;--plyr-control-spacing:12px;--plyr-font-family:Inter,sans-serif;--plyr-menu-background:#202B3B;--plyr-menu-color:#F4F5F2;--plyr-menu-arrow-color:#AAB7C8;--plyr-focus-visible-color:#8CC4FF;--plyr-audio-controls-background:#151D2A;--plyr-audio-control-color:#F4F5F2;--plyr-font-size-menu:15px;--plyr-font-size-time:14px}
#nxVideo .plyr--audio{height:auto;max-width:900px}
#nxVideo .plyr__video-wrapper,#nxVideo video{width:100%;height:100%;object-fit:contain}
#nxVideo .nxv-stage>video{max-width:100%;max-height:100%}
#nxVideo .plyr__controls .plyr__control,#nxVideo .plyr__menu__container .plyr__control{min-width:48px;min-height:48px;justify-content:center}
#nxVideo .plyr__menu__container .plyr__control{justify-content:flex-start}
#nxVideo .plyr__progress input[type=range],#nxVideo .plyr__volume input[type=range]{height:44px}
#nxVideo .plyr--loading .plyr__progress__buffer{animation:none}
#nxVideo .nxv-msg{max-width:560px;padding:26px;text-align:center;line-height:1.5;font-size:17px}#nxVideo .nxv-msg p{margin:0 0 18px}#nxVideo .nxv-msg .nxv-b{margin:4px}
#nxVideo .nxv-note{display:flex;align-items:center;justify-content:center;gap:12px;padding:8px 14px;background:var(--graphite,#151D2A);font-size:14px}#nxVideo .nxv-note[hidden]{display:none}
#nxVideo.cheia header{display:none}#nxVideo .nxv-out{display:none}
#nxVideo.cheia .nxv-out{display:block;position:absolute;top:10px;right:10px;z-index:9;background:#151d2ab3}
body.nxv-open #nxScene,body.nxv-open #vit,body.nxv-open #nxCards{visibility:hidden}
@media(prefers-reduced-motion:reduce){#nxVideo,#nxVideo *{animation:none!important;transition:none!important}}
`;document.head.append(css);

/* libraries: once, on the first video */
const loading={};
function script(src){return loading[src]||=new Promise((ok,no)=>{const s=document.createElement('script');s.src=src;s.onload=ok;s.onerror=()=>{delete loading[src];s.remove();no(Error(src))};document.head.append(s)})}
function plyr(){if(!document.getElementById('nxvCss')){const l=document.createElement('link');l.id='nxvCss';l.rel='stylesheet';l.href=PLYR+'plyr.css';document.head.prepend(l)}
 return Promise.all([script(PLYR+'plyr.min.js'),script(PLYR+'plyr-icones.js')]).then(()=>{if(!document.getElementById('nxvIcons')){const d=document.createElement('div');d.id='nxvIcons';d.hidden=true;const svg=new DOMParser().parseFromString(window.ONIRA_PLYR_ICONS,'image/svg+xml').documentElement;d.append(document.importNode(svg,true));document.body.append(d)}})}

/* where each video stopped: a short code of its name, the second and the day. Fifty at most; no names or addresses are stored */
const code=s=>{let h=5381;for(let i=0;i<s.length;i++)h=(h*33^s.charCodeAt(i))>>>0;return h.toString(36)};
const read=()=>{try{return JSON.parse(localStorage.getItem(KEEP))||{}}catch(_){return{}}};
function keep(c){const m=c.media,d=m&&m.duration;if(!m||!c.ready||!isFinite(d)||d<=0)return;const all=read(),t=m.currentTime;
 if(t<5||t>d*.95)delete all[c.key];else all[c.key]=[Math.floor(t),Date.now()];
 const ks=Object.keys(all).sort((a,b)=>all[b][1]-all[a][1]);for(const k of ks.slice(50))delete all[k];
 try{localStorage.setItem(KEEP,JSON.stringify(all))}catch(_){}}
const clock=s=>{const h=s/3600|0,m=(s/60|0)%60,x=String(s%60|0).padStart(2,'0');return h?h+':'+String(m).padStart(2,'0')+':'+x:m+':'+x};

let cur=null;
const button=(label,fn,cls,aria)=>{const b=document.createElement('button');b.type='button';b.className='nxv-b'+(cls?' '+cls:'');b.textContent=label;b.onclick=fn;if(aria)b.setAttribute('aria-label',aria);return b};
const out=c=>()=>{c.media&&c.media.pause();if(!NX.nativeSend('video_fora',c.item.id?{id:c.item.id}:{url:c.item.url}))NX.toast('Abra a OFOM no tablet para usar outro aplicativo.')};
/* the message takes the place of the video; the way out to another app comes with it */
function fail(c,text){if(cur!==c||c.failed)return;c.failed=true;c.ready=false;stop(c);const d=document.createElement('div');d.className='nxv-msg';d.setAttribute('role','alert');const p=document.createElement('p');p.textContent=text;
 const o=button('Abrir em outro app',out(c),'primary');d.append(p,o,button('Fechar',close));c.stage.textContent='';c.stage.append(d);o.focus()}
function stop(c){if(c.timer){clearTimeout(c.timer);c.timer=0}if(c.hls){try{c.hls.destroy()}catch(_){}c.hls=null}const m=c.media;if(m){m.pause();m.removeAttribute('src');m.textContent='';try{m.load()}catch(_){}}if(c.player){try{c.player.destroy()}catch(_){}c.player=null}c.media=null}
function close(){const c=cur;if(!c)return;keep(c);cur=null;stop(c);c.box.remove();for(const e of c.inert)e.inert=false;document.body.classList.remove('nxv-open');window.NXScene&&NXScene.cover&&NXScene.cover(false);
 document.removeEventListener('keydown',key,true);document.removeEventListener('visibilitychange',away);if(c.item.link)NX.nativeSend('video_close');if(c.back&&c.back.isConnected)c.back.focus({preventScroll:true})}
const away=()=>{if(document.hidden&&cur&&cur.media){keep(cur);cur.media.pause()}};
function full(c,v){c.box.classList.toggle('cheia',v);(v?c.box.querySelector('.nxv-out'):c.fullBtn).focus()}
function key(e){const c=cur;if(!c||e.key!=='Escape')return;if(c.box.querySelector('[data-plyr="settings"][aria-expanded="true"]'))return;e.preventDefault();e.stopPropagation();if(c.box.classList.contains('cheia'))full(c,false);else close()}

function open(item){
 if(!item||typeof item.url!=='string')return false;const u=item.url;
 /* only the page's own addresses, a blob made here, or https */
 if(!/^(\/video\/[\w-][\w.-]*$|blob:|https:\/\/)/.test(u)&&new URL(u,location.href).origin!==location.origin)return false;
 close();
 const name=String(item.name||'Vídeo'),type=item.kind||kind(name)==='no'&&kind(u)||kind(name),box=document.createElement('div');
 const c=cur={item,wait:false,type,box,back:document.activeElement,inert:[],media:null,player:null,hls:null,timer:0,ready:false,failed:false,key:''};
 box.id='nxVideo';box.setAttribute('role','dialog');box.setAttribute('aria-modal','true');box.setAttribute('aria-label','Reprodutor: '+name);
 const head=document.createElement('header'),h=document.createElement('h2');h.textContent=name;c.fullBtn=button('Tela cheia',()=>full(c,true));
 const shut=button('Fechar',close,'','Fechar o reprodutor');head.append(h,button('Abrir em outro app',out(c)),c.fullBtn,shut);
 c.note=document.createElement('div');c.note.className='nxv-note';c.note.setAttribute('role','status');c.note.hidden=true;
 c.stage=document.createElement('div');c.stage.className='nxv-stage';
 box.append(head,c.stage,c.note,button('Sair da tela cheia',()=>full(c,false),'nxv-out'));
 if(item.pedido)NX.endVoice&&NX.endVoice(); /* asked by voice: the microphone does not open again over the video */
 for(const e of document.body.children)if(!e.inert){e.inert=true;c.inert.push(e)}
 document.body.append(box);document.body.classList.add('nxv-open');window.NXScene&&NXScene.cover&&NXScene.cover(true);
 document.addEventListener('keydown',key,true);document.addEventListener('visibilitychange',away);shut.focus();
 if(type==='dash')return fail(c,'Este vídeo está no formato DASH (.mpd), que a OFOM ainda não toca. Outro aplicativo ou o navegador pode tocar.'),true;
 if(type==='no')return fail(c,'O tablet não toca arquivos '+(ext(name)?'.'+ext(name).toUpperCase():'deste tipo')+' dentro da OFOM. Tente abrir em outro aplicativo.'),true;
 plyr().then(()=>start(c,true),()=>start(c,false));return true}

function start(c,pretty){
 if(cur!==c)return;const it=c.item,m=document.createElement(c.type==='audio'?'audio':'video');c.media=m;
 c.key=code(it.id?String(it.name):String(it.url).split(/[?#]/)[0]);
 m.preload='metadata';m.controls=!pretty;m.setAttribute('playsinline','');m.setAttribute('aria-label',String(it.name||'Vídeo'));
 if(typeof it.subs==='string'&&/^(\/video\/[\w-][\w.-]*$|blob:|https:\/\/)/.test(it.subs)){const t=document.createElement('track');t.kind='captions';t.label='Legendas';t.srclang='pt';t.src=it.subs;t.default=true;m.append(t)}
 const bad=()=>{if(c.media===m&&!c.hls)fail(c,it.link?'Não consegui tocar este link. Confira a internet; o site também pode pedir entrada ou usar um formato que o tablet não aceita.':'Não consegui tocar este arquivo: o formato ou o codec não é aceito neste tablet, ou o arquivo está incompleto.')};
 m.addEventListener('error',bad);
 m.addEventListener('loadedmetadata',()=>{if(cur!==c||c.ready)return;c.ready=true;const was=read()[c.key];if(was&&was[0]<m.duration*.95){m.currentTime=was[0];c.note.hidden=false;c.note.textContent='';const s=document.createElement('span');s.textContent='Retomado em '+clock(was[0])+'.';
   c.note.append(s,button('Começar do início',()=>{m.currentTime=0;c.note.hidden=true}));c.timer=setTimeout(()=>{if(!c.note.contains(document.activeElement))c.note.hidden=true},9000)}});
 let saved=0;m.addEventListener('timeupdate',()=>{if(Math.abs(m.currentTime-saved)>5){saved=m.currentTime;keep(c)}});m.addEventListener('pause',()=>keep(c));m.addEventListener('ended',()=>keep(c));
 c.stage.textContent='';c.stage.append(m);
 if(pretty&&window.Plyr)try{c.player=new window.Plyr(m,{
   /* nothing from outside: icons already in the page, no blank video from a CDN, nothing kept by Plyr, no ads or embeds */
   loadSprite:false,iconUrl:'',blankVideo:'',storage:{enabled:false},ads:{enabled:false},fullscreen:{enabled:false},debug:false,
   controls:['play-large','rewind','play','fast-forward','progress','current-time','duration','mute','volume'].concat(m.querySelector('track')?['captions']:[],['settings']),
   settings:['speed'],speed:{selected:1,options:[.5,.75,1,1.25,1.5,2]},seekTime:10,captions:{active:true,language:'pt',update:false},keyboard:{focused:true,global:false},tooltips:{controls:false,seek:true},
   i18n:{play:'Tocar',pause:'Pausar',rewind:'Voltar {seektime} segundos',fastForward:'Avançar {seektime} segundos',seek:'Posição',seekLabel:'{currentTime} de {duration}',played:'Tocado',buffered:'Carregado',currentTime:'Tempo atual',duration:'Duração',volume:'Volume',mute:'Tirar o som',unmute:'Ligar o som',enableCaptions:'Mostrar legendas',disableCaptions:'Esconder legendas',settings:'Ajustes',speed:'Velocidade',normal:'Normal',captions:'Legendas',menuBack:'Voltar ao menu anterior',disabled:'Desligado',enabled:'Ligado'}});const box=c.player.elements.container;box.tabIndex=0;box.setAttribute('aria-label','Reprodutor. Espaço ou K toca e pausa; setas voltam e avançam; M tira o som; C legendas')}catch(e){m.controls=true;NX.nativeSend('js_error',{text:'reprodutor: '+e})}
 if(c.type==='hls')stream(c,m,bad);else{m.src=it.url;go(c)}
}
function stream(c,m,bad){
 script(HLS).then(()=>{if(cur!==c||c.media!==m)return;const H=window.Hls;
  if(!H||!H.isSupported()){if(!m.canPlayType('application/vnd.apple.mpegurl'))return fail(c,'Este tablet não toca transmissões .m3u8 dentro da OFOM.');m.src=c.item.url;return}
  let net=0,media=0;
  /* no worker, no DRM, no subtitles or interstitials from the stream (their names would reach the page), small buffers for the tablet */
  const h=c.hls=new H({enableWorker:false,emeEnabled:false,renderTextTracksNatively:false,enableWebVTT:false,enableIMSC1:false,enableCEA708Captions:false,enableID3MetadataCues:false,enableEmsgMetadataCues:false,enableDateRangeMetadataCues:false,enableInterstitialPlayback:false,contentSteeringController:undefined,capLevelToPlayerSize:true,maxBufferLength:20,maxMaxBufferLength:40,backBufferLength:30});
  h.on(H.Events.ERROR,(_,d)=>{if(!d.fatal||c.hls!==h)return;if(d.type===H.ErrorTypes.NETWORK_ERROR&&!net++&&!/manifest/i.test(d.details))return h.startLoad();if(d.type===H.ErrorTypes.MEDIA_ERROR&&!media++)return h.recoverMediaError();
   fail(c,d.type===H.ErrorTypes.NETWORK_ERROR?'Não consegui baixar esta transmissão. O site pode estar fora do ar, pedir entrada, ou entregar o vídeo por outro servidor (por segurança, a OFOM só aceita o do link).':'Esta transmissão usa um formato que o tablet não aceita.')});
  h.on(H.Events.MANIFEST_PARSED,()=>go(c));h.loadSource(c.item.url);h.attachMedia(m)},()=>fail(c,'Não consegui carregar a parte que toca transmissões .m3u8.'))
}

/* never over her voice: what was playing when she began to speak, or to listen, goes on by itself afterwards */
const busy=()=>NX.speaking||NX.pending||NX.listening&&!NX.waiting;
function go(c){if(cur!==c||!c.media)return;if(busy()){c.wait=true;later(c);return}c.wait=false;c.media.play().catch(()=>{})}
function later(c){clearTimeout(c.back2);c.back2=setTimeout(()=>{if(cur===c&&c.wait&&!document.hidden)go(c)},900)}
UI.hooks.push((t,v)=>{
 if(t==='video_open'){open(v);return true}
 if(t==='video_pause'){if(cur)cur.wait=false;away();cur&&cur.media&&(keep(cur),cur.media.pause());return true}
 if(t==='video_play'){if(cur){cur.wait=true;later(cur)}return true}
 if(t==='video_pular'){if(cur&&cur.media)cur.media.currentTime=Math.max(0,cur.media.currentTime+Number(v||0));return true}
 if(t==='video_sair'){close();return true}
 if(!cur)return false;
 if(t==='home'){close();return true}
 /* a question that needs a yes must be seen; listening or speaking must not mix with the sound of the video */
 if(t==='agent_confirm')close();
 else if(t==='speak_start'||t==='voice_start'&&!(v&&v.mode==='wake')){const m=cur.media;if(m&&!m.paused){cur.wait=true;m.pause()}}
 else if(cur.wait&&/^(speak_done|agent_reply|voice_(silence|error|stop|cancel|result))$/.test(t))later(cur);
 return false});
window.NXvideo={open,close,kind,get current(){return cur}};
})();
