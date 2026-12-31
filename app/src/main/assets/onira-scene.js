/* ONIRA scene: living background, Neural Universe, the ONI Neural Core and the light of its voice in ONE WebGL canvas.
   It implements the same contract as nexus-gl.js (window.NXScene), so every function that lived in the stars keeps its
   identifiers, events and commands. The previous planet stays intact in nexus-gl.js: localStorage 'onira' = 'off' returns to it.
   Rules kept from docs/DESEMPENHO_GRAFICO.md: angles in high precision, everything uploaded once, only numbers per frame,
   nothing drawn outside the home screen, rhythm in exact divisors of 60 Hz. */
(()=>{
'use strict';
let off=false;try{off=localStorage.getItem('onira')==='off'}catch(_){}
if(off||/[?&]nexus\b/.test(location.search))return;
window.ONIRA=true;document.documentElement.classList.add('onira');

/* ---------- official geometry: the outlines of ONIRA_isotipo, never redrawn by hand ---------- */
const HALVES=['M 42 12 C 34.666667 12 29 14.666667 25 20 L 4 50 L 25 80 C 27.708372 83.611162 31.183368 85.996039 35.419922 87.162109 L 42.5 73 L 42 73 C 39.333333 73 37.333333 72.333333 36 71 L 21 50 L 36 29 C 37.333333 27.666667 39.333333 27 42 27 L 48.5 27 L 56 12 L 42 12 z',
 'M 64.580078 12.837891 L 57.5 27 L 58 27 C 60.666667 27 62.666667 27.666667 64 29 L 79 50 L 64 71 C 62.666667 72.333333 60.666667 73 58 73 L 51.5 73 L 44 88 L 58 88 C 65.333333 88 71 85.333333 75 80 L 96 50 L 75 20 C 72.291628 16.388838 68.816632 14.003961 64.580078 12.837891 z'];
function outline(d,steps=7){const t=d.match(/[MCLz]|-?[\d.]+/g),out=[];let i=0,c='',x=0,y=0;const n=()=>parseFloat(t[i++]);
 while(i<t.length){if(/[MCLz]/.test(t[i]))c=t[i++];if(c==='z')break;
  if(c==='C'){const a=n(),b=n(),e=n(),f=n(),g=n(),h=n();for(let k=1;k<=steps;k++){const s=k/steps,u=1-s;out.push([u*u*u*x+3*u*u*s*a+3*u*s*s*e+s*s*s*g,u*u*u*y+3*u*u*s*b+3*u*s*s*f+s*s*s*h])}x=g;y=h}
  else{x=n();y=n();out.push([x,y])}}
 const p=out.map(([a,b])=>[a-50,50-b]).filter((q,k,a)=>{const r=a[(k+1)%a.length];return Math.hypot(q[0]-r[0],q[1]-r[1])>.02});
 let area=0;p.forEach((q,k)=>{const r=p[(k+1)%p.length];area+=q[0]*r[1]-r[0]*q[1]});return area<0?p.reverse():p}
function inset(p,w){return p.map((q,k)=>{const a=p[(k+p.length-1)%p.length],b=p[(k+1)%p.length];let n1=[q[1]-a[1],a[0]-q[0]],n2=[b[1]-q[1],q[0]-b[0]];const l1=Math.hypot(...n1),l2=Math.hypot(...n2);n1=[n1[0]/l1,n1[1]/l1];n2=[n2[0]/l2,n2[1]/l2];
 const m=[n1[0]+n2[0],n1[1]+n2[1]],k2=2/Math.max(.55,m[0]*m[0]+m[1]*m[1]);return[q[0]-m[0]*k2*w,q[1]-m[1]*k2*w]})}
function triangles(p){const ix=p.map((_,i)=>i),out=[],cr=(a,b,c)=>(b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0]);let guard=9999;
 while(ix.length>3&&guard--){let cut=false;for(let i=0;i<ix.length;i++){const a=ix[(i+ix.length-1)%ix.length],b=ix[i],c=ix[(i+1)%ix.length];if(cr(p[a],p[b],p[c])<=1e-9)continue;
   if(ix.some(k=>k!==a&&k!==b&&k!==c&&cr(p[a],p[b],p[k])>=-1e-9&&cr(p[b],p[c],p[k])>=-1e-9&&cr(p[c],p[a],p[k])>=-1e-9))continue;out.push(a,b,c);ix.splice(i,1);cut=true;break}
  if(!cut)ix.splice(0,1)}
 out.push(...ix);return out}
/* one shell: front face, rounded edge, wall, back face. Vertex = position, normal, material (0 mineral .. 1 graphite, 2 inner light).
   Normals are shared along the curves and split only at the real corners, so the light slides without facets. */
function shell(p,z0,z1,bevel,mat,v,rings=4){const N=p.length,top=inset(p,bevel),seg=p.map((a,i)=>{const b=p[(i+1)%N],l=Math.hypot(b[0]-a[0],b[1]-a[1]);return[(b[1]-a[1])/l,(a[0]-b[0])/l]}),
  at=(i,k)=>{const a=seg[(i+N-1)%N],b=seg[i%N];if(a[0]*b[0]+a[1]*b[1]<.86)return seg[k];const x=a[0]+b[0],y=a[1]+b[1],l=Math.hypot(x,y);return[x/l,y/l]};
 for(const i of triangles(top))v.push(top[i][0],top[i][1],z1,0,0,1,mat);
 const tr=triangles(p);for(let i=0;i<tr.length;i+=3)for(const k of[tr[i],tr[i+2],tr[i+1]])v.push(p[k][0],p[k][1],z0,0,0,-1,1);
 const wall=mat===2?2:1,prof=[[0,z0,1,0,wall]];for(let j=0;j<=rings;j++){const f=j/rings*Math.PI/2;prof.push([bevel*(1-Math.cos(f)),z1-bevel+bevel*Math.sin(f),Math.cos(f),Math.sin(f),mat===2?2:mat+(1-mat)*Math.pow(1-j/rings,1.6)])}
 const line=prof.map(q=>q[0]?inset(p,q[0]):p);
 for(let i=0;i<N;i++){const n=[at(i,i),at(i+1,i)];for(let j=0;j<prof.length-1;j++){const q=(u,e)=>{const h=prof[u],c=line[u][(i+e)%N];return[c[0],c[1],h[1],n[e][0]*h[2],n[e][1]*h[2],h[3],h[4]]},A=q(j,0),B=q(j,1),C=q(j+1,0),D=q(j+1,1);v.push(...A,...B,...C,...C,...B,...D)}}}
/* smooth edges without multisampling (it tripled the cost of the frame): a hair of the outline fades to nothing.
   material = 10 + 2 x material + opacity */
function fringe(p,z,mat,v){const o=inset(p,-.24),N=p.length;for(let i=0;i<N;i++){const a=p[i],b=p[(i+1)%N],c=o[i],d=o[(i+1)%N],l=Math.hypot(b[0]-a[0],b[1]-a[1]),n=[(b[1]-a[1])/l*.7071,(a[0]-b[0])/l*.7071,.7071],q=[[...a,z,...n,10.999+2*mat],[...b,z,...n,10.999+2*mat],[...c,z,...n,10+2*mat],[...d,z,...n,10+2*mat]];for(const k of[0,2,1,1,2,3])v.push(...q[k])}}
/* a third of the first depth: seen from the front the halves are the same, seen from the side they are a thin blade */
function lens(){return HALVES.map(d=>{const p=outline(d,14),v=[];shell(p,.9,2.8,1.1,0,v,5);shell(inset(p,1.3),-.8,.9,.01,2,v,1);shell(p,-2.8,-.8,.35,1,v,2);fringe(p,-2.8,1,v);fringe(p,-1.1,1,v);fringe(p,.9,1,v);fringe(p,1.7,1,v);return new Float32Array(v)})}
/* centre of area of each half: where it spins and what goes round the star when it is loose */
const CENTRE=HALVES.map(d=>{const p=outline(d,14);let a=0,x=0,y=0;p.forEach((q,i)=>{const r=p[(i+1)%p.length],c=q[0]*r[1]-r[0]*q[1];a+=c;x+=(q[0]+r[0])*c;y+=(q[1]+r[1])*c});return[x/(3*a),y/(3*a)]});

/* ---------- the orbit of the loose halves ----------
   Each half has its own tilted orbit. The two share the mean speed and stay near opposite sides, so they can never meet;
   the wobbles have periods that do not divide one another, so no short cycle is seen. tau is the time of the orbit in seconds. */
const TURN=6.283185307179586,wrap_=a=>a-TURN*Math.round(a/TURN),mul=(a,b)=>{const o=new Array(9);for(let c=0;c<3;c++)for(let r=0;r<3;r++)o[c*3+r]=a[r]*b[c*3]+a[3+r]*b[c*3+1]+a[6+r]*b[c*3+2];return o},
 apply=(m,x,y,z)=>[m[0]*x+m[3]*y+m[6]*z,m[1]*x+m[4]*y+m[7]*z,m[2]*x+m[5]*y+m[8]*z];
const PACE=2.6, // one turn in about ten seconds: seen from across the room, it moves
 FREE_SIZE=.56,
 angle=t=>TURN/26*t+.22*Math.sin(.171*t)+.13*Math.sin(.293*t+1), // of the first half
 apart=t=>.30*Math.sin(.097*t+2)+.17*Math.sin(.233*t),           // how far the second one strays from the opposite side
 spin=(t,i)=>i?-TURN/53*t+.3*Math.sin(.127*t+4):TURN/41*t+.33*Math.sin(.113*t);
/* where half i is, in units of the symbol, with d from 0 (the closed logo) to 1 (loose). q and r are its angle and its spin,
   already counted from the closed position, so that closing and opening always take the short way */
function orbit(i,tau,d,q,roll){
 const c=CENTRE[i],th=(i?0:Math.PI)+(q+(i?apart(tau):0))*d,away=d*(2-d),turn=d*d, // they draw apart first and only then start turning on themselves
  rad=Math.abs(c[0])+((i?44:40)+2.5*Math.sin(.149*tau+i*3)-Math.abs(c[0]))*away,
  inc=((i?.33:.42)+.07*Math.sin(.071*tau+i*2.2))*d,gam=((i?-.15:.19)+.07*Math.sin(.059*tau+i*4))*d,
  x=rad*Math.cos(th),y=-rad*Math.sin(th)*Math.sin(inc),z=rad*Math.sin(th)*Math.cos(inc),cg=Math.cos(gam),sg=Math.sin(gam);
 return{p:[x*cg-y*sg,x*sg+y*cg+c[1]*(1-d),z],c,s:1+(FREE_SIZE-1)*d,
  yaw:(.72*Math.sin(.19*tau+i*2.6)+.18*Math.sin(.41*tau+i))*turn,pitch:.42*Math.sin(.23*tau+1+i*3.1)*turn,roll:roll*turn}}

/* ---------- shaders ---------- */
const HP='#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n';
const VS_QUAD='attribute vec2 p;varying vec2 st;void main(){st=p*.5+.5;gl_Position=vec4(p,0.,1.);}';
/* the sky of the NEXUS universe, kept as it was: the same deep-blue gradient of #starField and the same 340 stars of
   generateStarfield(), now drawn inside this canvas instead of 340 page elements. u.x = 1 on the home screen, 0 elsewhere. */
const FS_SKY=HP+`varying vec2 st;uniform vec4 v;uniform vec4 u;
vec3 hx(float r,float g,float b){return vec3(r,g,b)/255.;}
float ell(vec2 p,vec2 c,vec2 far){return length((p-c)/far)/1.41421356;} // CSS "ellipse at c" reaching the farthest corner
void main(){vec2 p=vec2(st.x,1.-st.y)*v.xy-u.zw;
 float t=ell(p,v.xy*vec2(.5,.48),v.xy*vec2(.5,.52));vec3 home=t<.35?mix(hx(20.,37.,60.),hx(10.,21.,39.),t/.35):t<.74?mix(hx(10.,21.,39.),hx(3.,7.,17.),(t-.35)/.39):mix(hx(3.,7.,17.),hx(1.,3.,9.),clamp((t-.74)/.26,0.,1.));
 vec3 rest=hx(2.,4.,13.);rest=mix(rest,hx(59.,16.,34.),.169*max(0.,1.-ell(p,v.xy*vec2(.21,.74),v.xy*vec2(.79,.74))/.45));rest=mix(rest,hx(11.,35.,66.),.22*max(0.,1.-ell(p,v.xy*vec2(.75,.18),v.xy*vec2(.75,.82))/.40));
 float g=fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(.06711056,.00583715))));gl_FragColor=vec4(mix(rest,home,u.x)+(g-.5)/255.,1.);}`;
/* each star is the old .star: a white dot of 0.9, 1.6 or 2.8 px with a #bddbff glow of 2 or 8 px. s = x %, y %, size, glow · o = opacity */
const VS_STAR='precision highp float;attribute vec4 s;attribute float o;uniform vec4 v;uniform vec4 u;varying vec4 w;'+`
void main(){vec2 c=(s.xy*.01*v.xy+u.zw+s.z*.5)*v.z;float r=(s.z*.5+s.w*1.5+1.)*v.z;w=vec4(s.z*.5*v.z,s.w*.5*v.z,o,r);gl_PointSize=r*2.;gl_Position=vec4(c.x/(v.x*v.z)*2.-1.,1.-c.y/(v.y*v.z)*2.,0.,1.);}`;
const FS_STAR=HP+`varying vec4 w;void main(){float d=length(gl_PointCoord*2.-1.)*w.w,R=w.x,sg=w.y,core=clamp(R-d+.5,0.,1.)*min(1.,R*2.+.2),glow=min(1.,R*R/(2.*sg*sg))*exp(-d*d/(2.*sg*sg+R*R));
 vec3 c=vec3(1.)*core+vec3(.741,.859,1.)*glow*(1.-core);float a=max(core,glow)*w.z;gl_FragColor=vec4(c*w.z,a);}`;
function starfield(){let seed=48274;const rnd=()=>{seed=(seed*1664525+1013904223)>>>0;return seed/4294967296},v=[];
 for(let i=0;i<340;i++){const x=rnd()*100,y=rnd()*100,z=rnd(),size=z>.975?2.8:z>.77?1.6:.9,o=.35+rnd()*.60;v.push(x,y,size,z>.94?8:2,o)}return new Float32Array(v)}

const PLACE=`uniform vec4 rot;uniform vec4 box;uniform vec4 ext;uniform vec4 tm;uniform vec4 rip;uniform vec4 opn;
vec3 wob(vec3 p,float s){float t=tm.x,k=s*6.2832;return p+vec3(sin(t*.27+k),sin(t*.23+k*2.3),cos(t*.21+k*1.7))*.026;}
vec3 sway(vec3 p,float s){return mix(p,wob(p,s),.35);}
vec4 place(vec3 p){vec3 a=vec3(rot.x*p.x+rot.y*p.z,p.y,rot.x*p.z-rot.y*p.x);a=vec3(a.x,rot.z*a.y-rot.w*a.z,rot.w*a.y+rot.z*a.z);
 float k=2.4/(2.4-a.z*ext.z);return vec4(ext.w*k*a.xy*ext.xy+box.zw,a.z,k);}
float wave(vec2 q){float ag=tm.y-rip.z,d=length(q-rip.xy)/tm.z,w=(d-ag*330.)/46.;return ag<0.||ag>1.5?0.:exp(-w*w)*(1.-ag/1.5)*rip.w*(1.-smoothstep(170.,360.,d));}
float shown(vec3 p){float r=length(p);return clamp(opn.y+smoothstep(r*.62,r*.62+.34,opn.x*1.12),0.,1.);}
uniform vec2 side;
vec4 aside(vec4 q,vec3 p){float x=q.x-box.z,on=step(.0001,dot(p,p))*step(.5,side.x);q.x=box.z+mix(x,(x<0.?-1.:1.)*sqrt(x*x+side.x*side.x),on);return q;}
float edge(vec4 q,vec3 p){float x=abs(q.x-box.z);x=sqrt(max(0.,x*x-side.x*side.x));return side.x<.5||dot(p,p)<.0001?1.:smoothstep(0.,side.x*.16,x);}
vec4 clip(vec2 q){return vec4(q/box.xy*2.,0.,1.);}`;
/* ambient dust: decorative, soft and round. It never looks like something that can be touched */
const VS_DUST='precision highp float;attribute vec4 a;attribute vec4 b;'+PLACE+`varying vec4 v;varying float soft;
void main(){vec4 q=place(wob(a.xyz,a.w));float w=wave(q.xy),d=smoothstep(-1.15,1.,q.z),tw=.7+.3*sin(tm.x*(.5+b.x)+a.w*40.);
 float big=step(.93,b.x),s=(b.y+big*1.3)*tm.z*q.w*(1.+w*1.6);v=vec4(mix(vec3(.957,.961,.949),mix(vec3(1.,.42,.34),vec3(.55,.77,1.),step(.86,b.z)),step(.52,b.z)),(.10+.74*d)*tw*shown(a.xyz)*opn.z+w*.8);
 soft=big;gl_PointSize=max(1.6,s*(2.6+big*4.5));gl_Position=clip(q.xy);}`;
const FS_DUST=HP+`varying vec4 v;varying float soft;void main(){float r=length(gl_PointCoord*2.-1.);if(r>1.)discard;float a=mix(1.-smoothstep(.35,1.,r),pow(1.-r,2.6)*.55+(1.-smoothstep(.10,.24,r)),soft)*v.a;gl_FragColor=vec4(v.rgb*a,a*.6);}`;
/* filaments: curved ribbons, about a pixel wide, with a soft edge worked out in the ribbon itself. One small strip is
   shared by all of them (instancing): the card receives 16 numbers per filament instead of hundreds.
   k: phase, bend, kind (0 ambient, 1 belongs to a group, 2 relation confirmed by data) */
const VS_LINE='precision highp float;attribute vec2 s0;attribute vec4 a;attribute vec4 b;attribute vec4 k;attribute vec4 c;'+PLACE+`varying vec4 v;varying vec3 w;varying vec3 e;
void main(){float fn=step(.5,k.z);vec4 p=place(a.w<0.?a.xyz:mix(wob(a.xyz,a.w),sway(a.xyz,a.w),fn)),q=place(b.w<0.?b.xyz:mix(wob(b.xyz,b.w),sway(b.xyz,b.w),fn));float ed=1.;if(k.z>.5){p=aside(p,a.xyz);q=aside(q,b.xyz);ed=edge(p,a.xyz)*edge(q,b.xyz);}
 float t=s0.x,bn=k.y*(1.+.12*sin(tm.x*.4+k.x*6.28));vec2 m=q.xy-p.xy,n=vec2(-m.y,m.x),s=mix(p.xy,q.xy,t)+n*bn*4.*t*(1.-t),d=m+n*bn*4.*(1.-2.*t);d=normalize(d+vec2(1e-4,0.));
 float z=mix(p.z,q.z,t),f=smoothstep(-1.1,1.,z),wv=wave(s),live=step(1.5,k.z),hw=(live*.24+fn*.16+.40)*mix(.72,1.22,f)*mix(1.35,.78,sin(3.1416*t))*tm.z,o=hw+1.2+live*3.6*tm.z;
 v=vec4(c.rgb,(.07+.50*f)*shown(mix(a.xyz,b.xyz,t))*c.a*opn.w*ed+wv*.5*ed);w=vec3(t,k.x,k.z);e=vec3(s0.y*o,hw,live*3.6*tm.z);gl_Position=v.a<.004?vec4(9.,9.,0.,1.):clip(s+vec2(-d.y,d.x)*s0.y*o);}`;
const FS_LINE=HP+`varying vec4 v;varying vec3 w;varying vec3 e;uniform float flow;void main(){float x=abs(e.x),h=max(e.y,.5),body=smoothstep(h+.75,h-.75,x)*min(1.,e.y/.5),halo=e.z>.1?pow(max(0.,1.-x/(e.y+e.z)),2.)*.22:0.;
 float sp=w.z>1.5?1.6:w.z>.5?.55:.32,d=fract(w.x-flow*sp-w.y)-.5,p=exp(-d*d*(w.z>1.5?90.:160.)),on=w.z>1.5?1.:step(.72,fract(w.y*7.31));
 float a=v.a*(.66+p*on*(w.z>1.5?1.7:1.5))*(body+halo);vec3 c=mix(v.rgb,vec3(1.,.97,.94),p*on*.55);gl_FragColor=vec4(c*a,a*.55);}`;
/* functional synapses: a lozenge with a ring, the shape that says "touch me" */
const VS_NODE='precision highp float;attribute vec4 a;attribute vec4 d;attribute vec4 c;'+PLACE+`varying vec4 v;varying vec4 g;varying float kd;
void main(){kd=d.w;vec4 q=aside(place(sway(a.xyz,a.w)),a.xyz);float fl=clamp((d.y-tm.y)*.8,0.,1.),live=d.x,w=wave(q.xy),beat=.80+.20*sin(tm.x*(1.2+live*2.2)+a.w*6.28),f=smoothstep(-1.2,.7,q.z);
 float s=d.z*tm.z*mix(.84,1.12,opn.x)*(.70+.30*q.w)*(1.+fl*.55+w*.35);v=vec4(c.rgb,((.34+.66*f)*beat*(.72+.28*live)+w*.4)*edge(q,a.xyz));g=vec4(s*8.,fract(tm.x*.36+a.w),live,fl);gl_PointSize=s*16.;gl_Position=clip(q.xy);}`;
/* the mark of the kind, around the ring (d.w = 1..10): a few distances, no atan, no loop. Drawn in the colour of the group */
const FS_NODE=HP+`varying vec4 v;varying vec4 g;varying float kd;
float dt(float d,float r,float px){return 1.-smoothstep(r-px,r+px,d);}
float ln(float d,float w){return 1.-smoothstep(w*.5,w*.5+.06,d);}
float mark(vec2 c,float k,float px){vec2 u=abs(c);float m=u.x+u.y,r=length(c),w=max(.05,px*1.3);
 if(k<.5)return 0.;if(k<1.5)return dt(length(vec2(max(u.x,u.y)-.60,min(u.x,u.y))),.075,px);
 if(k<2.5)return ln(abs(m-.54),w);if(k<3.5)return ln(abs(max(u.x,u.y)-.36),w)*step(.24,min(u.x,u.y));
 if(k<4.5)return ln(abs(r-.52),w);if(k<5.5)return ln(min(u.x,u.y),w)*step(.47,m)*step(m,.70);
 if(k<6.5)return ln(abs(c.y-.58),w)*step(u.x,.22);if(k<7.5)return dt(length(u-vec2(.31)),.07,px);
 if(k<8.5)return ln(abs(r-.52),w)*step(.14,-c.y);if(k<9.5)return max(dt(length(vec2(u.x-.64,c.y)),.07,px),ln(abs(c.y),w)*step(.40,u.x)*step(u.x,.60));
 return ln(abs(u.y+c.x-.64)*.7071,w)*step(.46,c.x)*step(c.x,.66);}
void main(){vec2 c=gl_PointCoord*2.-1.,u=abs(c);float r=length(u),m=u.x+u.y;if(r>1.)discard;float px=1.42/g.x,in_=1.-smoothstep(.205-px*.6,.205+px*.6,m),rw=max(.012,px*.55);
 float ring=1.-smoothstep(rw,rw+px*.8,abs(m-.36)),x=1.-r,glow=x*x*x*(.34+.46*g.z+.7*g.w),q=.36+g.y*.60,wv=(1.-smoothstep(rw,rw+max(.02,px),abs(m-q)))*(1.-g.y)*(1.-g.y)*(g.z*.7+g.w);
 // four facets, lit from the upper left like the symbol
 float sf=clamp(.5+(-c.x-c.y)*g.x*.35,0.,1.),sx=clamp(.5-c.x*g.x*.5,0.,1.),sy=clamp(.5-c.y*g.x*.5,0.,1.),lit=.50+.28*sx+.30*sy,tip=1.-smoothstep(0.,.17,m);
 vec3 gem=mix(v.rgb*lit*1.12,vec3(1.),tip*.62+.10*sf);float a=clamp(glow+ring*.80+wv+mark(c,kd,px)*.78,0.,1.)*v.a,ka=in_*min(1.,v.a*1.5);vec3 k=v.rgb*a*(1.-ka)+gem*ka;gl_FragColor=vec4(k,a*.75*(1.-ka)+ka);}`;
/* names: which ones show, and where, is decided on the processor a few times a second (layout(), no overlap, by zoom); here each
   label only reads its two numbers: vis (0 hidden and not drawn .. 1) and dir (0 right of its star, 1 left, 2 above, 3 below).
   l = index + width/1000 */
const VS_TEXT='precision highp float;attribute vec4 a;attribute vec4 o;attribute vec4 c;attribute float l;uniform vec4 vis[16];uniform vec4 dir[16];'+PLACE+`varying vec4 v;varying highp vec2 st;
float pick(vec4 g,float j){return j<.5?g.x:j<1.5?g.y:j<2.5?g.z:g.w;}
void main(){vec4 q=aside(place(sway(a.xyz,a.w)),a.xyz);float i=floor(l),j=i-4.*floor(i/4.);int n=int(floor(i/4.));float s=pick(vis[n],j),d=pick(dir[n],j),w=fract(l)*1000.,x=o.x,y=o.y;
 if(c.a<1.5){if(d>.5&&d<1.5)x=o.x-w-24.;else if(d>1.5){x=o.x-12.-w*.5;y=o.y+(d<2.5?-27.:27.);}}v=vec4(c.rgb,s*(c.a<1.5?1.:smoothstep(.7,1.,opn.x))*edge(q,a.xyz));
 st=o.zw;gl_Position=v.a<.02?vec4(9.,9.,0.,1.):clip(q.xy+vec2(x,-y)*tm.z);}`;
/* the atlas is premultiplied: red = the text (Mineral, near white), green = the mark of the kind (colour of the group), alpha = the plate */
const FS_TEXT=HP+'varying vec4 v;varying highp vec2 st;uniform sampler2D atlas;void main(){vec4 t=texture2D(atlas,st);gl_FragColor=vec4(vec3(.957,.961,.949)*t.r+v.rgb*t.g,t.a)*v.a;}';
const INK={text:[244,245,242],plate:[0,0,0],plateAlpha:.92,h:26}; // the test checks contrast from these numbers

const SOLID=`attribute vec3 p;attribute vec3 n;attribute float m;uniform mat3 rm;uniform vec4 box;uniform vec4 mv;uniform vec3 sc;varying vec3 N;varying vec3 P;varying float M;varying float Z;
void main(){vec3 q=p*sc;P=q;N=rm*n;M=m;vec3 w=rm*q+mv.xyz;float k=340./(340.-w.z);Z=w.z;gl_Position=vec4((w.xy*k*mv.w+box.zw)/box.xy*2.,-w.z/500.,1.);}`;
const VS_SOLID='precision highp float;'+SOLID;
/* satin mineral on the front, graphite on the walls, and the light of the pupil leaking from the inside */
const FS_LENS=HP+`varying vec3 N;varying vec3 P;varying float M;varying float Z;uniform vec3 eye;uniform vec4 k;
void main(){float mt=M,al=1.;if(M>9.){float x=M-10.;mt=step(1.5,x);al=clamp(x-2.*mt,0.,1.);al=al*al*(3.-2.*al);}
 vec3 n=normalize(N);n=normalize(n+vec3(P.xy*.0052,0.)*smoothstep(.6,1.,n.z));vec3 r=vec3(2.*n.z*n.xy,2.*n.z*n.z-1.);float d=length(P.xy),nq=1.+max(0.,d-13.)*.036,near=1./(nq*nq);
 float top=smoothstep(-.55,.95,r.y*.78-r.x*.38),sx=(r.y*.8-r.x*.6+k.x*.55-.10)*1.55,sq=1./(1.+sx*sx),sheen=sq*sq,low=smoothstep(.1,1.,-r.y+r.x*.3),fz=1.-abs(n.z),fr=fz*fz;
 vec3 mineral=mix(vec3(.50,.525,.57),vec3(.957,.961,.949),.30+.70*top)*(.80+.18*n.z)*(1.-.24*smoothstep(-44.,44.,P.x*.55-P.y))+vec3(.075,.075,.078)*sheen;
 vec3 graph=vec3(.070,.094,.137)+vec3(.20,.24,.31)*top*.62+vec3(.58,.62,.67)*sheen*.30+vec3(.24,.30,.39)*fr;
 float g=smoothstep(0.,1.,min(mt,1.));vec3 c=mix(mineral,graph,g);float in_=max(0.,dot(n.xy,-P.xy/max(d,1.)));
 c+=eye*(near*in_*.80*k.y+(mt>1.5?(.14+.95*near)*k.y:0.));c+=eye*near*.075*k.y*mix(1.,.6,g);c+=vec3(.72,.18,.15)*low*fr*.30;
 c*=1.+.11*k.w;c+=vec3(1.,.50,.36)*(fr*.40+in_*near*.18)*k.w;if(k.w>.001)c=mix(c,1.-exp(-c*1.9),.35);gl_FragColor=vec4(min(c,1.)*k.z*al,k.z*al);}`;
/* the sky, its stars and the ambient net are painted once and shown again as one picture while the home screen is calm */
const FS_BLIT=HP+'varying vec2 st;uniform sampler2D m;void main(){gl_FragColor=vec4(texture2D(m,st).rgb,1.);}';
const VS_GLOW='precision highp float;attribute vec2 p;uniform vec4 box;uniform vec4 g;varying vec2 st;void main(){st=p;gl_Position=vec4((p*g.zw+g.xy+box.zw)/box.xy*2.,0.,1.);}';
const FS_GLOW=HP+'varying vec2 st;uniform vec4 c;void main(){float r=length(st);float a=pow(max(0.,1.-r),2.4)*c.a;gl_FragColor=vec4(c.rgb*a,0.);}';

/* ONI Voice: while the voice chat is on, the symbol itself shines, as the planet did: a little brighter while it listens, more
   while it speaks, with a warm light that hugs its outline. d is the distance to the official outline, worked out once. */
const FS_AURA=HP+`varying vec2 st;uniform sampler2D m;uniform vec4 k;void main(){vec3 c=texture2D(m,st*.5+.5).rgb*k.x;float g=fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(.06711056,.00583715))));gl_FragColor=vec4(max(c+(g-.5)/200.*k.x,0.),0.);}`;
const AURA=78; // half side of the light, in units of the symbol
function auraLight(n=128){const f=outlineField(n),o=new Uint8Array(n*n*4);for(let i=0;i<n*n;i++){const d=f[i]/255*60,x=(i%n+.5)/n*2-1,y=((i/n|0)+.5)/n*2-1,t=Math.max(0,Math.min(1,(Math.hypot(x,y)-.70)/.28)),far=1-t*t*(3-2*t),a=Math.exp(-d*d*.22)*.34,b=Math.exp(-d*.24)*.27,c=Math.exp(-d*.08)*.21;
 [a+b+c*.8,a*.84+b*.5+c*.2,a*.73+b*.36+c*.14].forEach((v,k)=>o[i*4+k]=Math.min(255,v*far*255));o[i*4+3]=255}return o}
function outlineField(n=128){const L=HALVES.map(d=>outline(d,4)),out=new Uint8Array(n*n);for(let y=0;y<n;y++)for(let x=0;x<n;x++){const px=((x+.5)/n*2-1)*AURA,py=((y+.5)/n*2-1)*AURA;let m=1e9,inside=false;for(const p of L)for(let i=0,j=p.length-1;i<p.length;j=i++){const a=p[j],b=p[i],ex=b[0]-a[0],ey=b[1]-a[1],t=Math.max(0,Math.min(1,((px-a[0])*ex+(py-a[1])*ey)/(ex*ex+ey*ey))),dx=px-a[0]-ex*t,dy=py-a[1]-ey*t;m=Math.min(m,dx*dx+dy*dy);if((a[1]>py)!==(b[1]>py)&&px<ex*(py-a[1])/ey+a[0])inside=!inside}
 out[y*n+x]=inside?0:Math.min(255,Math.sqrt(m)/60*255)}return out}

/* ---------- colour and state ---------- */
const hex=h=>[1,3,5].map(i=>parseInt(h.slice(i,i+2),16)/255),GREEN=hex('#2fe79a'),BLUE=hex('#3a93ff');
const SPECTRUM=['#ff6b57','#ee4f4b','#ff9550','#f7cf6a','#65d9ad','#6fdbe4','#74aefc','#a493fb','#ec7cc3'].map(hex);
const spectrum=u=>{u=(u%1+1)%1*SPECTRUM.length;const i=Math.floor(u),f=u-i,s=f*f*(3-2*f),a=SPECTRUM[i],b=SPECTRUM[(i+1)%SPECTRUM.length];return a.map((x,k)=>Math.sqrt(x*x*(1-s)+b[k]*b[k]*s))};
/* c: priority colour (null = continuous spectrum) · glow, flow of the pulses, brightness of the net, opening of the lens, eye */
const S={rest:{t:'Disponível',i:'◇',glow:.62,flow:.07,net:.78,gap:0,eye:.94},awake:{t:'Disponível',i:'◈',glow:1,flow:.16,net:1,gap:.9,eye:1.06},
 listen:{t:'Ouvindo',i:'◉',glow:1.15,flow:.14,net:.9,gap:1.4,eye:1.12},think:{t:'Analisando',i:'∴',glow:1.05,flow:.42,net:1.12,gap:1.1,eye:.86},
 run:{t:'Executando',i:'▸',glow:1.1,flow:.58,net:1.15,gap:1.3,eye:.96},speak:{t:'Falando',i:'◎',glow:1.35,flow:.2,net:.7,gap:2.1,eye:1.08},
 learn:{t:'Aprendizado registrado',i:'✦',c:hex('#c2b6ff'),glow:1.2,flow:.5,net:1.2,gap:1.6,eye:1.05},wait:{t:'Aguardando você',i:'?',c:hex('#f7c76a'),glow:1.1,flow:.05,net:.85,gap:.8,eye:1.1},
 done:{t:'Concluído',i:'✓',c:hex('#65d9ad'),glow:1.45,flow:.3,net:1.15,gap:1.2,eye:1.1},fail:{t:'Falhou',i:'!',c:hex('#ff9f9f'),glow:.9,flow:.03,net:.75,gap:.3,eye:.74}};

/* quality ladder: resolution, and how much of the ambient net is painted. With the background painted once, a frame costs little,
   so the first steps are the sharp ones */
const LEVELS=[{r:2,n:1},{r:1.5,n:1},{r:1.25,n:.85},{r:1,n:.7},{r:.85,n:.5},{r:.7,n:.4}],DUST=1500,CLUSTERS={project:[-.68,.46,.30],ai:[.62,.52,.34],auto:[-.70,-.42,.34],time:[.70,-.46,.36],app:[-.06,-.60,.60],alert:[-.04,.66,.56],info:[.44,.02,.74],cmd:[-.74,.03,.42]};
const TITLE={project:'PROJETOS',ai:'INTELIGÊNCIAS',auto:'AUTOMAÇÕES',time:'AGENDA',app:'APLICATIVOS',alert:'ATENÇÃO',info:'CONCLUÍDAS',cmd:'COMANDOS'};
const GROUP={project:'Projetos',ai:'Inteligências e agentes',auto:'Automações',time:'Agenda e tarefas',app:'Aplicativos e páginas',alert:'Atenção',info:'Concluídas',cmd:'Comandos'};
/* ---------- what each interactive star is ----------
   Ten kinds. The colour stays the one of its group (Ajustes › Sinapses); the kind has its own mark, drawn around the star and
   again before its name, so it never depends on colour alone. A source may say the kind itself (field "kind"). */
const KINDS=[['projeto','Projeto'],['agente','Agente'],['ferramenta','Ferramenta'],['modelo','Modelo de IA'],['skill','Skill'],['tarefa','Tarefa'],['processo','Processo'],['memoria','Memória'],['integracao','Integração'],['comando','Comando']],KIND_I=Object.fromEntries(KINDS.map((k,i)=>[k[0],i]));
function kindOf(s){if(s.kind&&KIND_I[s.kind]!==undefined)return s.kind;const k=String(s.key||''),id=k.slice(k.indexOf(':')+1),lab=String(s.label||''),
  mission=()=>((window.NXmissions&&NXmissions.state&&NXmissions.state.missions)||[]).some(m=>'m'+m.id===id)||/^Claude · |^Autorizar: /.test(lab),media=/^(Imagem|Vídeo): /.test(lab);
 switch(s.cat){case'cmd':return'comando';case'project':return'projeto';case'auto':return'processo';case'time':return'tarefa';
  case'ai':return id==='agora'||media?'processo':mission()?'agente':'modelo';
  case'app':return id==='uso'?'integracao':'ferramenta';
  case'alert':return id==='tela'?'integracao':media?'processo':'agente';
  case'info':return media?'processo':'tarefa';default:return'tarefa'}}
/* state and action in words, for the label, the list and the screen reader: what it is, how it is and what a touch does */
function stateOf(s){const l=+s.live||0;return l>=1?'em andamento':l>=.3?'ativo':l<=.05?'desligado':'disponível'}
function actionOf(s){const k=String(s.key||''),id=k.slice(k.indexOf(':')+1),kd=kindOf(s);
 if(k==='time:novo')return'Toque para agendar uma ação';if(s.cat==='time'&&id[0]==='s')return'Toque para editar a ação agendada';if(s.cat==='time')return'Toque para ver o compromisso';
 if(kd==='comando')return'Toque para ver os passos do comando';if(kd==='modelo')return'Toque para ver a conexão';if(id==='uso')return'Toque para liberar o acesso ao uso';if(id==='tela')return'Toque para abrir os Ajustes';
 if(s.cat==='alert'&&/^Autorizar: /.test(String(s.label||'')))return'Toque para autorizar ou recusar';if(kd==='agente'||s.cat==='info'&&kd==='tarefa')return'Toque para abrir a missão';
 if(s.cat==='app')return(window.NXui&&NXui.pages||[]).some(p=>'p'+p[0]===id)?'Toque para ver e abrir a página':'Toque para abrir ou fechar o aplicativo';return'Toque para ver os detalhes'}
function describe(s){const kd=kindOf(s);return{name:String(s.label||''),kind:kd,kindName:KINDS[KIND_I[kd]][1],group:GROUP[s.cat]||'',state:stateOf(s),action:actionOf(s),
 get text(){return this.name+'. '+this.kindName+', grupo '+this.group+'. '+this.state[0].toUpperCase()+this.state.slice(1)+'. '+this.action+'.'}}}
/* the mark of each kind as a small path (24 x 24), for the name labels and the list; the star draws the same idea on the card */
const GLYPH={projeto:'M12 3 21 12 12 21 3 12Z M12 1v3M12 20v3M1 12h3M20 12h3',agente:'M12 3 21 12 12 21 3 12Z M12 7 17 12 12 17 7 12Z',ferramenta:'M4 9V4h5M15 4h5v5M20 15v5h-5M9 20H4v-5',modelo:'M12 12m-8 0a8 8 0 1 0 16 0a8 8 0 1 0-16 0M12 9 15 12 12 15 9 12Z',
 skill:'M12 2v6M12 16v6M2 12h6M16 12h6M12 9 15 12 12 15 9 12Z',tarefa:'M5 12l4 4 10-10M5 20h14',processo:'M6 6h.01M18 6h.01M6 18h.01M18 18h.01M12 8 16 12 12 16 8 12Z',memoria:'M4 13a8 8 0 0 1 16 0M12 10 15 13 12 16 9 13Z',integracao:'M3 12h5M16 12h5M3 12m-1 0h.01M21 12h.01M12 8 16 12 12 16 8 12Z',comando:'M9 5l7 7-7 7M4 5l7 7-7 7'};

window.NXScene=(()=>{
 let gl=null,canvas,wrap,planet,NX,P={},buf={},atlasT=null,ready=false,ok=false;
 let surf=[],order=new Map(),links=0,ambient={},ambFull=0,texts=0,back=null,inst=null,field=null,star=null,atlasQ=0,made=0,draws=0,lastDraws=0,netT=0,netOff=0,painted=false;
 let cool=0,coolT=0; // green and blue of the star while she thinks or works
 let raf=0,last=0,T=0,flow=0,vs=16.7,active=true,mode='auto',level=1,div=1,touchAt=0,still=false;
 let win=[],slow=0,good=0,retry=0,patience=30000,js=0,jsN=0,frames=0,fpsAt=0,fps=0,gpuMs=null,q=null,query=null,startAt=0,bench=null;
 let open=0,openTo=0,openV=0,pinch=null,rip=[0,0,-9,0],region=null,regionAt=0,cam={x:0,y:0,z:1,tx:0,ty:0,tz:1,until:0},bgOnly=false,par=[0,0],peek=-1; // peek: how much of the home shows behind a page being pinched away, 0..1; -1 when no page is
 let lookX=0,lookY=0,lookTX=0,lookTY=0,focX=0,focY=0,focTX=0,focTY=0,focUntil=0,blink=0,blinkAt=2.2,blinkT=-1,twice=false,flash=0,flashEnd=0;
 let cur={glow:.62,net:.78,gap:0,eye:.94,flow:.07},tint=[1,.42,.34],tintK=0,shine=0,level_=0,voice={v:0,at:-9},env=null,talks={},stateNow='rest',hold=null;
 const now=()=>performance.now(),clamp=(x,a,b)=>Math.max(a,Math.min(b,x)),mixTo=(a,b,k)=>a+(b-a)*k;
 const sh=(type,s)=>{const x=gl.createShader(type);gl.shaderSource(x,s);gl.compileShader(x);if(!gl.getShaderParameter(x,gl.COMPILE_STATUS)&&!gl.isContextLost())throw Error(gl.getShaderInfoLog(x)+s.slice(0,160));return x};
 function prog(v,f,attrs,unis){const p=gl.createProgram();gl.attachShader(p,sh(gl.VERTEX_SHADER,v));gl.attachShader(p,sh(gl.FRAGMENT_SHADER,f));attrs.forEach((a,i)=>gl.bindAttribLocation(p,i,a));gl.linkProgram(p);
  if(!gl.getProgramParameter(p,gl.LINK_STATUS)&&!gl.isContextLost())throw Error(gl.getProgramInfoLog(p));const u={};unis.forEach(n=>u[n]=gl.getUniformLocation(p,n));return{p,u}}
 const make=(data,use=gl.STATIC_DRAW)=>{const b=gl.createBuffer();gl.bindBuffer(gl.ARRAY_BUFFER,b);gl.bufferData(gl.ARRAY_BUFFER,data,use);return b};
 /* n strips of the shared template, 'size' floats of instance data each */
 function strips(tpl,verts,data,size,count){if(!count)return;const X=inst,F=gl.FLOAT,m=size/(size===2?2:4),per=size===2?2:4;gl.bindBuffer(gl.ARRAY_BUFFER,tpl);attr([[2,0]],8);for(let i=1;i<=m;i++)gl.enableVertexAttribArray(i);on=m+1;gl.bindBuffer(gl.ARRAY_BUFFER,data);for(let i=0;i<m;i++){gl.vertexAttribPointer(i+1,per,F,false,size*4,i*16);X.vertexAttribDivisorANGLE(i+1,1)}
  draws++;X.drawArraysInstancedANGLE(gl.TRIANGLE_STRIP,0,verts,count);for(let i=1;i<=m;i++)X.vertexAttribDivisorANGLE(i,0)}
 const strip=n=>{const v=[];for(let i=0;i<=n;i++)v.push(i/n,-1,i/n,1);return new Float32Array(v)};
 let on=0;function attr(list,stride){const n=list.length;for(let i=n;i<on;i++)gl.disableVertexAttribArray(i);for(let i=on;i<n;i++)gl.enableVertexAttribArray(i);on=n;list.forEach(([size,o],i)=>gl.vertexAttribPointer(i,size,gl.FLOAT,false,stride,o))}

 /* ---------- the net: built once, neighbours found through a spatial grid (never all against all) ---------- */
 let seed=20261229;const rnd=()=>{seed=(Math.imul(seed,1664525)+1013904223)>>>0;return seed/4294967296},gauss=()=>(rnd()+rnd()+rnd()+rnd()-2)*.86;
 const SEG=10,curve=(v,a,b,ph,bend,kind,c)=>v.push(...a,...b,ph,bend,kind,0,...c);
 function net(){
  seed=20261229;const cs=Object.values(CLUSTERS),extra=Array.from({length:9},()=>[(rnd()*2-1)*1.05,(rnd()*2-1)*.86,(rnd()*2-1)*.9]),cores=cs.concat(extra),pts=[];
  for(let i=0;i<DUST;i++){const u=rnd();let p;if(u<.60){const c=cores[(rnd()*cores.length)|0],s=.11+rnd()*.17;p=[c[0]+gauss()*s*1.25,c[1]+gauss()*s,c[2]+gauss()*s*1.2]}
   else if(u<.80){const a=cores[(rnd()*cores.length)|0],b=cores[(rnd()*cores.length)|0],t=rnd(),w=Math.sin(t*3.14)*.16;p=[0,1,2].map(k=>a[k]+(b[k]-a[k])*t+gauss()*.035+w*(k===1?1:.4))}
   else p=[(rnd()*2-1)*1.32,(rnd()*2-1)*1.12,(rnd()*2-1)*1.05];pts.push([...p,rnd(),rnd(),.55+rnd()*.85,rnd(),0])}
  const cell=.16,grid=new Map(),key=(x,y,z)=>x+','+y+','+z,at=p=>[0,1,2].map(k=>Math.floor(p[k]/cell));pts.forEach((p,i)=>{const k=key(...at(p));grid.has(k)?grid.get(k).push(i):grid.set(k,[i])});
  const v=[],done=new Set(),dim=[.957,.961,.949,.44],warm=[1,.42,.34,.60],cool=[.55,.77,1,.36],tone=()=>{const u=rnd();return u<.34?warm:u<.43?cool:dim};
  const near=(p,i,far)=>{const[x,y,z]=at(p),R=Math.ceil(far/cell),o=[];for(let a=-R;a<=R;a++)for(let b=-R;b<=R;b++)for(let c=-R;c<=R;c++)for(const j of grid.get(key(x+a,y+b,z+c))||[])if(j!==i){const d=Math.hypot(p[0]-pts[j][0],p[1]-pts[j][1],p[2]-pts[j][2]);if(d<far&&d>.03)o.push([d,j])}return o.sort((a,b)=>a[0]-b[0])};
  const P4=p=>p.slice(0,4),join=(i,j,bend,c)=>{const k=Math.min(i,j)*4096+Math.max(i,j);if(i===j||done.has(k))return;done.add(k);curve(v,P4(pts[i]),P4(pts[j]),rnd(),(rnd()-.5)*bend,0,c)};
  // hubs: bright cells whose dendrites reach the neighbourhood; axons link one hub to the next and a few reach the pupil
  const hubs=[];for(let i=0;i<DUST&&hubs.length<34;i++)if(hubs.every(h=>Math.hypot(pts[i][0]-pts[h][0],pts[i][1]-pts[h][1],pts[i][2]-pts[h][2])>.27))hubs.push(i);
  for(const h of hubs){pts[h][4]=.97;pts[h][5]=1.25;pts[h][6]=rnd()<.6?.7:.2;const c=tone(),n=near(pts[h],h,.42);for(let m=0;m<13&&m*3<n.length;m++)join(h,n[m*3][1],.75,rnd()<.7?c:dim)}
  hubs.forEach((h,i)=>{const o=hubs.filter(x=>x!==h).sort((a,b)=>Math.hypot(...[0,1,2].map(k=>pts[a][k]-pts[h][k]))-Math.hypot(...[0,1,2].map(k=>pts[b][k]-pts[h][k])));for(const j of o.slice(0,3))join(h,j,.5,[1,.42,.34,.42]);join(h,o[5+i%7],.6,[.957,.961,.949,.24]);if(i%4===0)curve(v,P4(pts[h]),[0,0,0,-1],rnd(),(rnd()-.5)*.5,0,[1,.42,.34,.36])});
  for(let i=0;i<pts.length;i++)if(i%5<3)for(const[,j]of near(pts[i],i,.21).slice(0,i%4?1:2))join(i,j,.55,tone());
  for(let i=pts.length-1;i>0;i--){const j=(rnd()*(i+1))|0;[pts[i],pts[j]]=[pts[j],pts[i]]} // half the net is still a whole net
  {const n=v.length/16,o=new Array(n).fill(0).map((_,i)=>i);for(let i=n-1;i>0;i--){const j=(rnd()*(i+1))|0;[o[i],o[j]]=[o[j],o[i]]}const w=o.flatMap(i=>v.slice(i*16,(i+1)*16));v.length=0;for(const x of w)v.push(x)}
  ambFull=v.length/16;ambient={dust:new Float32Array(pts.flat()),line:new Float32Array(v)};
 }
 function build(){
  ready=false;const NU=['rot','box','ext','tm','rip','opn','side'];
  inst=gl.getExtension('ANGLE_instanced_arrays');if(!inst)throw Error('sem instanciamento');
  P={sky:prog(VS_QUAD,FS_SKY,['p'],['v','u']),star:prog(VS_STAR,FS_STAR,['s','o'],['v','u']),dust:prog(VS_DUST,FS_DUST,['a','b'],NU),line:prog(VS_LINE,FS_LINE,['s0','a','b','k','c'],NU.concat('flow')),node:prog(VS_NODE,FS_NODE,['a','d','c'],NU),text:prog(VS_TEXT,FS_TEXT,['a','o','c','l'],NU.concat('atlas','vis','dir')),
   lens:prog(VS_SOLID,FS_LENS,['p','n','m'],['rm','box','mv','sc','eye','k']),glow:prog(VS_GLOW,FS_GLOW,['p'],['box','g','c']),aura:prog(VS_GLOW,FS_AURA,['p'],['box','g','m','k']),blit:prog(VS_QUAD,FS_BLIT,['p'],['m'])};
  const L=lens();if(!ambient.dust)net();
  buf={quad:make(new Float32Array([-1,-1,1,-1,-1,1,1,1])),dust:make(ambient.dust),line:make(ambient.line),half:L.map(x=>({b:make(x),n:x.length/7})),strip:make(strip(SEG)),node:gl.createBuffer(),link:gl.createBuffer(),text:gl.createBuffer()};
  buf.stars=make(starfield());
  field=gl.createTexture();gl.bindTexture(gl.TEXTURE_2D,field);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,128,128,0,gl.RGBA,gl.UNSIGNED_BYTE,auraLight());param();
  star=window.ONIRAstar?ONIRAstar.build(gl,prog,make):null;on=8; // the star's own mesh and pictures, also made once; every attribute is set again from here
  attr([],0);
  atlasT=null;back=null;atlasQ=0;q=gl.getExtension('EXT_disjoint_timer_query');query=null;gl.enable(gl.BLEND);pack();
  count();ready=true;planet.classList.add('globe-ready');wake();
 }
/* what the card receives after the start: the fluidity test watches that nothing is made again on each frame */
 function count(){if(gl.counted)return;gl.counted=true;for(const f of['texImage2D','bufferData'])if(gl[f]){const o=gl[f].bind(gl);gl[f]=(...a)=>{made++;return o(...a)}}const d=gl.drawArrays.bind(gl);gl.drawArrays=(...a)=>{draws++;d(...a)}}
 /* the picture of the background: the same size as the canvas, painted only when something in it changes */
 function canvasOf(W,H){if(back&&back.w===W&&back.h===H)return;if(back){gl.deleteTexture(back.t);gl.deleteFramebuffer(back.f)}
  back={w:W,h:H,key:'',t:gl.createTexture(),f:gl.createFramebuffer()};gl.bindTexture(gl.TEXTURE_2D,back.t);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,W,H,0,gl.RGBA,gl.UNSIGNED_BYTE,null);param();
  gl.bindFramebuffer(gl.FRAMEBUFFER,back.f);gl.framebufferTexture2D(gl.FRAMEBUFFER,gl.COLOR_ATTACHMENT0,gl.TEXTURE_2D,back.t,0);gl.bindFramebuffer(gl.FRAMEBUFFER,null)}
 const param=()=>{const t=gl.TEXTURE_2D;gl.texParameteri(t,gl.TEXTURE_MIN_FILTER,gl.LINEAR);gl.texParameteri(t,gl.TEXTURE_MAG_FILTER,gl.LINEAR);gl.texParameteri(t,gl.TEXTURE_WRAP_S,gl.CLAMP_TO_EDGE);gl.texParameteri(t,gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE)};

 /* ---------- functional synapses ---------- */
 const seat=new Map();
 function settle(list){ // every activity keeps its place inside its group while it exists
  const used={};for(const k of[...seat.keys()])if(!list.some(s=>s.key===k))seat.delete(k);
  for(const s of list){const c=s.cat;used[c]=used[c]||new Set();if(seat.has(s.key))used[c].add(seat.get(s.key))}
  for(const s of list){if(!seat.has(s.key)){let i=0;while(used[s.cat].has(i))i++;used[s.cat].add(i);seat.set(s.key,i)}
   const i=seat.get(s.key),c=CLUSTERS[s.cat]||CLUSTERS.info,row=i%7,col=(i/7)|0,odd=row%2?1:-1,j=Math.sin(i*12.9+c[0]*7)*.5,p=[c[0]+odd*(.075+.03*j)+(col?(col%2?1:-1)*Math.ceil(col/2)*.27:0),c[1]+odd*((row+1)>>1)*.112+(col%2)*.045,c[2]+j*.16],l=Math.hypot(...p);s.pos=p;const cq=Math.cos(.7),sq=Math.sin(.7);s.d=[(p[0]*cq-p[2]*sq)/l,p[1]/l,(p[0]*sq+p[2]*cq)/l]; /* facing a synapse brings it to the free side, never behind the symbol */
   s.sd=(i*.37+.11)%1}
 }
 const rgb=s=>s.c.map(x=>x/255),nrow=s=>[...s.pos,s.sd,s.live||0,s.end||0,s.s*.92,KIND_I[kindOf(s)]+1,...rgb(s),1];
 /* a relation is drawn only when the data has it: a mission belongs to its project; the rest only shows its group */
 function relations(){const out=[],by=new Map(surf.map(s=>[s.key,s])),M=window.NXmissions&&NXmissions.state;if(M)for(const m of M.missions||[]){const p=(M.projects||[]).find(p=>p.name===m.project),a=p&&by.get('project:'+p.id);if(a)for(const k of['ai:m','alert:m','info:m']){const b=by.get(k+m.id);if(b)out.push([a,b,Math.max(a.live,b.live)>.5])}}
  const now_=by.get('ai:agora');if(now_)for(const s of surf)if(s!==now_&&s.cat==='ai'&&s.live>=1)out.push([now_,s,true]);return out}
 function pack(){
  if(!gl||!buf.node)return;gl.bindBuffer(gl.ARRAY_BUFFER,buf.node);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(surf.flatMap(nrow)),gl.DYNAMIC_DRAW);
  const v=[],P4=s=>[...s.pos,s.sd];for(const s of surf){const c=CLUSTERS[s.cat]||CLUSTERS.info,col=rgb(s);curve(v,P4(s),[...c,.5],s.sd,.16*(s.sd>.5?1:-1),s.live>.5?2:1,[...col,s.live>.5?1.3:.62])}
  const cats=[...new Set(surf.map(s=>s.cat))];for(const k of cats){const c=CLUSTERS[k]||CLUSTERS.info,m=surf.find(s=>s.cat===k),busy=surf.some(s=>s.cat===k&&s.live>.5);curve(v,[...c,.5],[0,0,0,-1],c[0]+1,.13*(c[0]>0?1:-1),busy?2:1,[...rgb(m),busy?1.2:.5])}
  for(const[a,b,l]of relations())curve(v,P4(a),P4(b),.3,.06,l?2:1,[...rgb(b),l?1.5:.8]);
  links=v.length/16;gl.bindBuffer(gl.ARRAY_BUFFER,buf.link);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(v),gl.DYNAMIC_DRAW);atlasQ=0;
 }
 /* names: drawn once into a small texture, redrawn only when a name or the resolution changes. Each one sits on a dark plate,
    with the mark of its kind in the colour of its group and the name in Mineral: legible over any part of the net (AA) */
 let labs=[];const VIS=new Float32Array(64),VIST=new Float32Array(64),DIR=new Float32Array(64);
 function atlas(k){
  atlasQ=k;const named=surf.filter(s=>s.label).slice(0,48),cats=[...new Set(surf.map(s=>s.cat))].slice(0,15),H=INK.h,W=330,rows=Math.max(1,named.length+cats.length),c=document.createElement('canvas');c.width=Math.ceil(W*k);c.height=Math.ceil(H*rows*k);const g=c.getContext('2d');g.scale(k,k);g.textBaseline='middle';const v=[];labs=[];VIS.fill(0);
  const plate=(i,w)=>{const y=H*i+1,h=H-2,r=h/2;g.fillStyle='rgba(0,0,0,'+INK.plateAlpha+')';g.beginPath();g.moveTo(r,y);g.lineTo(w-r,y);g.arc(w-r,y+r,r,-Math.PI/2,Math.PI/2);g.lineTo(r,y+h);g.arc(r,y+r,r,Math.PI/2,Math.PI*1.5);g.closePath();g.fill()};
  const icon=(i,d,x,sz=14)=>{g.save();g.translate(x,H*i+H/2-sz/2);g.scale(sz/24,sz/24);g.strokeStyle='#0f0';g.lineWidth=2.8;g.lineCap='round';g.lineJoin='round';g.stroke(new Path2D(d));g.restore()};
  const put=(i,w,x,y,p,col)=>{const u=w/W,a=i/rows,b=(i+1)/rows;for(const e of[[x,y,0,a],[x+w,y,u,a],[x,y+H,0,b],[x,y+H,0,b],[x+w,y,u,a],[x+w,y+H,u,b]])v.push(...p,...e,...col,i+w/1000)};
  named.forEach((s,i)=>{const t=s.label.length>27?s.label.slice(0,26)+'…':s.label,kd=kindOf(s);g.font='500 13px Inter,system-ui';const w=Math.min(W-2,Math.ceil(g.measureText(t).width)+40);
   plate(i,w);icon(i,GLYPH[kd],8);g.fillStyle='#f00';g.fillText(t,28,H*i+H/2+.5);
   const left=s.pos[0]<(CLUSTERS[s.cat]||CLUSTERS.info)[0]-.01;put(i,w,12,-H/2,[...s.pos,s.sd],[...rgb(s),1]);labs.push({i,s,key:s.key,w,left})});
  cats.forEach((k_,j)=>{const i=named.length+j,p=CLUSTERS[k_]||CLUSTERS.info,m=surf.find(s=>s.cat===k_),n=surf.filter(s=>s.cat===k_).length;g.font='700 11px Inter,system-ui';try{g.letterSpacing='1.6px'}catch(_){}const t=(TITLE[k_]||'')+'  '+n,w=Math.min(W-2,Math.ceil(g.measureText(t).width)+34);
   plate(i,w);icon(i,'M12 5 19 12 12 19 5 12Z',8,12);g.fillStyle='#f00';g.fillText(t,24,H*i+H/2+.5);try{g.letterSpacing='0px'}catch(_){}
   const oy=-H/2-30-(Math.min(7,n)>>1)*29;put(i,w,-w/2,oy,[...p,.5],[...rgb(m),2]);labs.push({i,title:true,cat:k_,p,w,oy})});
  texts=v.length/13;gl.bindBuffer(gl.ARRAY_BUFFER,buf.text);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(v),gl.STATIC_DRAW);if(!atlasT)atlasT=gl.createTexture();gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,atlasT);gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL,true);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,c);gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL,false);param();
  layAt=0;
 }

 /* ---------- where each name goes: progressive by zoom, never on top of another name, a star or the interface ----------
    Worked out on the processor 2 to 10 times a second, only from numbers the scene already has; the card only receives 64 numbers. */
 let layAt=0,obst=[],obstAt=0,sel=null;
 const meet=(a,b)=>a[0]<b[2]&&b[0]<a[2]&&a[1]<b[3]&&b[1]<a[3];
 function obstacles(t){if(t-obstAt<1000)return obst;obstAt=t;obst=[];for(const q of['.topbar','#oniTools','#cmd','#nxOrb','#nxBell','#oniList:not([hidden])']){const e=document.querySelector(q);if(!e)continue;const r=e.getBoundingClientRect();if(r.width>0&&r.height>0)obst.push([r.left-4,r.top-4,r.right+4,r.bottom+4])}return obst}
 /* the same numbers as the shader, for any point of the net (sd: its sway) */
 function project(p,sd,L){const cy=Math.cos(L.y),sy=Math.sin(L.y),cp=Math.cos(L.p),sp=Math.sin(L.p),f=sd*6.2832,w=[Math.sin(T*.27+f),Math.sin(T*.23+f*2.3),Math.cos(T*.21+f*1.7)].map(x=>x*.0091),x=p[0]+w[0],y=p[1]+w[1],z=p[2]+w[2],ax=cy*x+sy*z,az=cy*z-sy*x,ny=cp*y-sp*az,nz=sp*y+cp*az,k=2.4/(2.4-nz*L.z);
  const dx=L.zoom*k*ax*L.w,px=L.side?Math.sign(dx||1)*Math.sqrt(dx*dx+L.side*L.side):dx;return{x:(L.ox+px)/L.k+boxW/2,y:boxH/2-(L.oy+L.zoom*k*ny*L.h)/L.k,front:az/(Math.hypot(x,z)||1)>-.62,depth:nz}}
 const ZOOM_ALL=1.35,ZOOM_TITLES=1.6;
 function layout(t){
  layAt=t;const L=last_;VIST.fill(0);if(!L||!labs.length||peek>=0)return;const e=L.e,open_=e>.5,Z=L.zoom,ob=obstacles(t).slice(),c=core(),m=6;
  {const r=open_?Math.max(26,c.r*.2):c.r;ob.push([c.x-r,c.y-r,c.x+r,c.y+r])} // the symbol: whole at home, the small star with the net open
  const pts=api.surface(),by=new Map(pts.map(p=>[p.key,p])),dots=pts.filter(p=>p.front).map(p=>[p.x-9,p.y-9,p.x+9,p.y+9,p.key]),cand=[];
  let lively=null;if(!open_){let n=0;lively=new Set(labs.filter(b=>!b.title&&b.s.show&&b.s.live>=.3).sort((a,b)=>b.s.live-a.s.live).filter(()=>n++<(boxW<720?0:4)).map(b=>b.key))}
  for(const b of labs){
   if(b.title){if(!open_||Z>=ZOOM_TITLES)continue;const p=project(b.p,.5,L);if(p.depth<-.2)continue;cand.push({b,pri:250,rects:[[p.x-b.w/2,p.y+b.oy,p.x+b.w/2,p.y+b.oy+INK.h]]});continue}
   const p=by.get(b.key);if(!p||!p.front||p.depth<.1)continue;const s=b.s,mine=b.key===sel;
   if(!mine&&(open_?Z<ZOOM_ALL&&!(s.show||s.live>=.3):!lively.has(b.key)))continue;
   const h=INK.h/2,r=[p.x+12,p.y-h,p.x+12+b.w,p.y+h],l=[p.x-12-b.w,p.y-h,p.x-12,p.y+h],up=[p.x-b.w/2,p.y-27-h,p.x+b.w/2,p.y-27+h],dn=[p.x-b.w/2,p.y+27-h,p.x+b.w/2,p.y+27+h],left=open_?b.left:p.x<c.x;
   cand.push({b,pri:(mine?1e4:0)+(s.live>=1?400:0)+(s.show?200:0)+100*(+s.live||0)+p.depth*10,rects:left?[l,r,up,dn]:[r,l,up,dn],dirs:left?[1,0,2,3]:[0,1,2,3]})}
  cand.sort((a,b)=>b.pri-a.pri);const placed=[];
  for(const q of cand){q.b.rect=null;for(let j=0;j<q.rects.length;j++){const R=q.rects[j];if(R[0]<m||R[2]>boxW-m||R[1]<m||R[3]>boxH-m)continue;if(ob.some(o=>meet(o,R))||placed.some(o=>meet(o,R))||dots.some(o=>o[4]!==q.b.key&&meet(o,R)))continue;
   placed.push(R);VIST[q.b.i]=1;const d=q.dirs?q.dirs[j]:0;if(DIR[q.b.i]!==d){if(VIS[q.b.i]>.05)VIS[q.b.i]=0;DIR[q.b.i]=d}q.b.rect=R;break}}
 }
 /* a name that changes place fades in again from where it goes; it never slides across other things */
 function fadeLabels(dt){const k=still?1:1-Math.exp(-14*dt);for(let i=0;i<64;i++){const d=VIST[i]-VIS[i];if(d){VIS[i]=Math.abs(d)<.01?VIST[i]:VIS[i]+d*k}}}

 /* ---------- framing: the free part of the screen, from what the interface really occupies ---------- */
 /* The symbol has one place: the centre. Cards, answers, notifications and dialogs pass over it, so none of them takes part in this
    calculation, and neither do the captions that make the command bar grow. Only the size of the screen does. */
 function free(){const top=document.querySelector('.topbar'),bar=parseFloat(document.body.style.getPropertyValue('--bar0'))||150;return{l:16,t:(top?top.offsetTop+top.offsetHeight:50)+4,r:boxW-16,b:boxH-bar-6}}
 let boxW=0,boxH=0,home={x:0,y:0,r:100},fr={x:0,y:0,w:100,h:100},want=null;
 const typing=()=>{const a=document.activeElement;return!!a&&/^(TEXTAREA|INPUT|SELECT)$/.test(a.tagName)};
 function measure(force){
  // the keyboard takes height away for a moment: the canvas is not resized for that
  const W=innerWidth,H=innerHeight;if(W!==boxW||H>boxH||force||!typing()&&H!==boxH){if(W!==boxW||H!==boxH){boxW=W;boxH=H;canvas.style.width=W+'px';canvas.style.height=H+'px'}}
  if(NX.view==='universe'&&H===boxH){const b=wrap.getBoundingClientRect(),r=planet.clientWidth/2;if(r>60)home={x:b.left+b.width/2,y:b.top+b.height/2,r,W,H}}
  region=free();const w={x:(region.l+region.r)/2,y:(region.t+region.b)/2,w:(region.r-region.l)/2,h:(region.b-region.t)/2};if(!want||w.x!==want.x||w.y!==want.y||w.w!==want.w||w.h!==want.h){want=w;fr={...w}}}
 /* where the symbol is. If the tablet was turned while another page was open, the centre is worked out until the page returns */
 function core(){const e=ease(open),h=home.W&&home.W!==boxW?{x:boxW/2,y:want.y,r:Math.min(home.r,want.w*.8,want.h*.8)}:home;return{x:mixTo(h.x,fr.x,e),y:mixTo(h.y,fr.y,e),r:h.r,e}}
 const ease=x=>{x=clamp(x,0,1);return x*x*(3-2*x)};

 let forced=null;const tier=()=>LEVELS[forced!==null?forced:mode==='low'?3:mode==='high'?0:level],scale=()=>Math.min(window.devicePixelRatio||1,tier().r);
 const matrix=(yaw,pitch,roll=0)=>{const cy=Math.cos(yaw),sy=Math.sin(yaw),cp=Math.cos(pitch),sp=Math.sin(pitch),cr=Math.cos(roll),sr=Math.sin(roll);
  const a=[cy,sp*sy,-cp*sy,0,cp,sp,sy,-sp*cy,cp*cy]; // columns of Rx(pitch)*Ry(yaw)
  return roll?[a[0]*cr-a[1]*sr,a[0]*sr+a[1]*cr,a[2],a[3]*cr-a[4]*sr,a[3]*sr+a[4]*cr,a[5],a[6]*cr-a[7]*sr,a[6]*sr+a[7]*cr,a[8]]:a};

 /* ---------- closed or loose ----------
    d goes from 0 (the closed logo) to 1 (loose in orbit) on a critically damped spring, from wherever it is now, so turning
    back in the middle never jumps. Loose only at rest, after a moment of calm; anything she does closes it. */
 const dock={d:0,v:0,to:0,calm:0,tau:0,off:0,roll:[0,0],forced:null};
 const CALM=2.5;
 function busyNow(){const n=window.NX||{};return!!(NX.listening&&!n.waiting||NX.talk||NX.speaking||NX.pending||n.asking||pinch||openTo>.01||open>.02||peek>=0||held()||!/^(rest|awake|listen)$/.test(stateNow))}
 function closed(){dock.d=dock.v=dock.calm=0;dock.to=0}
 function moor(dt){
  dock.calm=busyNow()?0:dock.calm+dt;
  if(dock.forced!==null){dock.d=dock.forced;dock.v=0;return}
  if(still){closed();return}
  const to=dock.calm>=CALM?1:0;
  if(to!==dock.to){dock.to=to;
   if(!to&&dock.d>.999){dock.off+=TURN*Math.round((angle(dock.tau)-dock.off-Math.PI)/TURN);for(const i of[0,1])dock.roll[i]+=TURN*Math.round((spin(dock.tau,i)-dock.roll[i])/TURN)} // closing from a full orbit: count the angles the short way
   if(to&&dock.d<.001){dock.off=angle(dock.tau)-Math.PI;for(const i of[0,1])dock.roll[i]=spin(dock.tau,i)}} // leaving the closed logo: the orbit starts exactly where the halves are
  dock.tau+=dt*PACE;const w=to?3.4:6.4,x=dock.d-to,e=Math.exp(-w*dt),c=(dock.v+w*x)*dt;dock.d=to+(x+c)*e;dock.v=(dock.v-w*c)*e;
  if(Math.abs(dock.d-to)<.0008&&Math.abs(dock.v)<.004){dock.d=to;dock.v=0}
 }
 /* ---------- the camera inside the net: zoom, pan, selection ----------
    cam.x and cam.y are CSS pixels (y upwards), cam.z the zoom. Targets (tx, ty, tz) move at once with the fingers and softly with buttons. */
 const ZMAX=3.2,lock={on:false,yaw:0,pitch:0,dy:0,dp:0,turn:false,ty:0,tp:0,then:null};
 const exploring=()=>openTo>.5&&(cam.tz>1.004||Math.abs(cam.tx)+Math.abs(cam.ty)>.5||!!sel);
 const view=o=>lock.on?{yaw:lock.yaw,pitch:lock.pitch}:{yaw:o.yaw+lock.dy,pitch:o.pitch+lock.dp};
 const camMoving=()=>lock.turn||Math.abs(cam.tz-cam.z)>.002||Math.abs(cam.tx-cam.x)+Math.abs(cam.ty-cam.y)>.3;
 function fence(){const lx=(cam.tz-1)*fr.w*1.25,ly=(cam.tz-1)*fr.h*1.15;cam.tx=clamp(cam.tx,-lx,lx);cam.ty=clamp(cam.ty,-ly,ly);if(cam.tz<1.004){cam.tz=1;cam.tx=cam.ty=0}}
 const notify=()=>{layAt=0;api.onCamera&&api.onCamera(api.camera);wake()};
 /* zoom about a point of the screen F (CSS px), from the camera b; mx, my: how far the fingers have travelled together */
 function zoomAbout(z,F,b,mx=0,my=0){const c=core(),q=clamp(z,1,ZMAX)/b.z;cam.tz=clamp(z,1,ZMAX);cam.tx=(F.x-c.x)-(F.x-c.x-b.x)*q+mx;cam.ty=(c.y-F.y)-(c.y-F.y-b.y)*q+my;fence()}
 function zoomStep(f,F){const c=core();zoomAbout(cam.tz*f,F||{x:c.x+cam.tx,y:c.y-cam.ty},{z:cam.tz,x:cam.tx,y:cam.ty});if(cam.tz===1)sel=null;notify()}
 /* a star behind the others is first turned to the front (the same way NXenergy.face turns the planet), then brought closer */
 function select(s){const p=api.surface().find(q=>q.key===s.key);if(!p)return false;sel=s.key;if(!lock.on){const v=view(NX.orbit);lock.on=true;lock.yaw=v.yaw;lock.pitch=v.pitch}
  if((!p.front||p.depth<.15)&&s.d&&!lock.then){const t=Math.atan2(-s.d[0],s.d[2]);lock.ty=t+TURN*Math.round((lock.yaw-t)/TURN);lock.tp=clamp(Math.atan2(s.d[1],Math.hypot(s.d[0],s.d[2])),-1.12,1.12);lock.turn=true;lock.then=s;cam.tz=clamp(Math.max(cam.tz,1.8),1,ZMAX);fence();notify();return true}const c=core(),z0=last_?last_.zoom:cam.z,z1=clamp(Math.max(cam.tz,1.8),1,ZMAX),q=z1/z0;
  cam.tx=-(p.x-c.x-cam.x)*q;cam.ty=(p.y-c.y+cam.y)*q-SEL_DY;cam.tz=z1;fence();notify();return true}
 /* the selected star keeps its light on (the same flare of a touch, held) until it is no longer selected */
 let marked=null;function mark(key){if(key===marked)return;const t=now()/1000,put=(k,v)=>{const i=surf.findIndex(s=>s.key===k);if(i<0)return;surf[i].end=v;if(gl&&buf.node){gl.bindBuffer(gl.ARRAY_BUFFER,buf.node);gl.bufferSubData(gl.ARRAY_BUFFER,i*48+20,new Float32Array([v]))}};if(marked)put(marked,t);if(key)put(key,t+86400);marked=key;wake()}
 const SEL_DY=92; // the selected star stops a little below the symbol, never under it
 function overview(){cam.tx=cam.ty=0;cam.tz=1;sel=null;notify()}
 const half=(i,d=dock.d,tau=dock.tau,q=angle(tau)-dock.off-Math.PI,roll=spin(tau,i)-dock.roll[i])=>orbit(i,tau,d,q,roll);
 let held=()=>false; // a finger dragging the symbol (set by the touch handlers)

 function draw(t,o){
  const k=scale(),W=Math.round(boxW*k),H=Math.round(boxH*k);if(!W||!H)return;if(canvas.width!==W||canvas.height!==H){canvas.width=W;canvas.height=H}
  const ink=Math.min(3,Math.max(2,Math.ceil((window.devicePixelRatio||1)*2)/1));if(atlasQ!==ink&&!bgOnly)atlas(ink); // names in at least double size, whatever the resolution of the scene
  const time=t/1000,Qt=tier(),c=core(),e=c.e,cx=(c.x-boxW/2)*k,cy=(boxH/2-c.y)*k;let timing=false;
  if(q&&!query&&frames%30===0){query=q.createQueryEXT();q.beginQueryEXT(q.TIME_ELAPSED_EXT,query);timing=true}
  gl.activeTexture(gl.TEXTURE0);const seen=peek<0?1:peek,home=bgOnly?0:seen,px=still?0:par[0],py=still?0:par[1],room=!bgOnly&&boxH>=430;
  const s=S[stateNow],R=c.r*k,w=mixTo(Math.min(c.r*1.72,Math.sqrt(Math.max(3600,(boxW/2-46)**2-(c.r*1.1)**2))),fr.w*.88,e)*k,h=mixTo(c.r*.98,fr.h*.80,e)*k,vw=view(o),y=vw.yaw%6.2831853,zoom=mixTo(1+(o.zoom-1)*.5,cam.z,e),ox=cx+cam.x*k*e,oy=cy+cam.y*k*e,sideX=e>.96?0:R*1.10*(1-e);
  const set=(p,vis,line,far)=>{gl.useProgram(p.p);const u=p.u,a=far?y+netOff:y;gl.uniform4f(u.rot,Math.cos(a),Math.sin(a),Math.cos(vw.pitch),Math.sin(vw.pitch));gl.uniform4f(u.box,W,H,ox,oy);gl.uniform4f(u.ext,w,h,mixTo(.62,.95,e),zoom);gl.uniform4f(u.tm,far?netT:T,time,k,0);gl.uniform4f(u.rip,(rip[0]-boxW/2)*k,(boxH/2-rip[1])*k,rip[2],rip[3]);gl.uniform4f(u.opn,e,vis,cur.net,line);gl.uniform2f(u.side,sideX,(fr.x+fr.w-boxW/2)*k)};
  const quiet=1-shine*.15;
  // sky, stars and the ambient net. At home and calm they are painted once and shown as one picture; a finger turning
  // the symbol moves the symbol and the synapses, never this picture. It comes alive to open the net and for the ripple of a touch
  const sky=()=>{gl.disable(gl.DEPTH_TEST);gl.disable(gl.BLEND);gl.useProgram(P.sky.p);gl.uniform4f(P.sky.u.v,boxW,boxH,k,0);gl.uniform4f(P.sky.u.u,home,0,px*home,py*home);gl.bindBuffer(gl.ARRAY_BUFFER,buf.quad);attr([[2,0]],8);gl.drawArrays(gl.TRIANGLE_STRIP,0,4);
   gl.enable(gl.BLEND);gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);gl.useProgram(P.star.p);gl.uniform4f(P.star.u.v,boxW,boxH,k,0);gl.uniform4f(P.star.u.u,0,0,px*home,py*home);gl.bindBuffer(gl.ARRAY_BUFFER,buf.stars);attr([[4,0],[1,16]],20);gl.drawArrays(gl.POINTS,0,340);
   if(!room||peek>=0)return;set(P.line,.20,.78*quiet,1);gl.uniform1f(P.line.u.flow,flow%1000);strips(buf.strip,SEG*2+2,buf.line,16,Math.floor(ambFull*Qt.n*mixTo(.55,1,e)));
   set(P.dust,.34,1,1);gl.bindBuffer(gl.ARRAY_BUFFER,buf.dust);attr([[4,0],[4,16]],32);gl.drawArrays(gl.POINTS,0,Math.floor(DUST*(.25+.75*Qt.n)*mixTo(.6,1,e)))};
  gl.viewport(0,0,W,H);gl.depthMask(true);gl.disable(gl.SCISSOR_TEST);
  painted=room&&peek<0&&e<.002&&!pinch&&time-rip[2]>1.6&&cur.net>.5;
  if(painted){canvasOf(W,H);const key=[Qt.n,boxW,boxH,c.x|0,c.y|0,c.r|0].join();
   if(back.key!==key){back.key=key;back.yaw=y+netOff;gl.bindFramebuffer(gl.FRAMEBUFFER,back.f);gl.viewport(0,0,W,H);sky();gl.bindFramebuffer(gl.FRAMEBUFFER,null)}
   netOff=wrap_(back.yaw-y); // the real net goes on from where the picture shows it
   gl.clear(gl.DEPTH_BUFFER_BIT|gl.COLOR_BUFFER_BIT);gl.disable(gl.DEPTH_TEST);gl.disable(gl.BLEND);gl.useProgram(P.blit.p);gl.bindTexture(gl.TEXTURE_2D,back.t);gl.uniform1i(P.blit.u.m,0);gl.bindBuffer(gl.ARRAY_BUFFER,buf.quad);attr([[2,0]],8);gl.drawArrays(gl.TRIANGLE_STRIP,0,4)}
  else{if(back)back.key='';gl.clearColor(.004,.012,.035,1);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);sky()}
  gl.enable(gl.BLEND);if(bgOnly||boxH<430){if(timing)q.endQueryEXT(q.TIME_ELAPSED_EXT);return} // keyboard open: there is no room for the symbol, only the living background stays
  gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);
  if(peek<0){if(links){set(P.line,.62,1.25*quiet);gl.uniform1f(P.line.u.flow,flow%1000);strips(buf.strip,SEG*2+2,buf.link,16,links)}
  if(surf.length){set(P.node,1,1);gl.bindBuffer(gl.ARRAY_BUFFER,buf.node);attr([[4,0],[4,16],[4,32]],48);gl.drawArrays(gl.POINTS,0,surf.length)}}
  // the eye: spectrum by default, functional colour while an important state lasts
  const u=T/34,a=spectrum(u),b=spectrum(u+.09),wave_=.5+.5*Math.sin(coolT*TURN*.32),wave2=.5+.5*Math.sin(coolT*TURN*.32-1.5);
  const c1=a.map((x,i)=>mixTo(mixTo(x,tint[i],tintK),mixTo(GREEN[i],BLUE[i],wave_),cool)),c2=b.map((x,i)=>mixTo(mixTo(x,tint[i]*.78,tintK),mixTo(GREEN[i],BLUE[i],wave2)*.72,cool));
  const small=mixTo(1,.40,e),unit=R/50*small,shut=still?0:blink;
  const lit=shine*(.94+.06*Math.sin(T*1.7))+level_*.55,glow=(cur.glow*(1+flash*.9)+lit*.55)*seen;
  // the warm light around the symbol; it turns with it and gives way to the pupil when the net is open
  const halo=lit*(1-clamp(e*3,0,1))*(1-dock.d)*seen;if(halo>.004){gl.useProgram(P.aura.p);gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,field);const U=P.aura.u;gl.uniform1i(U.m,0);gl.uniform4f(U.box,W,H,cx,cy);gl.uniform4f(U.g,0,0,R/50*AURA*Math.cos(lookX),R/50*AURA*Math.cos(lookY));gl.uniform4f(U.k,halo,.7+.5*lit,0,0);gl.bindBuffer(gl.ARRAY_BUFFER,buf.quad);attr([[2,0]],8);gl.blendFunc(gl.ONE,gl.ONE);gl.drawArrays(gl.TRIANGLE_STRIP,0,4)}
  // the star and the two halves of the lens: closed they are the logo, loose they go round the star; open, a door into the net
  const solid=[[3,0],[3,12],[1,24]],fade=1-clamp((e-.42)/.40,0,1),br=still?0:Math.sin(T*.55)*.35,d=dock.d;
  const pulse=1+cool*(.16+.18*Math.sin(coolT*TURN*.32+1)),turn=matrix(lookX,lookY);
  // the star turns with the finger and the sway exactly like the halves: it is the heart of the same body
  const sun=pass=>star&&ONIRAstar.draw(gl,star,attr,{box:[W,H,cx,cy],scale:unit,rm:turn,spin:T*.22,T,c1,c2,power:(.62+.34*Math.min(1.4,glow)+flash*.3)*pulse*seen,blink:shut,size:.92*(1+.05*(cur.eye-1)+.02*Math.sin(T*.9))*pulse**.35,alpha:seen,pass});
  const body=(BW,BH,X,Y,z)=>{ // the halves; z: how many times larger it is being drawn
   if(fade<=.004)return;gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);gl.useProgram(P.lens.p);const U=P.lens.u;gl.uniform4f(U.box,BW,BH,X,Y);gl.uniform3fv(U.eye,c1.map((x,i)=>mixTo([1,.36,.27][i],x,Math.min(1,.14+tintK*.8+cool*.7))));gl.uniform4f(U.k,lookX*1.6+Math.sin(T*.21)*.3,(.62+glow*.5*pulse)*(1-.45*d),fade,lit);
   for(const i of[0,1]){const side=i?1:-1,g=cur.gap+Math.max(0,br)+e*46,h=half(i),L=matrix(lookX+side*e*1.05,lookY+side*e*.10),R=d>0?mul(L,matrix(h.yaw,h.pitch,h.roll)):L,
     at=apply(L,h.p[0],h.p[1],h.p[2]),mid=apply(R,h.c[0]*h.s,h.c[1]*h.s,0),k=1-d;
    gl.uniform3f(U.sc,h.s,h.s,h.s);gl.uniformMatrix3fv(U.rm,false,R);gl.uniform4f(U.mv,at[0]-mid[0]+side*g*.90*k,at[1]-mid[1]+side*-g*.42*k,at[2]-mid[2]+e*150,R50*z);gl.bindBuffer(gl.ARRAY_BUFFER,buf.half[i].b);attr(solid,28);gl.drawArrays(gl.TRIANGLES,0,buf.half[i].n)}};
  const R50=R/50;
  // one body: core, halves and light in the same space, with depth, so a half passes in front of the star and behind it
  gl.enable(gl.DEPTH_TEST);gl.depthFunc(gl.LEQUAL);sun('core');body(W,H,cx,cy,1);gl.depthMask(false);sun('light');gl.depthMask(true);gl.disable(gl.DEPTH_TEST);
  if(texts&&peek<0){set(P.text,1,1);gl.uniform4fv(P.text.u.vis,VIS);gl.uniform4fv(P.text.u.dir,DIR);gl.uniform1i(P.text.u.atlas,0);gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,atlasT);gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);gl.bindBuffer(gl.ARRAY_BUFFER,buf.text);attr([[4,0],[4,16],[4,32],[1,48]],52);gl.drawArrays(gl.TRIANGLES,0,texts)}
  lastDraws=draws;draws=0;last_={ox,oy,w,h,side:sideX,zoom,k,y,p:vw.pitch,e,z:mixTo(.62,.95,e)};
  if(timing)q.endQueryEXT(q.TIME_ELAPSED_EXT);
  else if(query&&q.getQueryObjectEXT(query,q.QUERY_RESULT_AVAILABLE_EXT)){if(!gl.getParameter(q.GPU_DISJOINT_EXT))gpuMs=q.getQueryObjectEXT(query,q.QUERY_RESULT_EXT)/1e6;q.deleteQueryEXT(query);query=null}
 }
 let last_=null;

 /* ---------- state machine: only what the app confirms ---------- */
 function derive(t){
  if(hold&&t<hold.until)return hold.s;hold=null;const n=window.NX||{};
  if(NX.speaking)return'speak';if(n.asking)return'wait';if(NX.listening)return'listen';if(NX.pending)return api.step?'run':'think';
  return openTo>.5||t-touchAt<4200?'awake':'rest'}
 function heard(t){ // real loudness: the microphone while listening, the synthesiser while speaking. Without data the light only breathes.
  if(NX.speaking&&env&&env.t0){const i=(t-env.t0)/env.ms,a=env.v[Math.floor(i)];return a===undefined?0:a/100}
  return t-voice.at<420&&NX.listening?voice.v:0}
 function step(t,dt,real){
  const st=derive(t);if(st!==stateNow){stateNow=st;api.onState&&api.onState(st,S[st])}if(!NX.pending)api.step='';
  const s=S[st],k=still?1:1-Math.exp(-3.2*dt),k2=still?1:1-Math.exp(-2.1*dt);for(const p of['glow','net','gap','eye'])cur[p]=mixTo(cur[p],s[p],k);cur.flow=mixTo(cur.flow,s.flow,k);if(!still)flow+=cur.flow*dt;
  if(s.c)tint=tint.map((x,i)=>mixTo(x,s.c[i],s.c&&tintK<.05?1:k));tintK=mixTo(tintK,s.c?1:0,k2);
  // expansion: a critically damped spring, continuous with the fingers
  if(pinch)open=mixTo(open,openTo,1-Math.exp(-16*dt));else if(still){open=openTo;openV=0}else{const w=3.7;openV+=(w*w*(openTo-open)-2*w*openV)*dt;open=clamp(open+openV*dt,-.02,1.02);if(Math.abs(openTo-open)<.0006&&Math.abs(openV)<.002){open=openTo;openV=0}}
  // look: follows the finger, drifts at rest and always comes back to the approved front view
  const sway=still?0:1;const drag=NX.orbit.touching&&!pinch;if(!drag){lookTX*=Math.exp(-1.5*dt);lookTY*=Math.exp(-1.5*dt)}
  const wx=lookTX+sway*.26*Math.sin(T*.52),wy=lookTY+sway*.13*Math.sin(T*.37+1.2),kl=still?1:1-Math.exp(-(drag?18:5)*dt);lookX=mixTo(lookX,wx,kl);lookY=mixTo(lookY,wy,kl);
  if(t>focUntil&&!still){focUntil=t+1400+Math.random()*3200;focTX=(Math.random()-.5)*.7;focTY=(Math.random()-.5)*.4}const kf=1-Math.exp(-7*dt);focX=mixTo(focX,still?0:focTX,kf);focY=mixTo(focY,still?0:focTY,kf);
  if(!still){if(blinkT<0&&T>blinkAt){blinkT=0;twice=Math.random()<.16}if(blinkT>=0){blinkT+=dt;const d=.30,x=blinkT/d;blink=x<.38?ease(x/.38):x<.52?1:1-ease((x-.52)/.48);if(x>=1){blink=0;blinkT=-1;blinkAt=T+(twice?.12:(st==='listen'||st==='wait'?3.6:2.6)+Math.random()*4.2);}}}else blink=0;
  flash*=Math.exp(-2.6*dt);
  // green and blue while she thinks or works; comes and goes softly, at about one beat every three seconds
  const thinking=st==='think'||st==='run';cool=mixTo(cool,thinking?1:0,still?1:1-Math.exp(-4*real));if(cool<.003)cool=0;if(cool&&!still)coolT+=real;else if(!cool)coolT=0;
  // planet's own levels: 22% brighter with the voice chat on, 36% while it speaks
  const want_=NX.speaking?1:NX.listening||NX.talk?.62:0;shine=mixTo(shine,want_,1-Math.exp(-5*dt));if(shine<.004)shine=0;
  const v=heard(t);level_=mixTo(level_,v,1-Math.exp(-(v>level_?14:6)*dt));
  // exploring the net: the turn stops, so what is under the finger stays there; back at the overview it catches up softly
  const ex=exploring();if(ex&&!lock.on){const v=view(NX.orbit);lock.on=true;lock.yaw=v.yaw;lock.pitch=v.pitch}else if(!ex&&lock.on){const o=NX.orbit;lock.on=false;lock.dy=wrap_(lock.yaw-o.yaw);lock.dp=lock.pitch-o.pitch}
  if(lock.on&&lock.turn){const k=still?1:1-Math.exp(-6*dt);lock.yaw+=(lock.ty-lock.yaw)*k;lock.pitch+=(lock.tp-lock.pitch)*k;if(Math.abs(lock.ty-lock.yaw)+Math.abs(lock.tp-lock.pitch)<.004){lock.yaw=lock.ty;lock.pitch=lock.tp;lock.turn=false;const s=lock.then;if(s&&s.key===sel)requestAnimationFrame(()=>{select(s);lock.then=null});else lock.then=null}}
  if(!lock.on){lock.turn=false;lock.then=null;const kd=still?0:Math.exp(-2.4*dt);lock.dy*=kd;lock.dp*=kd;if(Math.abs(lock.dy)+Math.abs(lock.dp)<1e-4)lock.dy=lock.dp=0}
  for(const p of['x','y','z'])cam[p]=mixTo(cam[p],cam['t'+p],still?1:1-Math.exp(-6.5*dt));mark(sel);
  
 }

 /* quality follows the real frame time. A stumble (opening the app, a card arriving) is not a slow device: the decision uses
    the middle of the frames, and a lost step can always be won back, each time after a longer wait */
 const clampv=x=>Math.max(6,Math.min(20,x));
 function adapt(iv,t){
  if(mode!=='auto'||bench||t-startAt<1200||iv>1500||NX.view!=='universe'){win.length=0;return}
  win.push(iv);const total=win.reduce((a,b)=>a+b,0);if(win.length<45&&(total<900||win.length<5))return;const s=win.slice().sort((a,b)=>a-b),mid=s[s.length>>1],avg=total/win.length,target=vs*div;win=[];
  if(mid>target*1.5||avg>target*1.3){good=0;const far=mid>target*3?3:mid>target*1.9?2:0;if(far||++slow>=2){slow=0;retry=t+patience;patience=Math.min(6e5,patience*2);if(level<LEVELS.length-1)setLevel(Math.min(LEVELS.length-1,level+(far||1)));else if(div<2)div=2}}
  else{slow=0;if(++good>=10&&t>retry&&(level>1||div>1)){good=0;if(div>1)div=1;else setLevel(level-1)}}
 }
 const saved=()=>{try{const l=localStorage.getItem('onira-nitidez-2');return l!==null&&LEVELS[+l]?Math.min(+l,3):1}catch(_){return 1}};
 function setLevel(n){level=n;try{localStorage.setItem('onira-nitidez-2',String(n))}catch(_){}}
 function tick(t){
  raf=0;if(!active||covered||document.hidden||!ok||gl.isContextLost()||!ready){last=0;return}
  if(NX.view!=='universe'){closed()}
  if(NX.view!=='universe'&&peek<0){last=0;if(!bgOnly){bgOnly=true;draw(t,NX.orbit)}return}bgOnly=false;
  // the net open and calm (no finger for 3 s, camera still): 30 frames are enough for the slow pulses, and the card gets half the work
  const o=NX.orbit,busy=o.busy||NX.talk||NX.speaking||NX.pending||pinch||Math.abs(openTo-open)>.002||shine>.02||camMoving(),idle=mode==='low'||(!bench&&(t-touchAt>120000||open>.98&&openTo===1&&t-touchAt>3000)&&!busy),d=busy&&div<2&&mode!=='low'?1:Math.max(div,idle&&!o.touching?2:1);
  pace=d;if(last&&t-last<(d-.45)*vs){raf=requestAnimationFrame(tick);return}
  const iv=last?t-last:0;last=t;if(iv>4&&iv<vs*1.4)vs+=(clampv(iv)-vs)*.02;
  const a=now(),dt=iv?Math.min(.12,iv/1000):1/60;NX.stepMars(t,dt);const s=NX.orbit;still=s.paused;if(!still){T+=dt;if(!painted){netT+=dt;netOff*=Math.exp(-1.6*dt)}}
  step(t,dt,iv?Math.min(.5,iv/1000):dt);moor(iv?Math.min(.5,iv/1000):dt);
  if(t-layAt>(open>.5?(camMoving()||!lock.on&&!still||pinch?110:400):500))layout(t);fadeLabels(dt);draw(t,s);const w=now()-a;js+=w;jsN++;frames++;
  if(iv){if(d===1||div===2)adapt(iv,t);if(bench)bench.push([iv,w,gpuMs])}
  if(t-fpsAt>1000){fps=fpsAt?Math.round(frames*10000/(t-fpsAt))/10:0;fpsAt=t;frames=0;js=jsN?js/jsN:0;api.jsMs=js;js=0;jsN=0}
  if(still&&!s.moving&&!s.touching&&!busy&&flash<.02&&flashEnd<t/1000&&t-rip[2]*1000>1600&&tintK<.02){setTimeout(wake,500);return}
  raf=requestAnimationFrame(tick);
 }
 let covered=false; /* something opaque fills the screen (the video player): nothing is drawn */
 function wake(){if(ok&&active&&!covered&&!raf&&!document.hidden)raf=requestAnimationFrame(tick)}

 /* ---------- touch ----------
    Home: opening the fingers opens the net. Inside the net: opening the fingers zooms in, closing them zooms out; one finger pans
    when zoomed in and turns the net at the overview; a touch on a star (or on its name) selects it and opens it.
    The net closes only from the overview, with a pinch that starts there and passes the limit of 42% (fingers at 70% of the
    distance they started at), the same limit as Neural Collapse. A pinch that started zoomed in stops at the overview. */
 const LIMIT=.42,mid=(a,b)=>({x:(a.x+b.x)/2,y:(a.y+b.y)/2});
 function touches(){
  const pts=new Map();let drag=null;held=()=>!!drag&&drag.moved&&!drag.pan;const mine=e=>NX.view==='universe'&&e.target.closest&&e.target.closest('#universeView')&&!e.target.closest('button,a,input,textarea,select');
  document.addEventListener('pointerdown',e=>{touchAt=now();wake();if(!mine(e))return;pts.set(e.pointerId,{x:e.clientX,y:e.clientY});if(pts.size===2){const[a,b]=[...pts.values()];
    pinch={d:Math.max(24,Math.hypot(a.x-b.x,a.y-b.y)),o:open,dir:0,mode:openTo<.5?'open':exploring()?'zoom':'either',cam:{z:cam.tz,x:cam.tx,y:cam.ty},m0:mid(a,b)};drag=null}
   else drag={moved:false,x:e.clientX,y:e.clientY,x0:e.clientX,y0:e.clientY,t:now()}},{passive:true,capture:true});
  document.addEventListener('pointermove',e=>{if(NX.view==='universe'&&!still){const a=(e.clientX/innerWidth-.5)*-10,b=(e.clientY/innerHeight-.5)*-8;if(Math.abs(a-par[0])+Math.abs(b-par[1])>.1){par=[a,b];wake()}}if(e.pointerType==='mouse'&&!pts.size&&NX.view==='universe'){const c=core();focTX=clamp((e.clientX-c.x)/420,-1,1);focTY=clamp((c.y-e.clientY)/320,-1,1);focUntil=now()+1500}
   if(!pts.has(e.pointerId))return;pts.set(e.pointerId,{x:e.clientX,y:e.clientY});touchAt=now();
   if(pinch&&pts.size===2){const[a,b]=[...pts.values()],r=Math.max(24,Math.hypot(a.x-b.x,a.y-b.y))/pinch.d,m=mid(a,b);
    if(pinch.mode==='either'){if(r>1.04)pinch.mode='zoom';else if(r<.96)pinch.mode='close'}
    if(pinch.mode==='open'){const n=clamp(pinch.o+Math.log2(r)*.92,0,1);if(Math.abs(n-openTo)>.002)pinch.dir=n-openTo;openTo=n}
    else if(pinch.mode==='zoom'){zoomAbout(pinch.cam.z*r,pinch.m0,pinch.cam,m.x-pinch.m0.x,pinch.m0.y-m.y);if(cam.tz<=1.004)sel=null;cam.x=cam.tx;cam.y=cam.ty;cam.z=cam.tz;notify()}
    else if(pinch.mode==='close'){const p=clamp((1-r)/.72,0,1);openTo=1-p*.6;if(p>=LIMIT){pinch.mode='done';api.setOpen(false)}}}
   else if(drag&&pts.size===1){const c=core();if(Math.hypot(e.clientX-drag.x0,e.clientY-drag.y0)>=12)drag.moved=true;
    if(openTo>.5&&cam.tz>1.004){if(drag.moved){drag.pan=true;cam.tx+=e.clientX-drag.x;cam.ty-=e.clientY-drag.y;fence();cam.x=cam.tx;cam.y=cam.ty;notify()}}
    else{lookTX=clamp(lookTX+(e.clientX-drag.x)*.0062,-1.25,1.25);lookTY=clamp(lookTY+(e.clientY-drag.y)*.0050,-.85,.85);focTX=clamp((e.clientX-c.x)/260,-1,1);focTY=clamp((c.y-e.clientY)/260,-1,1);focUntil=now()+900}
    if(drag.moved||!(openTo>.5&&cam.tz>1.004)){drag.x=e.clientX;drag.y=e.clientY}}},{passive:true,capture:true});
  const end=e=>{if(!pts.delete(e.pointerId))return;if(pinch&&pts.size<2){const P=pinch;pinch=null;if(P.mode==='open')api.setOpen(P.o<.5?openTo>.26:openTo>.80);else if(P.mode==='close'||P.mode==='either'){openTo=1;wake()}}
   if(drag&&e.type==='pointerup'&&Math.hypot(e.clientX-drag.x0,e.clientY-drag.y0)<12&&now()-drag.t<600)tap(e.clientX,e.clientY);drag=null};
  document.addEventListener('pointerup',end,{passive:true,capture:true});document.addEventListener('pointercancel',end,{passive:true,capture:true});
  /* mouse wheel: the same rules. A turn of the wheel that starts at the overview and goes down closes the net; one that started
     zoomed in stops at the overview */
  let wheelAt=0,wheelMode='';
  wrap.addEventListener('wheel',e=>{if(NX.view!=='universe')return;touchAt=now();const t=now(),fresh=t-wheelAt>350;wheelAt=t;
   if(fresh)wheelMode=openTo<.5?'open':exploring()?'zoom':'either';
   if(wheelMode==='open'){if(!e.ctrlKey&&Math.abs(e.deltaY)<4)return;openTo=clamp(openTo-Math.sign(e.deltaY)*.18,0,1);clearTimeout(wheelT);wheelT=setTimeout(()=>api.setOpen(openTo>.45),260);wake();return}
   if(Math.abs(e.deltaY)<1)return;const F={x:e.clientX,y:e.clientY};
   if(e.deltaY<0){wheelMode='zoom';zoomStep(1.25,F)}else if(cam.tz>1.004){wheelMode='zoom';zoomStep(.8,F)}else if(wheelMode==='either'){wheelMode='done';api.setOpen(false)}},{passive:true});
  wrap.addEventListener('keydown',e=>{if(e.target!==wrap)return;touchAt=now();const k=e.key,on=openTo>.5,zoomed=cam.tz>1.004;
   if(on&&(k==='+'||k==='='))zoomStep(1.25);else if(on&&k==='-')zoomed?zoomStep(.8):api.setOpen(false);else if(on&&k==='0')overview();else if(on&&k==='Escape')api.back();
   else if(k==='+'||k==='='||k==='Enter')api.setOpen(true);else if(k==='-'||k==='0'||k==='Escape')api.setOpen(false);
   else if(on&&zoomed&&/^Arrow/.test(k)){cam.tx+=k==='ArrowLeft'?80:k==='ArrowRight'?-80:0;cam.ty+=k==='ArrowUp'?-80:k==='ArrowDown'?80:0;fence();notify()}
   else if(k==='ArrowLeft')lookTX=Math.max(-1.2,lookTX-.3);else if(k==='ArrowRight')lookTX=Math.min(1.2,lookTX+.3);else if(k==='ArrowUp')lookTY=Math.max(-.8,lookTY-.25);else if(k==='ArrowDown')lookTY=Math.min(.8,lookTY+.25)});
 }
 let wheelT=0,pace=1;
 /* an empty touch only makes a local ripple; it never looks like work was started */
 function tap(x,y){const c=core(),d=Math.hypot(x-c.x,y-c.y)/c.r;rip=[x,y,now()/1000,d<.36?1:.62];if(d<.5){flash=Math.max(flash,1-d*.8);focTX=clamp((x-c.x)/(c.r*.4),-1,1);focTY=clamp((c.y-y)/(c.r*.4),-1,1);focUntil=now()+900}wake()}

 const api={
  jsMs:0,step:'',states:S,
  get active(){return ok&&active},cover(v){covered=!!v;if(!covered){last=0;bgOnly=false;wake()}},get open(){return openTo>.5},get openness(){return open},get state(){return stateNow},get voiceData(){return level_},
  start(o){
   NX=o.host;wrap=o.wrap;planet=o.planet;canvas=document.createElement('canvas');canvas.id='nxScene';canvas.className='oni-scene';canvas.setAttribute('aria-hidden','true');
   try{gl=canvas.getContext('webgl',{alpha:false,antialias:false,depth:true,stencil:false,preserveDrawingBuffer:false,powerPreference:'high-performance'})}catch(_){}
   if(!gl){document.documentElement.classList.remove('onira');window.ONIRA=false;return false}
   level=saved();document.body.prepend(canvas);
   try{measure();build()}catch(e){console.warn('cena ONIRA indisponível',e);canvas.remove();gl=null;document.documentElement.classList.remove('onira');window.ONIRA=false;return false}
   ok=true;startAt=now();touchAt=startAt;wrap.classList.add('scene');document.body.classList.add('scene');touches();
   if(window.ResizeObserver)new ResizeObserver(()=>{const x=home.x,y=home.y,z=home.r;measure();if(x!==home.x||y!==home.y||z!==home.r)wake()}).observe(wrap);window.addEventListener('resize',()=>{const w=boxW,h=boxH;measure();if(w===boxW&&h===boxH)return;bgOnly=false;atlasQ=0;wake()});document.addEventListener('focusout',()=>setTimeout(()=>{measure();bgOnly=false;wake()},400));
   canvas.addEventListener('webglcontextlost',e=>{e.preventDefault();api.lost=(api.lost||0)+1;window.NX&&window.NX.nativeSend&&window.NX.nativeSend('vigia_mark',{text:'contexto perdido '+api.lost});ready=false;on=0;buf={};planet.classList.remove('globe-ready')});
   canvas.addEventListener('webglcontextrestored',()=>{try{on=0;bgOnly=false;build()}catch(e){console.warn(e)}});
   document.addEventListener('visibilitychange',()=>{if(document.hidden){if(raf)cancelAnimationFrame(raf);raf=0;last=0}else{startAt=now();bgOnly=false;wake()}});
   if(document.fonts&&document.fonts.ready)document.fonts.ready.then(()=>{atlasQ=0;wake()});return true},
  wake,measure(){measure()},
  /* the home behind a page that is being pinched away: v from 0 to 1, or -1 when the page is whole again or gone */
  peek(v){const was=peek;peek=v<0?-1:clamp(v,0,1);if(was<0!==peek<0){bgOnly=false;last=0;if(peek<0&&NX.view==='universe')cur.net=0}if(peek!==was)wake()},
  setStars(){},setLive(){},placed(){return[]},
  groups:Object.keys(CLUSTERS),
  setSurface(list){const sig=JSON.stringify(list.map(s=>[s.key,s.c,s.live,s.show&&s.label,s.s,s.label]));const same=sig===api._sig,old=new Map(surf.map(s=>[s.key,s]));api._sig=sig;settle(list);for(const s of list){const o=old.get(s.key);if(o)s.end=o.end}surf=list; /* the list is renewed every few seconds: the new objects always receive their place, even when nothing visible changed */
   if(same)return false;if(gl&&buf.node)pack();wake();return true},
  /* where each synapse is on the screen: worked out only when somebody touches */
  surface(){const L=last_;if(!L)return[];return surf.map(s=>({s,key:s.key,...project(s.pos,s.sd,L)}))},
  /* what a touch at x, y means: the nearest star within 22 px (a 44 px target), or a name that is showing (44 px tall) */
  hit(x,y){const pts=api.surface().filter(p=>p.front);let best=null,bd=23;for(const p of pts){const d=Math.hypot(p.x-x,p.y-y);if(d<bd){bd=d;best=p}}
   if(!best)for(const b of labs)if(!b.title&&b.rect&&Math.abs(VIS[b.i])>.5){const R=b.rect,cy=(R[1]+R[3])/2;if(x>=R[0]-4&&x<=R[2]+4&&Math.abs(y-cy)<=22){best=pts.find(p=>p.key===b.key)||null;if(best)break}}
   return best},
  kinds:KINDS,kindOf,describe,glyph:GLYPH,ink:INK,
  get camera(){return{z:cam.tz,x:cam.tx,y:cam.ty,zNow:cam.z,selected:sel,exploring:exploring(),overview:!exploring(),locked:lock.on,moving:camMoving(),max:ZMAX}},
  zoomIn(F){if(openTo<.5)return api.setOpen(true);zoomStep(1.25,F)},zoomOut(F){if(openTo>.5)zoomStep(.8,F)},center(){cam.tx=cam.ty=0;notify()},overview(){overview()},
  /* back: from a zoom or a selection to the overview; from the overview, to the home screen */
  back(){if(openTo<.5)return;if(exploring())overview();else api.setOpen(false)},
  select(key){const s=surf.find(s=>s.key===key);return!!s&&openTo>.5&&select(s)},
  /* names on screen now, for tests and the list: text, rectangle in CSS px, side */
  labels(){return labs.filter(b=>b.rect&&Math.abs(VIST[b.i])>.5).map(b=>({key:b.key||'',title:!!b.title,text:b.title?TITLE[b.cat]:b.s.label,rect:b.rect.slice(),place:['direita','esquerda','acima','abaixo'][DIR[b.i]]}))},
  relayout(){layout(now());for(let i=0;i<64;i++)VIS[i]=VIST[i];wake()},
  flash(s,f=1){s.end=now()/1000+f/.8;flashEnd=Math.max(flashEnd,s.end);const i=surf.indexOf(s);if(i<0||!buf.node)return;gl.bindBuffer(gl.ARRAY_BUFFER,buf.node);gl.bufferSubData(gl.ARRAY_BUFFER,i*48+20,new Float32Array([s.end]));
   if(f>=1){const p=api.surface()[i];if(p){rip=[p.x,p.y,now()/1000,.9];if(core().e>.5&&openTo>.5)select(s)}}wake()},
  setOpen(v){const n=v?1:0;if(n===openTo&&!pinch&&Math.abs(open-n)<.01&&document.body.classList.contains('oni-open')===!!v)return;/* a pinch that already reached the end still has to say so */openTo=n;if(v)flash=Math.max(flash,.85);else{cam.tx=cam.ty=0;cam.tz=1;sel=null;layAt=0}touchAt=now();document.body.classList.toggle('oni-open',!!v);api.onOpen&&api.onOpen(!!v);wake()},
  signal(s,ms=2600){if(!S[s])return;hold={s,until:now()+ms};if(s==='done'||s==='learn')flash=1;wake()},
  /* microphone level, 0..1, straight from the app that is recording */
  micLevel(v){voice={v:clamp(v,0,1),at:now()};wake()},
  /* loudness of the synthesised voice: samples arrive ahead of the sound, playback starts at go() */
  speech:{feed(m){const g=talks[m.n]||(talks[m.n]={ms:m.ms||50,v:[],t0:0});for(let i=0;i<m.v.length;i++)g.v[m.at+i]=m.v[i]},
   go(n){env=talks[n]||(talks[n]={ms:50,v:[],t0:0});env.t0=now();for(const k in talks)if(+k<n)delete talks[k];wake()},stop(){env=null;talks={}}},
  setMode(m){mode=m;div=1;slow=good=retry=0;patience=30000;win=[];if(m==='auto')level=saved();wake()},
  reset(){lookTX=lookTY=0;api.setOpen(false)},
  region(){return region},core(){const c=core();return{x:c.x,y:c.y,r:c.r,e:c.e}},
  stats(){const e=gl&&gl.getExtension('WEBGL_debug_renderer_info');return{engine:'onira',fps,js:Math.round(api.jsMs*100)/100,gpu:gpuMs===null?null:Math.round(gpuMs*10)/10,scale:Math.round(scale()*100)/100,level,mode,div,symbol:Math.round(scale()*100)/100,width:canvas.width,height:canvas.height,points:surf.length,state:stateNow,gpuName:e?String(gl.getParameter(e.UNMASKED_RENDERER_WEBGL)):''}},
  /* only while measuring: the picture in another sharpness, without changing the choice. Answers false when the size would be the same */
  sharp(step){forced=null;const a=scale();if(!step){wake();return true}let i=LEVELS.indexOf(tier());while(++i<LEVELS.length)if(Math.min(window.devicePixelRatio||1,LEVELS[i].r)<a-.05){forced=i;wake();return true}return false},
  bench(on_){if(on_){bench=[];return}const b=bench||[];bench=null;return b},
  _lab:{get pace(){return pace},halves:HALVES,outline,dust(n){const L=last_,d=ambient.dust,o=[];if(!L)return o;for(let i=0;i<Math.min(n,DUST);i++){const p=project([d[i*8],d[i*8+1],d[i*8+2]],d[i*8+3],L);o.push({x:p.x,y:p.y,front:p.front})}return o},cost(){return{baked:painted,uploads:made,draws:lastDraws}},get dock(){return dock.d},get loose(){return dock.to===1},get calm(){return dock.calm},get cool(){return cool},centres:CENTRE,
   get colour(){const a=spectrum(T/34),w=.5+.5*Math.sin(coolT*TURN*.32);return a.map((x,i)=>mixTo(mixTo(x,tint[i],tintK),mixTo(GREEN[i],BLUE[i],w),cool))},
   /* where each half is now: centre, size and own turn, in units of the symbol, before the tilt given by the finger */
   get halvesNow(){return[0,1].map(i=>half(i))},
   /* the same for any moment of the orbit, for the numeric test: no state is touched */
   at(tau,d){return[0,1].map(i=>{const h=orbit(i,tau,d,wrap_(angle(tau)-Math.PI),wrap_(spin(tau,i)));return{...h,m:matrix(h.yaw,h.pitch,h.roll)}})},get blink(){return blink},get eye(){return spectrum(T/34)},get shine(){return shine},get frame(){return{x:fr.x,y:fr.y,w:fr.w,h:fr.h}},get still(){return still},feed(iv,t){adapt(iv,t);return level}},
  /* quality lab only: freezes the scene in a known moment */
  _pose(p){if(p.T!==undefined)T=p.T;if(p.open!==undefined){open=openTo=p.open;openV=0;document.body.classList.toggle('oni-open',p.open>.5)}if(p.blink!==undefined){blink=p.blink;blinkT=-1;blinkAt=T+99}if(p.look){lookX=lookTX=p.look[0];lookY=lookTY=p.look[1]}if(p.dock!==undefined){dock.forced=p.dock;if(p.dock!==null){dock.d=p.dock;dock.to=p.dock>.5?1:0}}if(p.tau!==undefined){dock.tau=p.tau;dock.off=angle(p.tau)-Math.PI-wrap_(angle(p.tau)-Math.PI);for(const i of[0,1])dock.roll[i]=spin(p.tau,i)-wrap_(spin(p.tau,i))}wake()}
 };
 return api;
})();
})();
