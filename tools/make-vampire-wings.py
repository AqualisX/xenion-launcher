"""
Makes the vampire wings for the Shop: their boxes (vampire_wings.txt) and colours (wings_vampire.png,
128x64, eight 32x32 swatches), written for both the launcher and the client mod so they always match.

Lines in vampire_wings.txt (model pixels: y up from the feet, front +z, the player's right = -x):
  piece <item> <BODY> <FLAP_RIGHT|FLAP_LEFT> <glow 0/1> <phase> <pivot x y z>
  bone  <x y z> <length> <thickness> <depth> <degrees round z> <swatch>   a box from (x,y) along the angle
  box   <x y z w h d> <swatch>
Run from the repo root: python3 tools/make-vampire-wings.py
"""
import os
import math
from PIL import Image
# swatches: 0 gem, 4 bone (dark leather), 5 membrane, 6 claw, 7 vein
cols={0:(205,22,44),1:(40,30,36),2:(205,22,44),3:(40,30,36),4:(18,12,16),5:(150,24,42),6:(222,212,192),7:(86,10,24)}
img=Image.new("RGB",(128,64))
for s,c in cols.items():
    for x in range(32):
        for y in range(32): img.putpixel(((s%4)*32+x,(s//4)*32+y),c)
TEX=["app/src/main/res/drawable-nodpi/wings_vampire.png","client-mod/src/main/resources/assets/xenion-client/textures/cosmetic/wings_vampire.png"]
for p in TEX: img.save(p)
GEM,BONE,MEM,CLAW,VEIN=0,4,5,6,7
out=[]
def f(v): return f"{v:.3f}".rstrip("0").rstrip(".")
def piece(*a,phase=0): item,att,mo,gl,px,py,pz=a; out.append(f"piece {item} {att} {mo} {1 if gl else 0} {f(phase)} {f(px)} {f(py)} {f(pz)}")
def box(x,y,z,w,h,d,s): out.append(f"box {f(x)} {f(y)} {f(z)} {f(w)} {f(h)} {f(d)} {s}")
def bone(x1,y1,x2,y2,z,t,d,s,over=0.3):
    a=math.atan2(y2-y1,x2-x1); L=math.hypot(x2-x1,y2-y1)+2*over
    ox,oy=x1-math.cos(a)*over,y1-math.sin(a)*over; n=math.ceil(L/12)
    for i in range(n): out.append(f"bone {f(ox+math.cos(a)*L*i/n)} {f(oy+math.sin(a)*L*i/n)} {f(z)} {f(L/n)} {f(t)} {f(d)} {f(math.degrees(a))} {s}")
def wing(sign):
    X=lambda x: x*sign
    z,zm=-3.7,-3.45
    S,E,W=(2.0,22.0),(7.0,25.5),(11.0,27.0)
    tips=[(19.5,26.0),(20.5,19.5),(17.0,13.5),(11.5,11.0)]
    body=(3.0,13.0)
    piece("vampire_wings","BODY","FLAP_RIGHT" if sign<0 else "FLAP_LEFT",False,X(1.5),21.5,-3.0)
    edge=[]; pts=tips+[body,S]
    for i in range(len(pts)-1):
        (ax,ay),(bx,by)=pts[i],pts[i+1]
        for k in range(7):
            u=k/7; mx,my=ax+(bx-ax)*u,ay+(by-ay)*u
            sag=0.26*math.sin(math.pi*u) if i<len(tips) else 0
            edge.append((mx+(W[0]-mx)*sag,my+(W[1]-my)*sag))
    edge.append(S)
    for ex,ey in edge:
        L=math.hypot(ex-W[0],ey-W[1])
        if L<0.5: continue
        bone(X(W[0]),W[1],X(ex),ey,zm,1.8 if L>6 else 1.3,0.2,MEM,over=0)
    bone(X(S[0]),S[1],X(E[0]),E[1],z,1.5,0.9,BONE); bone(X(E[0]),E[1],X(W[0]),W[1],z,1.3,0.9,BONE)
    for tx,ty in tips:
        mid=(W[0]+(tx-W[0])*.55,W[1]+(ty-W[1])*.55)
        bone(X(W[0]),W[1],X(mid[0]),mid[1],z+.05,.85,.8,BONE); bone(X(mid[0]),mid[1],X(tx),ty,z+.1,.6,.7,BONE)
        bone(X(W[0]),W[1],X(tx),ty,zm-.05,.25,.1,VEIN,over=0)
        dx,dy=tx-W[0],ty-W[1]; L=math.hypot(dx,dy)
        bone(X(tx),ty,X(tx+dx/L*1.2),ty+dy/L*1.2,z+.1,.4,.6,CLAW,over=.1)
    box(X(W[0])-.6,W[1]-.6,z-.05,1.2,1.2,1.0,BONE)
    box(X(W[0])-.35,W[1]-.35,z-.25,.7,.7,.3,GEM)  # small blood gem on the wrist, like the gloves
    bone(X(W[0]),W[1]+.4,X(W[0]+.3),W[1]+2.1,z,.5,.7,CLAW,over=.1)
    bone(X(W[0]+.3),W[1]+2.1,X(W[0]-.4),W[1]+2.8,z,.4,.6,CLAW,over=.1)
wing(-1); wing(1)
TXT=["app/src/main/res/raw/vampire_wings.txt","client-mod/src/main/resources/assets/xenion-client/cosmetic/vampire_wings.txt"]
for p in TXT:
    os.makedirs(os.path.dirname(p),exist_ok=True)
    open(p,"w").write("# made by tools/make-vampire-wings.py\n"+"\n".join(out)+"\n")
print(len(out),"lines")
