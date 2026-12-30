/* ONIRA star: one real 3D object in the middle of the symbol, in the way of the old planet (nexus-gl.js):
   meshes and textures are made once, each frame only numbers change. No noise, atan or exp on the card.
   - core: closed lozenge-shaped solid (between octahedron and sphere) with a ready-made granulation, turning with the symbol;
   - light: three crossed planes of corona and thin crossed blades of rays, placed in the space of the symbol.
   Every plane is weighed by how much it faces the eye, so none is ever seen edge-on as a straight cut. */
(()=>{
'use strict';
const R=9, // half diagonal of the core, in units of the symbol
 HALO=22, // half side of the corona
 LON=32,LAT=20,P=1.3,TILT=.30;

const VS_HEAD='precision highp float;uniform mat3 rm;uniform vec4 box;uniform vec3 sq;uniform float sc;\n'+
 'vec4 proj(vec3 q,float back){vec3 w=rm*(q*sq);float k=340./(340.-w.z);return vec4((w.xy*k*sc+box.zw)/box.xy*2.,-w.z/500.+back,1.);}\n';
/* the core is written a little deeper than it is, so the light can lap over its limb and soften the edge */
const VS_CORE=VS_HEAD+'attribute vec3 p;attribute vec3 n;attribute vec2 t;uniform mat3 own;varying vec2 st;varying float mu;\n'+
 'void main(){vec3 q=own*p,m=rm*(own*n/sq);mu=normalize(m).z;st=t;gl_Position=proj(q,.004);}';
const FS_CORE='precision mediump float;uniform sampler2D tx;uniform vec3 c1;uniform vec3 c2;uniform vec4 k;varying vec2 st;varying float mu;\n'+
 'void main(){float m=clamp(mu,0.,1.),a=texture2D(tx,st+vec2(k.z,0.)).r,b=texture2D(tx,st*vec2(2.,1.6)+vec2(-k.z*1.7,k.z*.6)).r,g=a*.68+b*.32;\n'+
 ' float heat=g*1.75+m*m*.42-.63;vec3 deep=mix(c2,c1,.4)*.55,c=mix(deep,c1*1.08,clamp(heat*2.2,0.,1.));\n'+
 ' c=mix(c,vec3(1.,.97,.90),clamp(heat*1.7-.62,0.,.94));\n'+
 ' float rim=1.-m;rim*=rim;c+=mix(c1,vec3(1.),.15)*rim*(.25+g*.75);\n'+
 ' float al=k.y*clamp(m*4.+.25,0.,1.);gl_FragColor=vec4(min(c*k.x,1.)*al,al);}';
/* n = normal of the flat piece of light; g = x: phase of the slow breathing, y: strength */
const VS_LIGHT=VS_HEAD+'attribute vec3 p;attribute vec2 t;attribute vec3 n;attribute vec2 g;uniform float T;uniform vec3 c1;uniform vec3 c2;uniform float gain;varying vec2 st;varying vec3 col;\n'+
 'void main(){float z=dot(vec3(rm[0].z,rm[1].z,rm[2].z),n),w=z*z*g.y*gain,far=clamp(length(p)/22.,0.,1.);\n'+
 ' col=mix(c1,c2,far)*w;st=t;vec3 q=p*(1.+.055*sin(T*1.3+g.x)+.03*sin(T*.71+g.x*2.3));gl_Position=w<.012?vec4(9.,9.,0.,1.):proj(q,0.);}';
const FS_LIGHT='precision mediump float;uniform sampler2D tx;varying vec2 st;varying vec3 col;\n'+
 'void main(){float v=texture2D(tx,st).r,h=max(col.r,max(col.g,col.b));gl_FragColor=vec4((col+(vec3(h)-col)*v*v*.5)*v,0.);}';

/* ---------- made once ---------- */
const clamp=(x,a,b)=>x<a?a:x>b?b:x,smooth=(a,b,x)=>{x=clamp((x-a)/(b-a),0,1);return x*x*(3-2*x)};
function random(seed){return()=>{seed=(Math.imul(seed,1664525)+1013904223)>>>0;return seed/4294967296}}

/* point of the superellipsoid in the direction (x,y,z) and its normal */
function point(x,y,z){const s=Math.pow(Math.pow(Math.abs(x),P)+Math.pow(Math.abs(y),P)+Math.pow(Math.abs(z),P),-1/P),
 g=v=>Math.sign(v)*Math.pow(Math.abs(v*s),P-1),n=[g(x),g(y),g(z)],l=Math.hypot(n[0],n[1],n[2]),
 nn=[n[0]/l*.68+x*.32,n[1]/l*.68+y*.32,n[2]/l*.68+z*.32]; // softened, so the ridges do not look like a cut stone
 return[x*s*R,y*s*R,z*s*R,...nn]}
function mesh(){const grid=[],v=[];
 for(let j=0;j<=LAT;j++){const la=(j/LAT-.5)*Math.PI,row=[];for(let i=0;i<=LON;i++){const lo=i/LON*Math.PI*2;
   row.push([...point(Math.cos(la)*Math.sin(lo),Math.sin(la),Math.cos(la)*Math.cos(lo)),i/LON,j/LAT])}grid.push(row)}
 for(let j=0;j<LAT;j++)for(let i=0;i<LON;i++){const a=grid[j][i],b=grid[j][i+1],c=grid[j+1][i],d=grid[j+1][i+1];v.push(...a,...b,...c,...c,...b,...d)}
 return new Float32Array(v)}

/* granulation: cells, dark lanes, filaments and bright patches. Worked out in 3D on the sphere: no seam, no pinched poles */
function grain(W=256,H=128){
 const N=4096,rnd=random(7411),tab=Float32Array.from({length:N},rnd),
  hash=(x,y,z)=>(Math.imul(x,73856093)^Math.imul(y,19349663)^Math.imul(z,83492791))&(N-1),
  value=(x,y,z)=>{const ix=Math.floor(x),iy=Math.floor(y),iz=Math.floor(z);let fx=x-ix,fy=y-iy,fz=z-iz;fx*=fx*(3-2*fx);fy*=fy*(3-2*fy);fz*=fz*(3-2*fz);
   const a=(dy,dz)=>{const p=tab[hash(ix,iy+dy,iz+dz)],q=tab[hash(ix+1,iy+dy,iz+dz)];return p+(q-p)*fx},b=a(0,0)+(a(1,0)-a(0,0))*fy,c=a(0,1)+(a(1,1)-a(0,1))*fy;return b+(c-b)*fz},
  cells=(x,y,z)=>{const ix=Math.floor(x-.5),iy=Math.floor(y-.5),iz=Math.floor(z-.5);let f=9,s=9;
   for(let o=0;o<8;o++){const cx=ix+(o&1),cy=iy+(o>>1&1),cz=iz+(o>>2),h=hash(cx,cy,cz),dx=cx+.15+.7*tab[h]-x,dy=cy+.15+.7*tab[(h+1)&(N-1)]-y,dz=cz+.15+.7*tab[(h+2)&(N-1)]-z,d=dx*dx+dy*dy+dz*dz;
    if(d<f){s=f;f=d}else if(d<s)s=d}
   return[Math.sqrt(f),Math.sqrt(s)]},
  out=new Uint8Array(W*H);
 for(let j=0;j<H;j++){const la=((j+.5)/H-.5)*Math.PI,cl=Math.cos(la),y=Math.sin(la);for(let i=0;i<W;i++){const lo=(i+.5)/W*Math.PI*2,x=cl*Math.sin(lo),z=cl*Math.cos(lo),
   warp=value(x*4+11,y*4,z*4)-.5,[f,s]=cells(x*7+warp,y*7+warp,z*7+warp),lane=smooth(0,.32,s-f),
   fil=1-Math.abs(value(x*6+3,y*6+7,z*6)*2-1),big=value(x*2.3+5,y*2.3,z*2.3+9),fine=value(x*22,y*22,z*22);
  out[j*W+i]=255*clamp(.18+lane*.30+(1-f)*.20+Math.pow(fil,5)*.20+smooth(.56,.82,big)*.34-smooth(.34,.12,big)*.16+(fine-.5)*.22,0,1)}}
 return out}

/* corona: a tight glow just outside the core and tongues of uneven length; black before the edge of the square */
function halo(n=256){const rnd=random(991),ring=m=>Float32Array.from({length:m},rnd),A=ring(19),B=ring(43),C=ring(9),
 at=(t,u)=>{const m=t.length,x=u*m,i=x|0,f=x-i,s=f*f*(3-2*f);return t[i%m]*(1-s)+t[(i+1)%m]*s},out=new Uint8Array(n*n),r0=R/HALO;
 for(let y=0;y<n;y++)for(let x=0;x<n;x++){const px=(x+.5)/n*2-1,py=(y+.5)/n*2-1,r=Math.hypot(px,py),u=Math.atan2(py,px)/(Math.PI*2)+.5,
   tongue=clamp(at(A,u)*.75+at(B,u+r*.11)*.6-.42,0,1),reach=.62+.36*at(C,u)+.1*tongue,out_=Math.max(0,r-r0*.92),
   near=1/(1+out_*out_*55),far=clamp(1-out_/(reach-r0*.92),0,1),
   v=(near*.66+far*far*(.10+tongue*.75))*smooth(r0*.5,r0*.95,r)*smooth(1,.78,r);
  out[y*n+x]=255*clamp(v,0,1)}
 return out}
/* one ray: across a soft thin line that widens at the root, along it a fade to nothing */
function beam(W=64,H=128){const out=new Uint8Array(W*H);for(let y=0;y<H;y++){const v=(y+.5)/H,w=.07+.30*Math.pow(1-v,4),fade=Math.pow(1-v,1.5)*smooth(0,.12,v);
  for(let x=0;x<W;x++){const u=Math.abs((x+.5)/W*2-1),q=u/w;out[y*W+x]=255*clamp((1/(1+q*q*q*q)*.85+Math.pow(1-u,3)*.22)*fade*smooth(1,.75,u),0,1)}}return out}

/* vertex of light: position, texture, normal of its plane, phase, strength */
function light(){const v=[],quad=(c,n,g,ph)=>{for(const i of[0,1,2,2,1,3])v.push(...c[i][0],c[i][1],c[i][2],...n,ph,g)};
 const cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]],unit=a=>{const l=Math.hypot(...a);return a.map(x=>x/l)};
 // the corona: the three planes of the symbol. Their weights (normal.z squared) always add up to one
 [[[1,0,0],[0,1,0],[0,0,1]],[[0,0,1],[1,0,0],[0,1,0]],[[0,1,0],[0,0,1],[1,0,0]]].forEach(([a,b,n],i)=>{const at=(s,t)=>[[0,1,2].map(k=>(a[k]*s+b[k]*t)*HALO),(s+1)/2,(t+1)/2];
   quad([at(-1,-1),at(1,-1),at(-1,1),at(1,1)],n,.78,i*2)});
 const halo=v.length/10;
 // the rays: two crossed blades each
 const ray=(dir,len,wide,g,ph)=>{const d=unit(dir),s=unit(cross(d,Math.abs(d[2])>.9?[0,1,0]:[0,0,1])),s2=cross(d,s),from=R*.62;
   for(const side of[s,s2]){const at=(u,t)=>[d.map((x,k)=>x*(from+(len-from)*t)+side[k]*wide*(u*2-1)),u,t];quad([at(0,0),at(1,0),at(0,1),at(1,1)],cross(d,side),g,ph)}};
 ray([0,1,0],24,2.3,1.15,0);ray([0,-1,0],24,2.3,1.15,2.1);ray([1,0,0],26,2.3,1.15,4);ray([-1,0,0],26,2.3,1.15,1.2);
 [[1,1,0],[-1,1,0],[1,-1,0],[-1,-1,0]].forEach((d,i)=>ray(d,15.5,1.2,.5,i*1.7+.6));
 ray([0,0,1],17,1.8,.8,3);ray([0,0,-1],17,1.8,.8,5);
 return{data:new Float32Array(v),halo,count:v.length/10}}

