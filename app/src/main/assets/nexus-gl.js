/* NEXUS scene: the planet, the ring and every star in a single WebGL canvas.
   Everything is uploaded once. A frame only changes a few numbers (angles, time) and the GPU does the rest:
   no texture reload, no geometry rebuild, no per-star JavaScript.
   Angles are computed with high precision in the vertex stage. The previous shader worked with 16-bit numbers on
   Mali GPUs, so the rotation advanced in visible steps that got bigger the longer the screen stayed open. */
(()=>{
'use strict';
const TILT=.30,ROT=-.21,TAU=Math.PI*2;
const HEAD='#ifdef GL_FRAGMENT_PRECISION_HIGH\n#define HP highp\n#else\n#define HP mediump\n#endif\nprecision mediump float;\n';
const VS_PLANET=`precision highp float;attribute vec3 p;attribute vec2 t;uniform vec4 rot;uniform vec3 box;varying highp vec2 st;varying vec3 n;
void main(){vec3 a=vec3(rot.x*p.x+rot.y*p.z,p.y,rot.x*p.z-rot.y*p.x);n=vec3(a.x,rot.z*a.y-rot.w*a.z,rot.w*a.y+rot.z*a.z);st=t;gl_Position=vec4(n.xy*box.z*1.004/box.xy*2.,0.,1.);}`;
const FS_PLANET=HEAD+`varying HP vec2 st;varying vec3 n;uniform sampler2D terrain;uniform sampler2D relief;uniform float edge;uniform float glow;
void main(){
 float r=length(n.xy);float nz=sqrt(max(0.,1.-min(1.,r*r)));vec3 m=vec3(n.xy,nz);
 vec3 soil=texture2D(terrain,st).rgb;vec2 h=(texture2D(relief,st).rg-.5)*.8;
 vec3 tx=normalize(vec3(nz+1e-3,0.,-m.x)),ty=cross(m,tx);vec3 nb=normalize(m+(tx*h.x+ty*h.y)*3.2*nz);
 const vec3 light=vec3(-.7525,.3473,.5595);float l=dot(m,light),lb=dot(nb,light);
 float term=smoothstep(-.12,.22,l);float illum=.03+1.22*pow(max(0.,lb),.85)*term+.05*term;
 vec3 col=soil*illum+soil*vec3(.10,.05,.08)*(1.-term)*.6+vec3(.025,.018,.035)*(.8-.45*max(l,0.));
 float k=1.-nz,k2=k*k,rim=k2*k2*sqrt(k);
 col+=vec3(.82,.25,.085)*rim*(.14+.63*smoothstep(-.16,.85,l));
 col+=vec3(.30,.10,.045)*k2*k2*k2*k2*(.14+.46*max(l,0.))*.6;
 col+=vec3(1.,.616,.404)*.16*smoothstep(1.-edge*1.6,1.-edge*.6,r);
 float a=1.-smoothstep(1.-edge,1.,r);gl_FragColor=vec4(clamp(col*glow,0.,1.)*a,a);
}`;
/* one pass at start: the relief that used to cost two extra texture reads per pixel, every frame */
const VS_QUAD='attribute vec3 p;varying highp vec2 st;void main(){st=p.xy*.5+.5;gl_Position=vec4(p.xy,0.,1.);}';
const FS_BAKE=HEAD+`varying HP vec2 st;uniform sampler2D terrain;
void main(){const vec3 lw=vec3(.3,.59,.11);HP float e=1./1400.;HP float h=dot(texture2D(terrain,st).rgb,lw);
 HP float x=2.*(dot(texture2D(terrain,st+vec2(e,0.)).rgb,lw)-h),y=2.*(h-dot(texture2D(terrain,st+vec2(0.,e)).rgb,lw));
 gl_FragColor=vec4(x/.8+.5,y/.8+.5,0.,1.);}`;
const VS_BAND=`precision highp float;attribute vec2 q;uniform vec3 box;varying float r;varying float d;
void main(){float c=cos(q.x),s=sin(q.x);vec2 e=vec2(c,s*${TILT.toFixed(2)})*q.y*box.z;r=q.y;d=.857*sqrt(c*c+s*s/${(TILT*TILT).toFixed(4)});
 vec2 v=vec2(e.x*${Math.cos(ROT).toFixed(5)}-e.y*${Math.sin(ROT).toFixed(5)},e.x*${Math.sin(ROT).toFixed(5)}+e.y*${Math.cos(ROT).toFixed(5)});gl_Position=vec4(v.x/box.x*2.,-v.y/box.y*2.,0.,1.);}`;
const FS_BAND=HEAD+`varying float r;varying float d;uniform float k;
void main(){float dense=r<1.4?.9:r<1.66?.7:.45;dense*=1.-smoothstep(1.645,1.665,r)*(1.-smoothstep(1.715,1.735,r));dense*=smoothstep(1.125,1.15,r)*(1.-smoothstep(1.97,1.995,r));
 float a=.045*dense*k*d*(.8+.2*sin(r*37.));vec3 c=r<1.4?vec3(1.,.812,.667):r<1.66?vec3(.812,.902,1.):vec3(.624,.765,1.);gl_FragColor=vec4(c*a,a);}`;
/* o = angle, radius, height, size · m = speed, phase, twinkle, kind (0 dust, 1 bright, 2 interactive) · c = color, end of the touch flash */
const STAR_POS=`attribute vec4 o;attribute vec4 m;attribute vec4 c;uniform vec3 box;uniform vec4 tm;uniform float side;varying vec4 v;
vec2 place(out float dim){float a=o.x+m.x*tm.x,s=sin(a),x=cos(a)*o.y*box.z,y=s*o.y*box.z*${TILT.toFixed(2)}+o.z*box.z;dim=side>0.?1.:.5;
 if((s>=0.)!=(side>0.))return vec2(1e5);return vec2(x*${Math.cos(ROT).toFixed(5)}-y*${Math.sin(ROT).toFixed(5)},x*${Math.sin(ROT).toFixed(5)}+y*${Math.cos(ROT).toFixed(5)});}`;
const VS_STAR='precision highp float;'+STAR_POS+`varying vec4 g;
void main(){float dim;vec2 q=place(dim);float fl=clamp((c.w-tm.y)*.8,0.,1.),tw=.62+.38*sin(tm.y*m.z+m.y);
 float size=o.w*tm.z*(1.+fl*1.6),big=step(.5,m.w),halo=size*(m.w>.5?9.:6.)*(1.+fl*2.2)*.5,spike=(big>0.||fl>0.)?size*(m.w>.5&&m.w<1.5?11.:8.)*(1.+fl*2.5):0.,wave=fl>0.?size*(2.+(1.-fl)*16.)+2.*tm.z:0.;
 float half_=max(max(halo,spike),max(wave,1.5));float al=clamp(dim*tw*(m.w>1.5?1.15:1.),0.,1.);
 v=vec4(c.rgb,al);g=vec4(half_,halo/half_,spike/half_,fl);gl_PointSize=half_*2.;
 // the core radius travels in the sign-free part of half_
 gl_Position=vec4(q.x/box.x*2.,-q.y/box.y*2.,0.,1.);}`;
const FS_STAR='#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n'+`varying vec4 v;varying vec4 g;uniform float px;
void main(){vec2 u=gl_PointCoord*2.-1.;float d=length(u),f=d/max(g.y,.001);
 float halo=f<.18?mix(1.,.55,f/.18):f<.45?mix(.55,.12,(f-.18)/.27):f<1.?mix(.12,0.,(f-.45)/.55):0.;
 vec3 col=v.rgb*halo*v.a*.75;
 if(g.z>0.){vec2 w=abs(u)/g.z;float wd=max(.0146,.55/(g.x*g.z));float sx=max(0.,1.-w.x)*(1.-smoothstep(wd,wd*2.2,w.y)),sy=max(0.,1.-w.y/.75)*(1.-smoothstep(wd,wd*2.2,w.x));col+=v.rgb*(sx+sy)*v.a*(.42+g.w*.5);}
 float core=max(.5,g.x*g.y*(g.z>0.?.1222:.1833)),dp=d*g.x;col+=vec3(1.-smoothstep(core-.5,core+.6,dp))*min(1.,v.a*1.1);
 if(g.w>0.){float wr=1.-1.5/g.x;float ring=g.x-2.*px;col+=v.rgb*(1.-smoothstep(px*.6,px*1.4,abs(dp-ring)))*g.w*.8;}
 float a=min(1.,max(col.r,max(col.g,col.b)));gl_FragColor=vec4(col,a);}`;
const VS_TEXT='precision highp float;'+STAR_POS+`attribute vec4 e;varying highp vec2 st;
void main(){float dim;vec2 q=place(dim)+e.xy*tm.z;v=vec4(c.rgb,c.w*dim);st=e.zw;gl_Position=vec4(q.x/box.x*2.,-q.y/box.y*2.,0.,1.);}`;
const FS_TEXT=HEAD+'varying vec4 v;varying HP vec2 st;uniform sampler2D atlas;void main(){float a=texture2D(atlas,st).a*v.a;gl_FragColor=vec4(v.rgb*a,a);}';

/* energy points live on the sphere: d = direction and size, c = color and strength, e = phase, end of the touch flash, corner */
const SURF=`attribute vec4 d;attribute vec4 c;attribute vec4 e;uniform vec4 rot;uniform vec3 box;uniform vec4 tm;varying vec4 v;
vec3 turn(vec3 p){vec3 a=vec3(rot.x*p.x+rot.y*p.z,p.y,rot.x*p.z-rot.y*p.x);return vec3(a.x,rot.z*a.y-rot.w*a.z,rot.w*a.y+rot.z*a.z);}
vec4 clip(vec2 q){return vec4(q/box.xy*2.,0.,1.);}`;
const VS_CORE='precision highp float;'+SURF+`varying vec4 g;
void main(){vec3 n=turn(d.xyz);float fl=clamp((e.y-tm.y)*.8,0.,1.),live=c.w,beat=.78+.22*sin(tm.y*(1.1+live*1.9)+e.x);
 float s=d.w*tm.z*(1.+fl*.9)*(.72+.28*n.z);v=vec4(c.rgb,smoothstep(.02,.34,n.z)*beat*(.86+.14*live));g=vec4(s*7.,fract(tm.y*.42+e.x*.159),live,fl);
 gl_PointSize=s*14.;gl_Position=n.z>.02?clip(n.xy*box.z*1.006):vec4(9.,9.,0.,1.);}`;
const FS_CORE='#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n'+`varying vec4 v;varying vec4 g;
void main(){float r=length(gl_PointCoord*2.-1.);if(r>1.)discard;
 float glow=pow(1.-r,2.6)*.95,core=1.-smoothstep(.07,.15,r),w=max(.035,1.4/g.x),q=.16+g.y*.8;
 float wave=(1.-smoothstep(0.,w,abs(r-q)))*(1.-g.y)*(g.z*.75+g.w);
 float a=clamp((glow*1.15+wave+core)*v.a,0.,1.);vec3 col=mix(v.rgb,vec3(1.),core*.92)*a;gl_FragColor=vec4(col,a);}`;
/* the ray that leaves the planet: a real radial line, so it points at the viewer in the center and outward near the edge */
const VS_RAY='precision highp float;'+SURF+`varying vec2 k;
void main(){vec3 n=turn(d.xyz);float fl=clamp((e.y-tm.y)*.8,0.,1.),h=(.07+.15*c.w+.14*fl)*(.85+.15*sin(tm.y*1.7+e.x));
 vec2 o=n.xy,side=length(o)>.001?normalize(vec2(-o.y,o.x)):vec2(1.,0.);k=e.zw;v=vec4(c.rgb,smoothstep(.02,.3,n.z)*(.35+.65*c.w));
 gl_Position=n.z>.02?clip(o*box.z*(1.+h*e.z)+side*e.w*d.w*tm.z*(1.5-1.1*e.z)):vec4(9.,9.,0.,1.);}`;
const FS_RAY=HEAD+'varying vec4 v;varying vec2 k;void main(){float a=(1.-k.x)*(1.-k.x)*(1.-k.y*k.y)*v.a*.8;gl_FragColor=vec4(v.rgb*a,a);}';
const VS_NAME='precision highp float;'+SURF+`varying highp vec2 st;attribute vec4 t;
void main(){vec3 n=turn(d.xyz);v=vec4(c.rgb,smoothstep(.30,.62,n.z)*.95);st=t.zw;vec2 q=n.xy*box.z*1.006+vec2(t.x,-t.y)*tm.z;gl_Position=n.z>.3?clip(q):vec4(9.,9.,0.,1.);}`;

const LEVELS=[1.5,1.25,1,.8,.65];
window.NXScene=(()=>{
 let gl=null,canvas,wrap,planet,NX,P={},buf={},tex={},ready=false,ok=false,src='';
 let fixed=[],live=[],surf=[],surfNames=0,full=0,lite=0,labels=0,atlasQ=0;
 let raf=0,last=0,T=0,vs=16.7,active=true,mode='auto',level=1,div=1,touchAt=0,glow=1;
 let win=[],slow=0,good=0,cap=0,js=0,jsN=0,frames=0,fpsAt=0,fps=0,gpuMs=null,q=null,query=null,startAt=0,bench=null;
 const now=()=>performance.now();
 const sh=(type,s)=>{const x=gl.createShader(type);gl.shaderSource(x,s);gl.compileShader(x);if(!gl.getShaderParameter(x,gl.COMPILE_STATUS)&&!gl.isContextLost())throw Error(gl.getShaderInfoLog(x));return x};
 function prog(v,f,attrs,unis){const p=gl.createProgram();gl.attachShader(p,sh(gl.VERTEX_SHADER,v));gl.attachShader(p,sh(gl.FRAGMENT_SHADER,f));attrs.forEach((a,i)=>gl.bindAttribLocation(p,i,a));gl.linkProgram(p);
  if(!gl.getProgramParameter(p,gl.LINK_STATUS)&&!gl.isContextLost())throw Error(gl.getProgramInfoLog(p));const u={};unis.forEach(n=>u[n]=gl.getUniformLocation(p,n));return{p,u,n:attrs.length}}
 function sphere(){const X=96,Y=48,v=[],ix=[];for(let j=0;j<=Y;j++)for(let i=0;i<=X;i++){const u=i/X,w=j/Y,lon=(u-.5)*TAU,lat=(.5-w)*Math.PI,c=Math.cos(lat);v.push(Math.sin(lon)*c,Math.sin(lat),Math.cos(lon)*c,u,w)}
  for(let j=0;j<Y;j++)for(let i=0;i<X;i++){const a=j*(X+1)+i,b=a+X+1;ix.push(a,b,a+1,a+1,b,b+1)}return{v:new Float32Array(v),i:new Uint16Array(ix)}}
 const make=(data,target=gl.ARRAY_BUFFER,use=gl.STATIC_DRAW)=>{const b=gl.createBuffer();gl.bindBuffer(target,b);gl.bufferData(target,data,use);return b};
 function build(){
  ready=false;P={planet:prog(VS_PLANET,FS_PLANET,['p','t'],['rot','box','terrain','relief','edge','glow']),bake:prog(VS_QUAD,FS_BAKE,['p'],['terrain']),band:prog(VS_BAND,FS_BAND,['q'],['box','k']),
   star:prog(VS_STAR,FS_STAR,['o','m','c'],['box','tm','side','px']),text:prog(VS_TEXT,FS_TEXT,['o','m','c','e'],['box','tm','side','atlas']),core:prog(VS_CORE,FS_CORE,['d','c','e'],['rot','box','tm']),ray:prog(VS_RAY,FS_RAY,['d','c','e'],['rot','box','tm']),name:prog(VS_NAME,FS_TEXT,['d','c','e','t'],['rot','box','tm','atlas'])};
  const s=sphere();buf={mesh:make(s.v),index:make(s.i,gl.ELEMENT_ARRAY_BUFFER),count:s.i.length,quad:make(new Float32Array([-1,-1,0,1,-1,0,-1,1,0,1,1,0]))};
  const b=[];const N=96;for(const h of[0,1])for(let i=0;i<=N;i++){const a=h*Math.PI+i/N*Math.PI;b.push(a,1.12,a,2)}buf.band=make(new Float32Array(b));buf.bandN=(N+1)*2;
  buf.fixed=gl.createBuffer();buf.live=gl.createBuffer();buf.text=gl.createBuffer();buf.surf=gl.createBuffer();buf.ray=gl.createBuffer();buf.names=gl.createBuffer();tex={};q=gl.getExtension('EXT_disjoint_timer_query');query=null;
  gl.disable(gl.DEPTH_TEST);gl.enable(gl.BLEND);atlasQ=0;pack();
  const im=new Image();im.onload=()=>{const go=()=>{if(!gl||gl.isContextLost())return;try{upload(im);ready=true;planet.classList.add('globe-ready');wake()}catch(e){console.warn('cena',e)}};im.decode?im.decode().then(go,go):go()};im.src=src;
 }
 const param=(t,mip)=>{gl.texParameteri(t,gl.TEXTURE_MIN_FILTER,mip?gl.LINEAR_MIPMAP_LINEAR:gl.LINEAR);gl.texParameteri(t,gl.TEXTURE_MAG_FILTER,gl.LINEAR);gl.texParameteri(t,gl.TEXTURE_WRAP_S,mip?gl.REPEAT:gl.CLAMP_TO_EDGE);gl.texParameteri(t,gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE)};
 function upload(im){
  const t=gl.TEXTURE_2D;tex.terrain=gl.createTexture();gl.activeTexture(gl.TEXTURE0);gl.bindTexture(t,tex.terrain);gl.texImage2D(t,0,gl.RGB,gl.RGB,gl.UNSIGNED_BYTE,im);param(t,true);gl.generateMipmap(t);
  const an=gl.getExtension('EXT_texture_filter_anisotropic');if(an)gl.texParameterf(t,an.TEXTURE_MAX_ANISOTROPY_EXT,2);
  const W=im.naturalWidth,H=im.naturalHeight;tex.relief=gl.createTexture();gl.bindTexture(t,tex.relief);gl.texImage2D(t,0,gl.RGBA,W,H,0,gl.RGBA,gl.UNSIGNED_BYTE,null);param(t,true);
  const fb=gl.createFramebuffer();gl.bindFramebuffer(gl.FRAMEBUFFER,fb);gl.framebufferTexture2D(gl.FRAMEBUFFER,gl.COLOR_ATTACHMENT0,t,tex.relief,0);
  gl.viewport(0,0,W,H);gl.disable(gl.BLEND);gl.useProgram(P.bake.p);gl.bindTexture(t,tex.terrain);gl.uniform1i(P.bake.u.terrain,0);gl.bindBuffer(gl.ARRAY_BUFFER,buf.quad);attr(1,[[3,0]],12);gl.drawArrays(gl.TRIANGLE_STRIP,0,4);
  gl.enable(gl.BLEND);gl.bindFramebuffer(gl.FRAMEBUFFER,null);gl.deleteFramebuffer(fb);gl.bindTexture(t,tex.relief);gl.generateMipmap(t);
 }
 let on=0;function attr(n,list,stride){for(let i=n;i<on;i++)gl.disableVertexAttribArray(i);for(let i=on;i<n;i++)gl.enableVertexAttribArray(i);on=n;list.forEach(([size,off],i)=>gl.vertexAttribPointer(i,size,gl.FLOAT,false,stride,off))}
 const row=s=>[s.a,s.r,s.dy,s.s,s.v,s.ph,s.tw,s.hero?1:s.item||s.add||s.page||s.app||s.usage?2:0,s.c[0]/255,s.c[1]/255,s.c[2]/255,s.end||0];
 function pack(){
  if(!gl||!buf.fixed)return;gl.bindBuffer(gl.ARRAY_BUFFER,buf.fixed);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(fixed.flatMap(row)),gl.DYNAMIC_DRAW);
  gl.bindBuffer(gl.ARRAY_BUFFER,buf.live);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(live.flatMap(row)),gl.DYNAMIC_DRAW);packSurf();atlasQ=0;
 }
 const srow=(s,z=0,w=0)=>[s.d[0],s.d[1],s.d[2],s.s,s.c[0]/255,s.c[1]/255,s.c[2]/255,s.live||0,s.ph||0,s.end||0,z,w];
 const CORNERS=[[0,-1],[1,-1],[0,1],[0,1],[1,-1],[1,1]];
 function packSurf(){gl.bindBuffer(gl.ARRAY_BUFFER,buf.surf);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(surf.flatMap(s=>srow(s))),gl.DYNAMIC_DRAW);
  gl.bindBuffer(gl.ARRAY_BUFFER,buf.ray);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(surf.flatMap(s=>CORNERS.flatMap(([z,w])=>srow(s,z,w)))),gl.DYNAMIC_DRAW)}
 /* the names of the stars: drawn once into a small texture, redrawn only when a name or the resolution changes */
 function atlas(k){
  atlasQ=k;const list=live.filter(s=>s.label||s.item||s.add),named=surf.filter(s=>s.show&&s.label),H=16,W=256,rows=Math.max(1,list.length+named.length),c=document.createElement('canvas');c.width=Math.ceil(W*k);c.height=Math.ceil(H*rows*k);const g=c.getContext('2d');g.scale(k,k);g.fillStyle='#fff';g.textBaseline='middle';const v=[];
  list.forEach((s,i)=>{const plus=s.add,t=plus?'+':s.item?s.item.time:s.label;g.font=(plus?'700 9':'600 10')+'px system-ui';const w=Math.min(W-2,Math.ceil(g.measureText(t).width)+2);g.fillText(t,1,H*i+H/2);
   const base=row(s),col=plus?[.165,.086,0,1]:s.item?[.749,.969,.937,.85]:[s.c[0]/255,s.c[1]/255,s.c[2]/255,.8],x=plus?-w/2:s.s*(s.item?2.6:2.4),y=-H/2+(plus?.5:0);base.splice(8,4,...col);
   const u=w/W,t0=i/rows,t1=(i+1)/rows,Q=[[x,y,0,t0],[x+w,y,u,t0],[x,y+H,0,t1],[x,y+H,0,t1],[x+w,y,u,t0],[x+w,y+H,u,t1]];for(const e of Q)v.push(...base,...e)});
  const nv=[];named.forEach((s,j)=>{const i=list.length+j,t=s.label.length>26?s.label.slice(0,25)+'…':s.label;g.font='600 10.5px system-ui';const w=Math.min(W-2,Math.ceil(g.measureText(t).width)+2);g.fillText(t,1,H*i+H/2);
   const base=srow({...s,c:s.c.map(x=>Math.min(255,x*.55+115))}),x=s.s*2.1+3,y=-H/2,u=w/W,t0=i/rows,t1=(i+1)/rows;for(const e of[[x,y,0,t0],[x+w,y,u,t0],[x,y+H,0,t1],[x,y+H,0,t1],[x+w,y,u,t0],[x+w,y+H,u,t1]])nv.push(...base,...e)});
  surfNames=named.length*6;gl.bindBuffer(gl.ARRAY_BUFFER,buf.names);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(nv),gl.STATIC_DRAW);
  labels=list.length*6;gl.bindBuffer(gl.ARRAY_BUFFER,buf.text);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(v),gl.STATIC_DRAW);
  if(!tex.atlas){tex.atlas=gl.createTexture()}gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,tex.atlas);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,c);param(gl.TEXTURE_2D,false);
 }
 const scale=()=>{const d=window.devicePixelRatio||1;return mode==='low'?Math.min(d,.85):Math.min(d,LEVELS[mode==='high'?0:level])};
 let boxW=0,boxH=0,rad=0;function measure(){boxW=canvas.clientWidth;boxH=canvas.clientHeight;rad=planet.clientWidth/2}
 function draw(t,o){
  const k=scale(),W=Math.round(boxW*k),H=Math.round(boxH*k);if(!W||!H||!rad)return;if(canvas.width!==W||canvas.height!==H){canvas.width=W;canvas.height=H}
  if(atlasQ!==k)atlas(k);
  const R=rad*k,time=t/1000,few=mode==='low'||(mode==='auto'&&level>2);let timing=false;
  if(q&&!query&&frames%30===0){query=q.createQueryEXT();q.beginQueryEXT(q.TIME_ELAPSED_EXT,query);timing=true}
  gl.viewport(0,0,W,H);gl.clearColor(0,0,0,0);gl.clear(gl.COLOR_BUFFER_BIT);
  const stars=(side)=>{gl.useProgram(P.star.p);const u=P.star.u;gl.uniform3f(u.box,W,H,R);gl.uniform4f(u.tm,T,time,k,0);gl.uniform1f(u.side,side);gl.uniform1f(u.px,k*1.2);gl.blendFunc(gl.ONE,gl.ONE);
   gl.bindBuffer(gl.ARRAY_BUFFER,buf.fixed);attr(3,[[4,0],[4,16],[4,32]],48);gl.drawArrays(gl.POINTS,0,few?lite:full);
   if(live.length){gl.bindBuffer(gl.ARRAY_BUFFER,buf.live);attr(3,[[4,0],[4,16],[4,32]],48);gl.drawArrays(gl.POINTS,0,live.length)}
   if(labels){gl.useProgram(P.text.p);const x=P.text.u;gl.uniform3f(x.box,W,H,R);gl.uniform4f(x.tm,T,time,k,0);gl.uniform1f(x.side,side);gl.uniform1i(x.atlas,0);gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,tex.atlas);gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);
    gl.bindBuffer(gl.ARRAY_BUFFER,buf.text);attr(4,[[4,0],[4,16],[4,32],[4,48]],64);gl.drawArrays(gl.TRIANGLES,0,labels)}};
  const band=(side)=>{gl.useProgram(P.band.p);gl.uniform3f(P.band.u.box,W,H,R);gl.uniform1f(P.band.u.k,side>0?1:.75);gl.blendFunc(gl.ONE,gl.ONE);gl.bindBuffer(gl.ARRAY_BUFFER,buf.band);attr(1,[[2,0]],8);gl.drawArrays(gl.TRIANGLE_STRIP,side>0?0:buf.bandN,buf.bandN)};
  band(-1);stars(-1);
  if(ready){gl.useProgram(P.planet.p);const u=P.planet.u,z=R*o.zoom,y=o.yaw%TAU;gl.uniform4f(u.rot,Math.cos(y),Math.sin(y),Math.cos(o.pitch),Math.sin(o.pitch));gl.uniform3f(u.box,W,H,z);gl.uniform1f(u.edge,1.4/z);gl.uniform1f(u.glow,glow);
   gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_2D,tex.relief);gl.uniform1i(u.relief,1);gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,tex.terrain);gl.uniform1i(u.terrain,0);
   gl.enable(gl.CULL_FACE);gl.cullFace(gl.BACK);gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);gl.bindBuffer(gl.ARRAY_BUFFER,buf.mesh);attr(2,[[3,0],[2,12]],20);gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER,buf.index);gl.drawElements(gl.TRIANGLES,buf.count,gl.UNSIGNED_SHORT,0);gl.disable(gl.CULL_FACE)}
  if(ready&&surf.length){const z=R*o.zoom,y=o.yaw%TAU,on=(p,b,n,st,l)=>{gl.useProgram(p.p);gl.uniform4f(p.u.rot,Math.cos(y),Math.sin(y),Math.cos(o.pitch),Math.sin(o.pitch));gl.uniform3f(p.u.box,W,H,z);gl.uniform4f(p.u.tm,T,time,k,0);gl.bindBuffer(gl.ARRAY_BUFFER,b);attr(l.length,l,st)};
   const L=[[4,0],[4,16],[4,32]];gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);on(P.ray,buf.ray,0,48,L);gl.drawArrays(gl.TRIANGLES,0,surf.length*6);on(P.core,buf.surf,0,48,L);gl.drawArrays(gl.POINTS,0,surf.length);
   if(surfNames){on(P.name,buf.names,0,64,L.concat([[4,48]]));gl.uniform1i(P.name.u.atlas,0);gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,tex.atlas);gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);gl.drawArrays(gl.TRIANGLES,0,surfNames)}}
  band(1);stars(1);
  if(timing)q.endQueryEXT(q.TIME_ELAPSED_EXT);
  else if(query&&q.getQueryObjectEXT(query,q.QUERY_RESULT_AVAILABLE_EXT)){if(!gl.getParameter(q.GPU_DISJOINT_EXT))gpuMs=q.getQueryObjectEXT(query,q.QUERY_RESULT_EXT)/1e6;q.deleteQueryEXT(query);query=null}
 }
 /* quality follows the real frame time: first the resolution, and only at the end a steady 30 */
 function adapt(iv,t){
  if(mode!=='auto'||t-startAt<1800||iv>700||NX.view!=='universe'){win.length=0;return}
  win.push(iv);const total=win.reduce((a,b)=>a+b,0);if(win.length<45&&(total<1500||win.length<6))return;const s=win.slice().sort((a,b)=>a-b),avg=total/win.length,target=vs*div;win=[];
  if(avg>target*1.22||s[Math.floor(s.length*.9)]>target*1.9){good=0;if(++slow>=2){slow=0;if(level<LEVELS.length-1){cap=level+1;setLevel(level+1)}else if(div<2)div=2}}
  else{slow=0;if(++good>=40&&level>0&&level>cap){good=0;setLevel(level-1)}}
 }
 const saved=()=>{try{const l=localStorage.getItem('nx-level');return l!==null&&LEVELS[+l]?+l:1}catch(_){return 1}};
 function setLevel(n){level=n;try{localStorage.setItem('nx-level',String(n))}catch(_){}}
 function tick(t){
  raf=0;if(!active||document.hidden||!ok||gl.isContextLost()){last=0;return}
  const o=NX.orbit;if(NX.view!=='universe'){last=0;return}
  const busy=o.busy||NX.talk||NX.speaking||NX.pending,idle=mode==='low'||(!bench&&t-touchAt>25000&&!busy),d=busy&&div<2?1:Math.max(div,idle&&!o.touching&&!o.moving?2:1);
  if(last&&t-last<(d-.45)*vs){raf=requestAnimationFrame(tick);return}
  const iv=last?t-last:0;last=t;if(iv>4&&iv<vs*1.4)vs+=(clampv(iv)-vs)*.02;
  const a=now(),dt=iv?Math.min(.05,iv/1000):1/60;NX.stepMars(t,dt);const s=NX.orbit;if(!s.paused)T+=dt;
  const want=NX.speaking?1.36:NX.listening||NX.talk?1.22:NX.pending?1.17+.17*Math.sin(t/255):1;glow+=(want-glow)*Math.min(1,dt*7);
  draw(t,s);const w=now()-a;js+=w;jsN++;frames++;
  if(iv){if(d===1||div===2)adapt(iv,t);if(bench)bench.push([iv,w,gpuMs])}
  if(t-fpsAt>1000){fps=fpsAt?Math.round(frames*10000/(t-fpsAt))/10:0;fpsAt=t;frames=0;js=jsN?js/jsN:0;api.jsMs=js;js=0;jsN=0}
  if(s.paused&&!s.moving&&!s.touching&&!busy&&!flashing(t))return;
  raf=requestAnimationFrame(tick);
 }
 const clampv=x=>Math.max(6,Math.min(20,x)),flashing=t=>flashEnd>t/1000;let flashEnd=0;
 function wake(){if(ok&&active&&!raf&&!document.hidden)raf=requestAnimationFrame(tick)}
 const api={
  jsMs:0,
  get active(){return ok&&active},
  start(o){ // called by the page before the older renderer; false keeps the older one
   let old=false;try{old=localStorage.getItem('nx-engine')==='classic'}catch(_){}if(old)return false;
   NX=o.host;wrap=o.wrap;planet=o.planet;src=o.texture;canvas=document.createElement('canvas');canvas.id='nxScene';canvas.className='nx-scene';canvas.setAttribute('aria-hidden','true');
   try{gl=canvas.getContext('webgl',{alpha:true,premultipliedAlpha:true,antialias:false,depth:false,stencil:false,preserveDrawingBuffer:false,powerPreference:'high-performance'})}catch(_){}
   if(!gl)return false;
   level=saved();
   try{wrap.append(canvas);build()}catch(e){console.warn('cena indisponível',e);canvas.remove();gl=null;return false}
   ok=true;startAt=now();touchAt=startAt;wrap.classList.add('scene');document.body.classList.add('scene');measure();
   if(window.ResizeObserver)new ResizeObserver(()=>{measure();wake()}).observe(wrap);window.addEventListener('resize',()=>{measure();wake()});
   canvas.addEventListener('webglcontextlost',e=>{e.preventDefault();ready=false;on=0;buf={};planet.classList.remove('globe-ready')});
   canvas.addEventListener('webglcontextrestored',()=>{try{on=0;build();wake()}catch(e){console.warn(e)}});
   document.addEventListener('visibilitychange',()=>{if(document.hidden){if(raf)cancelAnimationFrame(raf);raf=0;last=0}else{startAt=now();wake()}});
   document.addEventListener('pointerdown',()=>{touchAt=now();wake()},{passive:true,capture:true});return true},
  wake,measure,
  setStars(list){fixed=list.filter(s=>!s.lite).concat(list.filter(s=>s.lite));lite=fixed.filter(s=>!s.lite).length;full=fixed.length;pack();wake()},
  setLive(list){live=list;pack();wake()},
  /* only what changed is sent again: the same list leaves the graphics memory alone */
  setSurface(list){const sig=JSON.stringify(list.map(s=>[s.key,s.c,s.live,s.show&&s.label,s.s]));if(sig===api._sig)return false;api._sig=sig;const old=new Map(surf.map(s=>[s.key,s]));surf=list;for(const s of surf){const o=old.get(s.key);if(o)s.end=o.end}if(gl&&buf.surf){packSurf();atlasQ=0}wake();return true},
  surface(){const o=NX.orbit,b=canvas.getBoundingClientRect(),R=rad*o.zoom*1.006,cx=b.left+b.width/2,cy=b.top+b.height/2,cy_=Math.cos(o.yaw),sy=Math.sin(o.yaw),cp=Math.cos(o.pitch),sp=Math.sin(o.pitch);
   return surf.map(s=>{const[x,y,z]=s.d,ax=cy_*x+sy*z,az=cy_*z-sy*x,ny=cp*y-sp*az,nz=sp*y+cp*az;return{s,x:cx+ax*R,y:cy-ny*R,front:nz>.12,depth:nz}})},
  setMode(m){mode=m;div=1;slow=good=cap=0;win=[];if(m==='auto'){level=saved()}wake()},
  /* positions are only worked out when somebody touches the ring */
  placed(){const b=canvas.getBoundingClientRect(),R=rad,cx=b.left+b.width/2,cy=b.top+b.height/2,cr=Math.cos(ROT),sr=Math.sin(ROT);return fixed.concat(live).map(s=>{const a=s.a+s.v*T,sa=Math.sin(a),x=Math.cos(a)*s.r*R,y=sa*s.r*R*TILT+s.dy*R;return{s,x:cx+x*cr-y*sr,y:cy+x*sr+y*cr,front:sa>=0}})},
  flash(s,f=1){s.end=now()/1000+f/.8;flashEnd=Math.max(flashEnd,s.end);const q_=surf.indexOf(s);if(q_>=0&&buf.surf){packSurf();wake();return}const l=live.indexOf(s),i=l<0?fixed.indexOf(s):l;if(i<0||!buf.live)return;gl.bindBuffer(gl.ARRAY_BUFFER,l<0?buf.fixed:buf.live);gl.bufferSubData(gl.ARRAY_BUFFER,i*48+44,new Float32Array([s.end]));wake()},
  stats(){const e=gl&&gl.getExtension('WEBGL_debug_renderer_info');return{engine:'nova',fps,js:Math.round(api.jsMs*100)/100,gpu:gpuMs===null?null:Math.round(gpuMs*10)/10,scale:Math.round(scale()*100)/100,level,mode,div,width:canvas.width,height:canvas.height,gpuName:e?String(gl.getParameter(e.UNMASKED_RENDERER_WEBGL)):''}},
  bench(on_){if(on_){bench=[];return}const b=bench||[];bench=null;return b}
 };
 return api;
})();
})();
