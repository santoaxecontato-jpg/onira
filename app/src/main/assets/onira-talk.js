/* The one controller of a conversation with ONI: where it is, which listening is current, and what a request still owes.
   Screen, buttons and animation only read it (NXtalk.state, body[data-talk], event "nx:talk"). */
(()=>{
'use strict';
const S='IDLE WAKE_WORD LISTENING RECORDING TRANSCRIBING SUBMITTING THINKING RESPONDING SPEAKING INTERRUPTED CANCELLED ERROR SESSION_ENDED'.split(' ');
// From anywhere: a stop, a failure or rest. Everything else only in this order; an event out of order is refused and noted.
const FREE=['IDLE','ERROR','SESSION_ENDED'];
const NEXT={IDLE:['WAKE_WORD','LISTENING','SUBMITTING','SPEAKING','TRANSCRIBING'],WAKE_WORD:['LISTENING','SUBMITTING','SPEAKING'],LISTENING:['RECORDING','THINKING','TRANSCRIBING','SUBMITTING','CANCELLED','WAKE_WORD','SPEAKING'],
 RECORDING:['TRANSCRIBING','THINKING','SUBMITTING','CANCELLED','SPEAKING'],TRANSCRIBING:['RECORDING','THINKING','SUBMITTING','CANCELLED','SPEAKING'],SUBMITTING:['THINKING','RESPONDING','INTERRUPTED','SPEAKING'],
 THINKING:['RESPONDING','SPEAKING','INTERRUPTED','LISTENING'],RESPONDING:['SPEAKING','INTERRUPTED','SUBMITTING','LISTENING','THINKING'],SPEAKING:['LISTENING','SUBMITTING','INTERRUPTED','RESPONDING','WAKE_WORD','THINKING'],
 INTERRUPTED:['LISTENING','SUBMITTING','WAKE_WORD'],CANCELLED:['LISTENING','SUBMITTING','WAKE_WORD'],ERROR:['LISTENING','SUBMITTING','WAKE_WORD','SPEAKING','TRANSCRIBING'],SESSION_ENDED:['LISTENING','SUBMITTING','WAKE_WORD','SPEAKING']};
const T={states:S,state:'IDLE',turn:0,trail:[],refused:0,stale:0,
 may(to){return to===T.state||FREE.includes(to)||(NEXT[T.state]||[]).includes(to)},
 go(to){if(to===T.state)return true;if(!S.includes(to))return false;if(!T.may(to)){T.refused++;T.trail.push(T.state+'✕'+to);trim();return false}
  T.state=to;T.trail.push(to);trim();document.body.dataset.talk=to;document.dispatchEvent(new CustomEvent('nx:talk',{detail:to}));return true},
 /* Every listening has a number. Android sends it back with each event; what comes from another number is dropped. */
 open(){return ++T.turn},drop(){T.turn++},
 fits(m){if(m.turn===undefined||!/^voice_/.test(m.type)||m.turn===T.turn)return true;T.stale++;return false},
 get recording(){return['LISTENING','RECORDING','TRANSCRIBING'].includes(T.state)},get working(){return['SUBMITTING','THINKING','RESPONDING'].includes(T.state)},get busy(){return T.recording||T.working||T.state==='SPEAKING'}};
const trim=()=>{if(T.trail.length>40)T.trail.shift()};
document.body.dataset.talk='IDLE';window.NXtalk=T;
})();