function texture(gl,w,h,data,wrapS){const t=gl.createTexture(),T=gl.TEXTURE_2D;gl.activeTexture(gl.TEXTURE0);gl.bindTexture(T,t);gl.pixelStorei(gl.UNPACK_ALIGNMENT,1);
 gl.texImage2D(T,0,gl.LUMINANCE,w,h,0,gl.LUMINANCE,gl.UNSIGNED_BYTE,data);gl.pixelStorei(gl.UNPACK_ALIGNMENT,4);gl.generateMipmap(T);
 gl.texParameteri(T,gl.TEXTURE_MIN_FILTER,gl.LINEAR_MIPMAP_NEAREST);gl.texParameteri(T,gl.TEXTURE_MAG_FILTER,gl.LINEAR);
 gl.texParameteri(T,gl.TEXTURE_WRAP_S,wrapS||gl.CLAMP_TO_EDGE);gl.texParameteri(T,gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE);return t}

const own=new Float32Array(9),rm=new Float32Array(9);

window.ONIRAstar={
 R,
 build(gl,prog,make){
  const m=mesh(),l=light();
  return{
   core:prog(VS_CORE,FS_CORE,['p','n','t'],['rm','own','box','sq','sc','tx','c1','c2','k']),
   light:prog(VS_LIGHT,FS_LIGHT,['p','t','n','g'],['rm','box','sq','sc','tx','c1','c2','T','gain']),
   mesh:make(m),verts:m.length/8,rays:make(l.data),halo:l.halo,count:l.count,
   grain:texture(gl,256,128,grain(),gl.REPEAT),corona:texture(gl,256,256,halo()),beam:texture(gl,64,128,beam())};
 },
 draw(gl,S,attr,f){
  const alpha=f.alpha===undefined?1:f.alpha;if(alpha<=.004)return;
  const power=f.power||0,blink=f.blink||0,T=f.T||0,light_=f.pass==='light',p=light_?S.light:S.core,U=p.u;
  rm.set(f.rm);gl.useProgram(p.p);gl.activeTexture(gl.TEXTURE0);gl.uniform1i(U.tx,0);
  gl.uniformMatrix3fv(U.rm,false,rm);gl.uniform4f(U.box,f.box[0],f.box[1],f.box[2],f.box[3]);
  gl.uniform1f(U.sc,f.scale*(f.size===undefined?1:f.size));
  gl.uniform3f(U.sq,1+.10*blink,1-.66*blink,1); // it narrows like an eye, never down to a line
  gl.uniform3fv(U.c1,f.c1);gl.uniform3fv(U.c2,f.c2);
  if(!light_){
   const c=Math.cos(f.spin||0),s=Math.sin(f.spin||0),ct=Math.cos(TILT),st=Math.sin(TILT);
   own[0]=c;own[1]=st*s;own[2]=-ct*s;own[3]=0;own[4]=ct;own[5]=st;own[6]=s;own[7]=-st*c;own[8]=ct*c; // Rx(tilt)*Ry(spin), by columns: the axis leans to the eye
   gl.uniformMatrix3fv(U.own,false,own);gl.uniform4f(U.k,.86+.14*Math.min(1.4,power),alpha,(T*.006)%1,0);
   gl.bindTexture(gl.TEXTURE_2D,S.grain);gl.bindBuffer(gl.ARRAY_BUFFER,S.mesh);attr([[3,0],[3,12],[2,24]],32);
   gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);gl.enable(gl.CULL_FACE);gl.drawArrays(gl.TRIANGLES,0,S.verts);gl.disable(gl.CULL_FACE);
  }else{
   gl.uniform1f(U.T,T);gl.uniform1f(U.gain,(.68+.48*Math.min(1.4,power))*alpha*(1-.5*blink));
   gl.bindBuffer(gl.ARRAY_BUFFER,S.rays);attr([[3,0],[2,12],[3,20],[2,32]],40);gl.blendFunc(gl.ONE,gl.ONE);
   gl.bindTexture(gl.TEXTURE_2D,S.corona);gl.drawArrays(gl.TRIANGLES,0,S.halo);
   gl.bindTexture(gl.TEXTURE_2D,S.beam);gl.drawArrays(gl.TRIANGLES,S.halo,S.count-S.halo);
  }
 }};
})();
