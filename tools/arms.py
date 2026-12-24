"""Cursed tools: models and textures, all our own shapes. arms.py [preview.png]"""
import json, os, sys, math, numpy as np
from PIL import Image
A=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../src/main/resources/assets/cursedflow')
rng=np.random.default_rng(7)
# material -> (dark, mid, light); every material is an 8x8 tile of a 64x64 sheet, shaded across so an edge catches light
MAT=dict(ebony=((20,16,20),(38,31,37),(70,58,66)), bone=((150,140,122),(196,186,164),(232,226,208)), iron=((44,46,54),(84,88,100),(142,148,162)), steel=((116,122,136),(176,184,198),(238,243,250)),
 edge=((190,198,212),(226,232,242),(255,255,255)), rust=((66,30,24),(108,52,38),(150,84,58)), cloth=((52,44,72),(84,72,112),(126,112,158)), gold=((96,70,30),(158,122,56),(216,184,104)), pale=((128,120,150),(172,166,196),(222,218,238)), dusk=((28,30,44),(46,50,70),(80,88,116)), blood=((60,8,14),(116,18,28),(176,44,50)))
N=list(MAT)
def sheet():
    im=np.zeros((64,64,4),np.uint8)
    for i,n in enumerate(N):
        d,m,l=[np.array(c,float) for c in MAT[n]]; ox,oy=(i%8)*8,(i//8)*8
        for y in range(8):
            for x in range(8):
                k=(x/7)*.9+(rng.random()-.5)*.28+(.12 if (y+x)%5==0 else 0)-(0.18 if n in('cloth','rust') and (y//2+x//2)%2 else 0)
                c=d+(m-d)*min(1,max(0,k*2)) if k<.5 else m+(l-m)*min(1,(k-.5)*2)
                im[oy+y,ox+x]=[*np.clip(c,0,255).astype(int),255]
    return Image.fromarray(im)
def box(m,x0,y0,z0,x1,y1,z1,rot=None):
    i=N.index(m); u,v=(i%8)*2,(i//8)*2
    e=dict(**{'from':[round(q,3) for q in(x0,y0,z0)],'to':[round(q,3) for q in(x1,y1,z1)]},faces={f:dict(uv=[u+.05,v+.05,u+1.95,v+1.95],texture='#t') for f in('north','south','east','west','up','down')})
    if rot: e['rotation']=dict(origin=rot[2],axis=rot[1],angle=rot[0])
    return e
C=8
def rod(m,y0,y1,r,f=1): return [box(m,C-r,y0,C-r*f,C+r,y1,C+r*f), box(m,C-r*.99,y0+.01,C-r*f*.99,C+r*.99,y1-.01,C+r*f*.99,(45,'y',[C,(y0+y1)/2,C]))]
def cloud():                                              # three staves and what holds them together
    o=[]
    for k,(a,b) in enumerate(((-15.5,-1),(1.5,15),(17.5,32))):
        o+=rod('ebony',a,b,1.05)
        for q in(a+.8,b-2.0): o+=rod('bone',q,q+1.2,1.32)
        o+=rod('blood',(a+b)/2-1.6,(a+b)/2+1.6,1.16)
        if k<2:
            o+=[box('iron',C-.35,b,C-.9,C+.35,b+1.5,C+.9), box('iron',C-.9,b+1.0,C-.35,C+.9,b+2.5,C+.35)]
    return o
def soul():                                               # a broad pale sword, notched near the guard, hair wound round the grip
    o=rod('cloth',-9,1.4,.95,.75)
    for y in(-8,-5.6,-3.2,-.8): o.append(box('bone',C-1.05,y,C-.82,C+1.05,y+.55,C+.82))
    o+=rod('iron',-10.2,-9,1.25,.9)
    o+=[box('iron',C-2.3,1.4,C-1.0,C+2.3,2.2,C+1.0), box('gold',C-1.5,2.2,C-.7,C+1.5,3.4,C+.7), box('rust',C-3.0,1.1,C-.6,C-2.0,2.9,C+.6), box('rust',C+2.0,.7,C-.6,C+3.0,2.5,C+.6)]
    for i in range(7):                                    # a slight curve: seven pieces, each stepped back a little
        y=3.4+i*4; dx=(i/6)**2*1.5; w=1.55-(i==6)*.2
        o+=[box('pale',C-w+dx,y,C-.30,C+w*.55+dx,y+4.02,C+.30), box('edge',C+w*.55+dx,y,C-.12,C+w+dx,y+4.02,C+.12), box('dusk',C-w-.02+dx,y,C-.36,C-w+.5+dx,y+4.02,C+.36)]
    o+=[box('edge',C+.9,31.0,C-.14,C+2.6,32,C+.14)]
    return o
def spear():                                              # a short haft; the head opens round nothing, one tine longer
    o=rod('dusk',-9,6,.85)
    for y in(-7.5,-5.9,-4.3,-2.7,-1.1,.5): o+=rod('rust',y,y+.7,.98)
    o+=rod('gold',5.2,6.8,1.35)+rod('iron',-10.4,-9,1.2)
    o+=[box('iron',C-2.6,6.8,C-.6,C+2.6,8.2,C+.6)]
    o+=[box('steel',C-2.6,8.2,C-.38,C-1.2,20.5,C+.38), box('edge',C-3.1,8.8,C-.12,C-2.6,20.0,C+.12), box('edge',C-2.45,20.5,C-.2,C-1.45,23.5,C+.2), box('edge',C-2.15,23.5,C-.12,C-1.65,25,C+.12)]
    o+=[box('steel',C+1.2,8.2,C-.38,C+2.6,13.5,C+.38), box('edge',C+2.6,8.8,C-.12,C+3.1,13.2,C+.12), box('edge',C+1.5,13.5,C-.2,C+2.4,15.6,C+.2)]
    o+=[box('blood',C-1.2,8.2,C-.22,C+1.2,9.2,C+.22), box('gold',C-1.3,12.2,C-.3,C-.8,13.4,C+.3)]
    return o
def chain():                                              # a coil on the arm, a weight at the end that nobody has to see
    o=[]
    for ring,(r,z) in enumerate(((5.2,6.4),(4.7,8.0),(5.4,9.6))):
        n=12
        for i in range(n):
            a=2*math.pi*(i+.4*ring)/n; x,y=C+math.cos(a)*r,9+math.sin(a)*r; f=i%2
            o.append(box('iron' if f else 'steel',x-(1.15 if f else .75),y-(.75 if f else 1.15),z-(.35 if f else .7),x+(1.15 if f else .75),y+(.75 if f else 1.15),z+(.35 if f else .7),(45 if 0 else 0,'z',[x,y,z]) if 0 else None))
    for i in range(4): f=i%2; o.append(box('steel' if f else 'iron',C-(.8 if f else .35),3.2-i*1.7-1,C-(.35 if f else .8),C+(.8 if f else .35),3.2-i*1.7+1,C+(.35 if f else .8)))
    o+=[box('gold',C-1.1,-4.6,C-1.1,C+1.1,-3.2,C+1.1), box('dusk',C-.8,-7.2,C-.8,C+.8,-4.6,C+.8), box('edge',C-.4,-9.2,C-.4,C+.4,-7.2,C+.4)]
    return o
ARMS=dict(playful_cloud=cloud(),split_soul_katana=soul(),inverted_spear=spear(),thousand_mile_chain=chain())
def write():
    d=json.load(open(A+'/models/item/cursed_katana.json'))['display']
    sheet().save(A+'/textures/item/tools.png')
    for n,e in ARMS.items():
        q=json.loads(json.dumps(d))
        if n=='playful_cloud':
            for k in q: q[k]['scale']=[round(v*(.92 if 'hand' in k else .62 if k=='gui' else .8),3) for v in q[k].get('scale',[1,1,1])]
        if n=='thousand_mile_chain': q=dict(gui=dict(rotation=[12,24,0],translation=[0,0,0],scale=[.86]*3),ground=dict(scale=[.5]*3),fixed=dict(scale=[.8]*3),thirdperson_righthand=dict(rotation=[80,0,0],translation=[0,1,1],scale=[.62]*3),thirdperson_lefthand=dict(rotation=[80,0,0],translation=[0,1,1],scale=[.62]*3),firstperson_righthand=dict(rotation=[0,30,0],translation=[1,2,0],scale=[.55]*3),firstperson_lefthand=dict(rotation=[0,30,0],translation=[1,2,0],scale=[.55]*3))
        json.dump(dict(texture_size=[64,64],textures=dict(t='cursedflow:item/tools',particle='cursedflow:item/tools'),gui_light='front',elements=e,display=q),open(f'{A}/models/item/{n}.json','w'),separators=(',',':'))
def preview(out):
    import moderngl
    c=moderngl.create_standalone_context(backend='egl'); W,H=1500,820; f=c.framebuffer(c.renderbuffer((W,H),4,samples=4),c.depth_renderbuffer((W,H),samples=4)); g=c.simple_framebuffer((W,H),4); f.use(); c.clear(.17,.19,.20); c.enable(moderngl.DEPTH_TEST)
    p=c.program(vertex_shader='#version 330\nin vec3 P;in vec2 U;in vec3 N;uniform mat4 M;uniform mat3 R;out vec2 u;out vec3 n;void main(){u=U;n=R*N;gl_Position=M*vec4(P,1);}',fragment_shader='#version 330\nuniform sampler2D T;in vec2 u;in vec3 n;out vec4 o;void main(){vec3 q=normalize(n);float l=.38+.62*max(0.,dot(q,normalize(vec3(.4,.7,.7))))+.25*max(0.,dot(q,normalize(vec3(-.9,.1,.3))));o=vec4(texture(T,u).rgb*l,1);}')
    s=sheet(); t=c.texture((64,64),4,s.tobytes()); t.filter=(moderngl.NEAREST,)*2; t.use()
    F=dict(east=((1,0,0),[(1,0,1),(1,0,0),(1,1,0),(1,1,1)]),west=((-1,0,0),[(0,0,0),(0,0,1),(0,1,1),(0,1,0)]),up=((0,1,0),[(0,1,1),(1,1,1),(1,1,0),(0,1,0)]),down=((0,-1,0),[(0,0,0),(1,0,0),(1,0,1),(0,0,1)]),south=((0,0,1),[(0,0,1),(1,0,1),(1,1,1),(0,1,1)]),north=((0,0,-1),[(1,0,0),(0,0,0),(0,1,0),(1,1,0)]))
    for i,(name,els) in enumerate(ARMS.items()):
        for j,(yw,sc) in enumerate(((.5,1),(2.1,1))):
            v=[]
            for e in els:
                a,b=np.array(e['from'],float),np.array(e['to'],float); r=e.get('rotation')
                for fn,(nn,cs) in F.items():
                    uv=np.array(e['faces'][fn]['uv'])/16; q=[]
                    for k,cc in enumerate(cs):
                        P=a+(b-a)*np.array(cc); N_=np.array(nn,float)
                        if r:
                            an=math.radians(r['angle']); co,si=math.cos(an),math.sin(an); ro=np.array([[co,0,si],[0,1,0],[-si,0,co]]) if r['axis']=='y' else np.eye(3); P=ro@(P-r['origin'])+r['origin']; N_=ro@N_
                        q.append([*(P-[8,8,8]),uv[0] if k in(0,3) else uv[2],uv[3] if k<2 else uv[1],*N_])
                    for k in(0,1,2,0,2,3): v+=q[k]
            y,x=math.cos(yw),math.sin(yw); Ry=np.array([[y,0,x],[0,1,0],[-x,0,y]]); tl=-.42; Rz=np.array([[math.cos(tl),-math.sin(tl),0],[math.sin(tl),math.cos(tl),0],[0,0,1]]); Rx=np.array([[1,0,0],[0,math.cos(.25),-math.sin(.25)],[0,math.sin(.25),math.cos(.25)]]); R=Rx@Rz@Ry
            M=np.eye(4); z=.036; M[:3,:3]=np.diag([z*H/W,z,-z*.3])@R; M[0,3]=-.87+i*.5+j*.24; M[1,3]=0
            p['M'].write(M.T.astype('f4').tobytes()); p['R'].write(R.T.astype('f4').tobytes()); c.vertex_array(p,[(c.buffer(np.array(v,'f4').tobytes()),'3f 2f 3f','P','U','N')]).render()
    c.copy_framebuffer(g,f); Image.frombytes('RGBA',(W,H),g.read(components=4)).transpose(1).convert('RGB').save(out)
write()
if len(sys.argv)>1: preview(sys.argv[1])
