#!/usr/bin/env python3
"""Builds preview/gatebound.html from preview/models.json (the same geo + animations the mod loads)."""
import json, os, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
data = open(os.path.join(ROOT, 'preview/models.json')).read()
three = open(sys.argv[1]).read()
PAGE = r'''<meta charset="utf-8"><title>Gatebound 0.1 models</title>
<style>
html,body{margin:0;height:100%;background:#07080d;overflow:hidden;font:13px/1.4 ui-monospace,Menlo,monospace;color:#dfe6f3}
canvas{display:block;touch-action:none}header{position:fixed;left:14px;top:12px;pointer-events:none}
h1{margin:0;font-size:18px;letter-spacing:.16em;text-transform:uppercase}header p{margin:3px 0 0;color:#8b96ad}
nav{position:fixed;left:0;right:0;display:flex;gap:6px;justify-content:center;flex-wrap:wrap;padding:0 8px}
#models{bottom:52px}#anims{bottom:12px}
button{font:inherit;color:#dfe6f3;background:#141826;border:1px solid #333c55;border-radius:6px;padding:7px 11px;cursor:pointer}
button[aria-pressed=true]{border-color:#59e3ff;color:#59e3ff}
</style>
<header><h1 id="title"></h1><p id="sub"></p></header><nav id="models"></nav><nav id="anims"></nav>
<script>/*THREE*/</script>
<script>
const DATA=/*DATA*/;
const INFO={gloomfang:['Gloomfang','Pack hunter · bite, pounce, tail swipe'],hollowmaw:['Hollowmaw','Den alpha · claw, charge, howl, leap'],
 arbiter:['The Arbiter','Buried god of the shrine · about 13 blocks tall'],sentinel:['Temple Sentinel','Moves only while nobody is watching it'],cantor:['Cantor','The second law: praise'],assessor:['Assessor','Hunters Association, one in every village'],smith:['Weaponsmith','Buys and sells hunter weapons'],artificer:['Artificer','Essence stones and artifacts'],eval_stone:['Evaluation Stone','Reads your mana'],bolt:['Mana Bolt','Tinted per class in game'],gate:['Blue Gate','E-rank entrance']};
const R=new THREE.WebGLRenderer({antialias:true,preserveDrawingBuffer:true});R.setPixelRatio(Math.min(devicePixelRatio,2));document.body.appendChild(R.domElement);
const S=new THREE.Scene();S.background=new THREE.Color(0x07080d);
const C=new THREE.PerspectiveCamera(34,1,1,4000);
S.add(new THREE.HemisphereLight(0xaab8e8,0x241c2c,.85));
const key=new THREE.DirectionalLight(0xffe2c0,.75);key.position.set(-60,140,-120);S.add(key);
const rim=new THREE.DirectionalLight(0x4f8cff,.6);rim.position.set(100,60,120);S.add(rim);
const grid=new THREE.GridHelper(320,20,0x3a4160,0x20243a);S.add(grid);
const D=Math.PI/180;
function uvBox(g,u,v,w,h,d,W){const F=[[u+d+w,v+d,d,h],[u,v+d,d,h],[u+d,v,w,d],[u+d+w,v,w,d],[u+d+w+d,v+d,w,h],[u+d,v+d,w,h]];
 const a=g.attributes.uv;F.forEach(([x,y,fw,fh],i)=>{const x0=x/W,x1=(x+fw)/W,y0=1-y/W,y1=1-(y+fh)/W;
 [[x0,y0],[x1,y0],[x0,y1],[x1,y1]].forEach((p,j)=>a.setXY(i*4+j,p[0],p[1]))});a.needsUpdate=true}
function tex(src){const t=new THREE.TextureLoader().load(src);t.magFilter=t.minFilter=THREE.NearestFilter;t.generateMipmaps=false;return t}
function build(m){
 const geo=m.geo['minecraft:geometry'][0],W=geo.description.texture_width;
 const mat=new THREE.MeshLambertMaterial({map:tex(m.tex),transparent:true,alphaTest:.1});
 const glow=new THREE.MeshBasicMaterial({map:tex(m.glow),transparent:true,alphaTest:.1,polygonOffset:true,polygonOffsetFactor:-1});
 const root=new THREE.Group(),bones={};
 for(const b of geo.bones){const g=new THREE.Group();g.userData.pivot=[-b.pivot[0],b.pivot[1],b.pivot[2]];bones[b.name]=g;
  const par=b.parent?bones[b.parent]:null,pp=par?par.userData.pivot:[0,0,0];
  g.userData.base=g.userData.pivot.map((v,i)=>v-pp[i]);g.position.set(...g.userData.base);(par||root).add(g);
  for(const c of b.cubes||[]){const[w,h,d]=c.size,f=2*(c.inflate||0),bg=new THREE.BoxGeometry(Math.max(w+f,.02),Math.max(h+f,.02),Math.max(d+f,.02));uvBox(bg,c.uv[0],c.uv[1],w,h,d,W);
   const at=[-(c.origin[0]+w/2),c.origin[1]+h/2,c.origin[2]+d/2];
   const holder=new THREE.Group();const pv=c.pivot?[-c.pivot[0],c.pivot[1],c.pivot[2]]:at;
   holder.position.set(pv[0]-g.userData.pivot[0],pv[1]-g.userData.pivot[1],pv[2]-g.userData.pivot[2]);
   if(c.rotation){holder.rotation.order='ZYX';holder.rotation.set(-c.rotation[0]*D,-c.rotation[1]*D,c.rotation[2]*D)}
   for(const mm of[mat,glow]){const mesh=new THREE.Mesh(bg,mm);mesh.position.set(at[0]-pv[0],at[1]-pv[1],at[2]-pv[2]);holder.add(mesh)}
   g.add(holder)}}
 return{root,bones,anims:m.anim.animations}}
const built={};let cur,clip,t0=performance.now(),yaw=2.6,pitch=.22,dist=100,target=10;
function sample(keys,t){const ts=Object.keys(keys).map(Number).sort((a,b)=>a-b),get=k=>keys[Object.keys(keys).find(s=>Number(s)===k)].vector;
 if(t<=ts[0])return get(ts[0]);if(t>=ts[ts.length-1])return get(ts[ts.length-1]);
 let i=0;while(ts[i+1]<t)i++;let u=(t-ts[i])/(ts[i+1]-ts[i]);if(keys[Object.keys(keys).find(s=>Number(s)===ts[i+1])].easing!=='linear')u=(1-Math.cos(Math.PI*u))/2;const a=get(ts[i]),b=get(ts[i+1]);return a.map((v,j)=>v+(b[j]-v)*u)}
function pose(t){const M=built[cur],A=M.anims[clip];
 for(const n in M.bones){const g=M.bones[n];g.rotation.order='ZYX';g.rotation.set(0,0,0);g.position.set(...g.userData.base);g.scale.set(1,1,1)}
 for(const n in A.bones){const g=M.bones[n],c=A.bones[n];
  if(c.rotation){const v=sample(c.rotation,t);g.rotation.set(-v[0]*D,-v[1]*D,v[2]*D)}
  if(c.position){const v=sample(c.position,t);g.position.x+=-v[0];g.position.y+=v[1];g.position.z+=v[2]}
  if(c.scale){const v=sample(c.scale,t);g.scale.set(v[0]||.001,v[1]||.001,v[2]||.001)}}}
function frame(){const box={gloomfang:[92,11],hollowmaw:[165,27],arbiter:[250,54],sentinel:[110,20],cantor:[110,20],assessor:[80,16],smith:[80,16],artificer:[95,20],eval_stone:[70,12],bolt:[50,0],gate:[185,40]}[cur];dist=box[0];target=box[1]}
function show(n){for(const k in built)S.remove(built[k].root);cur=n;if(!built[n])built[n]=build(DATA[n]);S.add(built[n].root);frame();
 title.textContent=INFO[n][0];sub.textContent=INFO[n][1]+' · drag to rotate, scroll to zoom';
 for(const b of models.children)b.setAttribute('aria-pressed',b.dataset.n===n);
 anims.innerHTML='';for(const a in built[n].anims){const b=document.createElement('button');b.textContent=a;b.onclick=()=>play(a);anims.appendChild(b)}
 play(built[n].anims.idle?'idle':Object.keys(built[n].anims)[0])}
function play(a){clip=a;t0=performance.now();for(const b of anims.children)b.setAttribute('aria-pressed',b.textContent===a)}
for(const n in DATA){const b=document.createElement('button');b.textContent=INFO[n][0];b.dataset.n=n;b.onclick=()=>show(n);models.appendChild(b)}
function size(){R.setSize(innerWidth,innerHeight);C.aspect=innerWidth/innerHeight;C.updateProjectionMatrix()}addEventListener('resize',size);size();
let drag=null;const el=R.domElement;
el.onpointerdown=e=>{drag=[e.clientX,e.clientY];el.setPointerCapture(e.pointerId)};el.onpointerup=()=>drag=null;
el.onpointermove=e=>{if(!drag)return;yaw-=(e.clientX-drag[0])*.008;pitch=Math.max(-.05,Math.min(1.2,pitch+(e.clientY-drag[1])*.005));drag=[e.clientX,e.clientY]};
el.onwheel=e=>{e.preventDefault();dist=Math.max(50,Math.min(900,dist*(1+Math.sign(e.deltaY)*.08)))};
function draw(t){pose(t);const d=dist*Math.max(1,.9/C.aspect);C.position.set(Math.sin(yaw)*Math.cos(pitch)*d,target+Math.sin(pitch)*d,Math.cos(yaw)*Math.cos(pitch)*d);C.lookAt(0,target,0);R.render(S,C)}
show('hollowmaw');
window.shot=(n,a,t,y,p)=>{if(cur!==n)show(n);play(a);if(y!==undefined){yaw=y;pitch=p}draw(t)};
function loop(){const A=built[cur].anims[clip],len=A.animation_length;let t=(performance.now()-t0)/1000;
 t=A.loop===true?t%len:Math.min(len,t%(len+1));draw(t);requestAnimationFrame(loop)}
if(!window.STILL)requestAnimationFrame(loop);
</script>'''
out = PAGE.replace('/*DATA*/', data).replace('/*THREE*/', three)
open(os.path.join(ROOT, 'preview/gatebound.html'), 'w').write(out)
print('preview', len(out) // 1024, 'KB')
