"""Draws the shaders outside the game: look.py orb|void out.png [time]"""
import sys, moderngl, numpy as np
from PIL import Image
S='/home/claude/cursed/src/main/resources/assets/cursedflow/shaders/core/'
c=moderngl.create_standalone_context(backend='egl'); _r=np.random.default_rng(11).integers(0,256,(256,256),dtype=np.uint8); NOISE=c.texture((256,256),4,np.dstack([_r,np.roll(np.roll(_r,-17,0),-37,1),_r,np.full_like(_r,255)]).tobytes()); NOISE.filter=(moderngl.LINEAR,)*2; NOISE.use(5); what,out=sys.argv[1:3]; T=float(sys.argv[3]) if len(sys.argv)>3 else 3.3
if what=='orb':
    W,H=1280,340
    y,x=np.mgrid[0:H,0:W]; g=(((x//20+y//20)%2)*26+70+y*.2).astype('u1'); bg=np.dstack([g*0.8,g,g*0.75]).astype('u1')
    t=c.texture((W,H),3,bg.tobytes()); fbo=c.simple_framebuffer((W,H),4); fbo.use()
    p=c.program(vertex_shader=open(S+'orb.vsh').read(),fragment_shader=open(S+'orb.fsh').read())
    if 'Sampler5' in p: p['Sampler5'].value=5
    c.clear(); fbo.color_attachments[0].write(np.dstack([bg,np.full((H,W),255,'u1')]).tobytes()) if hasattr(fbo.color_attachments[0],'write') else None
    I=np.eye(4,dtype='f4').tobytes()
    for n in('ModelViewMat','ProjMat'): p[n].write(I)
    p['Size'].value=(W,H); p['Time'].value=T; t.use(0); p['Sampler0'].value=0
    c.enable(moderngl.BLEND); c.blend_func=moderngl.ONE,moderngl.ONE_MINUS_SRC_ALPHA
    v=[]
    for i in range(7):
        cx=-.86+i*.286; w=.143; h=w*W/H
        q=[(cx-w,-h,0,0),(cx+w,-h,1,0),(cx+w,h,1,1),(cx-w,-h,0,0),(cx+w,h,1,1),(cx-w,h,0,1)]
        for a,b,u,w2 in q: v+=[a,b,0,u,w2,i/8,1,(3 if i==6 else 18)/60,.3]
    vb=c.buffer(np.array(v,'f4').tobytes()); c.vertex_array(p,[(vb,'3f 2f 4f','Position','UV0','Color')]).render()
elif what=='flame':
    W,H=900,420; fbo=c.simple_framebuffer((W,H),4); fbo.use(); c.clear(.32,.38,.34)
    p=c.program(vertex_shader='#version 150\nin vec2 P; in vec2 U; in vec4 C; out vec2 u; out vec4 k; void main(){u=U;k=C;gl_Position=vec4(P,0,1);}',fragment_shader=open(S+'flame.fsh').read()); p['Sampler5'].value=5; p['GameTime'].value=T/60
    c.enable(moderngl.BLEND); c.blend_func=moderngl.ONE,moderngl.ONE_MINUS_SRC_ALPHA; v=[]
    for i,(s,col) in enumerate(((7,(.3,.65,1)),(307,(.3,.65,1)),(320,(1,.35,.3)),(333,(.4,1,.5)))):
        x0=-.95+i*.48; x1=x0+.44
        for a,b,u0,w0 in((x0,-.9,.002,0),(x1,-.9,.998,0),(x1,.9,.998,1),(x0,-.9,.002,0),(x1,.9,.998,1),(x0,.9,.002,1)): v+=[a,b,s+u0,w0,*col,1]
    c.vertex_array(p,[(c.buffer(np.array(v,'f4').tobytes()),'2f 2f 4f','P','U','C')]).render()
else:
    K=2. if what=='gamble' else 3. if what=='hands' else 5. if what=='garden' else 4. if what=='beach' else 1.
    W,H=1100,620; fbo=c.simple_framebuffer((W,H),4); fbo.use()
    src=open(S+'domain.fsh').read(); import re
    i=src.index('void main() {'); src=src[:i]
    src+='''
in vec2 q; void main(){ vec3 d=normalize(vec3(q.x*1.35*1.77*.55+DX,q.y*.75+.12,-1.)); vec3 c;
 vec3 o=vec3(0.,2.6,7.); if(d.y<0.){ vec3 w=o+d*(2.6/-d.y); c=Kind>4.5?gardenFloor(w,o,d):Kind>3.5?beachFloor(w,o,d):Kind>2.5?palmFloor(w,o,d):Kind>1.5?platform(w,o,d):voidFloor(w,d);} else c=Kind>4.5?gardenSky(o,d):Kind>3.5?beachSky(o,d):Kind>2.5?palmSky(o,d):Kind>1.5?hall(o,d):voidSky(d); outColor=vec4(c,1.); }'''
    outname=re.search(r'out vec4 (\w+);',src).group(1); src=src.replace('outColor=',outname+'=').replace('DX',(sys.argv[4] if len(sys.argv)>4 else '0.'))
    src=re.sub(r'^in vec2 (?!q)\w+;.*$','',src,flags=re.M) if False else src
    vs='#version 150\nin vec2 P; out vec2 q; out vec2 uv; out vec2 texCoord; void main(){q=P;uv=P*.5+.5;texCoord=uv;gl_Position=vec4(P,0,1);}'
    p=c.program(vertex_shader=vs,fragment_shader=src)
    if 'Sampler5' in p: p['Sampler5'].value=5
    for n,val in(('Time',T),('Cam',(0,2.6,7.)),('Kind',K),('Reels',(6.,6.,2.3)),('Blur',(0,0,.5)),('Lamp',(1.,.62,.15)),('Heat',.6),('Race',.62),('Scene',4.),('Wake',.3)):
        if n in p:p[n].value=val
    print([n for n in p])
    vb=c.buffer(np.array([-1,-1,3,-1,-1,3],'f4').tobytes()); c.vertex_array(p,[(vb,'2f','P')]).render()
im=Image.frombytes('RGBA',(W,H),fbo.read(components=4)).transpose(1)
if what=='orb':
    a=np.asarray(im).astype(float); B=np.flipud(bg).astype(float); k=a[...,3:]/255; im=Image.fromarray(np.clip(a[...,:3]+0*B+(B*(1-k) if fbo is None else 0),0,255).astype('u1'))
im.convert('RGB').save(out)
