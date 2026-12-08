"""Play the unmodified APK using only ADB touches and screen observations."""
import collections
import io
import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path
from PIL import Image

OUT=Path("artifacts/extended")
OUT.mkdir(parents=True, exist_ok=True)
DIRECTIONS={"Right":(1,0),"Down":(0,1),"Left":(-1,0),"Up":(0,-1)}
TARGET=12

def adb(*args):
    return subprocess.check_output(["adb",*args],timeout=40)
def shell(command):
    return adb("shell",command)
def dump(name):
    shell("uiautomator dump /sdcard/extended.xml >/dev/null")
    data=adb("exec-out","cat","/sdcard/extended.xml")
    (OUT/(name+".xml")).write_bytes(data)
    return list(ET.fromstring(data).iter("node"))
def capture(name=None):
    data=adb("exec-out","screencap","-p")
    if name: (OUT/(name+".png")).write_bytes(data)
    return Image.open(io.BytesIO(data)).convert("RGB")
def bounds(node):
    return tuple(map(int,re.findall(r"\d+",node.get("bounds"))))
def center(node):
    x,y,X,Y=bounds(node)
    return (x+X)//2,(y+Y)//2
def click(pos):
    return "input tap %d %d"%pos
def plus(p,d):
    return p[0]+d[0],p[1]+d[1]
def legal(p):
    return 0<=p[0]<20 and 0<=p[1]<20
def reverse(d):
    return -d[0],-d[1]
def report(message):
    print(message,flush=True)
    with (OUT/"play-log.txt").open("a") as f: f.write(message+"\n")

class Player:
    def __init__(self,attempt):
        self.attempt=attempt
        shell("am force-stop com.example.snake; am start -W -n com.example.snake/.MainActivity")
        nodes=dump("initial-%d"%attempt)
        assert any(n.get("text")=="Ready to play" for n in nodes)
        self.buttons={label:center(next(n for n in nodes if n.get("text")==label and n.get("clickable")=="true")) for label in ["Start",*DIRECTIONS]}
        board=next(n for n in nodes if n.get("content-desc","").startswith("Game board."))
        x,y,X,Y=bounds(board)
        side=min(X-x,Y-y)
        density=int(re.findall(r"\d+",shell("wm density").decode())[-1])/160
        margin=round(8*density)
        self.cell=(side-2*margin)/20
        self.x0=(x+X-side)/2+margin
        self.y0=(y+Y-side)/2+margin
        self.body=((7,10),(6,10),(5,10))
        self.direction=(1,0)
        self.food=(9,10)
        self.moves=0
        self.paused=False
        observed=self.observe(capture())
        assert observed==(self.body[0],set(self.body),self.food),observed
    def observe(self,im):
        head=None; occupied=set(); food=None
        for y in range(20):
            for x in range(20):
                px=round(self.x0+(x+.5)*self.cell)
                py=round(self.y0+(y+.5)*self.cell)
                c=im.getpixel((px,py))
                if c==(216,245,168):
                    head=(x,y);occupied.add((x,y))
                elif c==(146,214,111):occupied.add((x,y))
                elif c==(255,160,106):food=(x,y)
        if head is None or food is None:
            raise AssertionError(("Board recognition failed",head,food,len(occupied)))
        return head,occupied,food
    def step(self,d,n):
        # Use actual Start/Resume, direction and Pause buttons. Pause between
        # straight segments so screenshots can be analyzed without game ticks.
        assert d!=reverse(self.direction)
        label=next(k for k,v in DIRECTIONS.items() if v==d)
        cmds=[click(self.buttons["Start"])]
        if d!=self.direction:cmds.append(click(self.buttons[label]))
        cmds+=["sleep %.3f"%(n*.5+.10),click(self.buttons["Start"])]
        shell("; ".join(cmds))
        time.sleep(.06)
        im=capture()
        head,occupied,food=self.observe(im)
        old=self.body[0]
        delta=(head[0]-old[0],head[1]-old[1])
        actual=delta[0]*d[0]+delta[1]*d[1]
        if actual<=0 or delta!=(actual*d[0],actual*d[1]):
            im.save(OUT/("unexpected-%d-%d.png"%(self.attempt,self.moves)))
            raise AssertionError(("Unexpected movement",old,head,d,n,actual))
        body=self.body
        for k in range(actual):
            next_head=plus(body[0],d)
            # Normally at most one food can be collected within a segment.
            grow=next_head==self.food
            body=(next_head,)+body if grow else (next_head,)+body[:-1]
        if set(body)!=occupied:
            im.save(OUT/("unexpected-%d-%d.png"%(self.attempt,self.moves)))
            raise AssertionError(("Observed body differs from predicted trajectory",body,occupied))
        self.body,self.food,self.direction=body,food,d
        self.moves+=actual
        self.paused=True
        report("attempt=%d move=%d head=%s length=%d food=%s requested=%d actual=%d"%(self.attempt,self.moves,head,len(body),food,n,actual))
    def food_path(self):
        # BFS over grid and incoming direction. Treat the currently occupied
        # body as an obstacle; the actual body is re-observed after each segment.
        q=collections.deque([(self.body[0],self.direction,[])])
        seen={(self.body[0],self.direction)}
        obstacles=set(self.body)
        while q:
            p,d,path=q.popleft()
            if p==self.food:return path
            for e in DIRECTIONS.values():
                if e==reverse(d):continue
                v=plus(p,e)
                if not legal(v) or v in obstacles or (v,e) in seen:continue
                seen.add((v,e));q.append((v,e,path+[e]))
        # If boxed in, permit the tail to vacate by making a safe move.
        for e in DIRECTIONS.values():
            if e!=reverse(self.direction) and legal(plus(self.body[0],e)) and plus(self.body[0],e) not in self.body[:-1]:
                return [e]
        raise AssertionError("No safe path")
    def grow(self):
        while len(self.body)<TARGET and self.moves<450:
            path=self.food_path()
            d=path[0]; n=0
            for e in path:
                if e!=d:break
                n+=1
            # Keep straight runs moderate and protect against a late pause.
            n=min(n,7)
            p=self.body[0]; safe=0
            for _ in range(n+1):
                p=plus(p,d)
                if not legal(p) or p in self.body:break
                safe+=1
            if n>1 and safe==n:n-=1
            self.step(d,n)
        assert len(self.body)>=TARGET,(len(self.body),self.moves)
    def collision_path(self):
        # Search valid move sequences that approach an occupied body cell;
        # prefer the penultimate/third-from-last segment. The last cell is
        # allowed to vacate on a non-growing tick under normal Snake rules.
        q=collections.deque([(self.body,self.direction,[])])
        seen={(self.body,self.direction)}
        fallback=None
        while q:
            body,d,path=q.popleft()
            if len(path)>8:continue
            for e in DIRECTIONS.values():
                if e==reverse(d):continue
                v=plus(body[0],e)
                if not legal(v) or v==self.food:continue
                if v in body[:-1]:
                    index=body.index(v)
                    candidate=(path+[e],index)
                    if index>=len(body)-3:return candidate
                    if fallback is None:fallback=candidate
                    continue
                b=(v,)+body[:-1]
                if (b,e) not in seen:
                    seen.add((b,e));q.append((b,e,path+[e]))
        if fallback:return fallback
        raise AssertionError("No self collision route")
    def collide(self):
        # Re-plan each segment from the actual observed snake state.
        for _ in range(30):
            route,index=self.collision_path()
            if len(route)==1:
                d=route[0]; target=plus(self.body[0],d)
                assert target in self.body[:-1]
                nodes=dump("before-self-collision")
                assert any(n.get("text")=="Paused" for n in nodes)
                assert any(n.get("text")=="Length: "+str(len(self.body)) for n in nodes)
                capture("before-self-collision")
                label=next(k for k,v in DIRECTIONS.items() if v==d)
                report("Collision target=%s, head=%s, body index=%d, length=%d"%(target,self.body[0],index,len(self.body)))
                cmds=[click(self.buttons["Start"])]
                if d!=self.direction:cmds.append(click(self.buttons[label]))
                shell("; ".join(cmds))
                time.sleep(1.0)
                nodes=dump("self-collision")
                assert any(n.get("text")=="Game over - Self collision" for n in nodes),[n.get("text") for n in nodes]
                assert any(n.get("text")=="Length: "+str(len(self.body)) for n in nodes)
                assert any(n.get("text")=="Score: "+str(len(self.body)-3) for n in nodes)
                capture("self-collision")
                result={"result":"PASS","length":len(self.body),"score":len(self.body)-3,"moves":self.moves,"head":self.body[0],"collision_cell":target,"collision_body_index":index,"direction":label,"state":"Game over - Self collision","method":"ADB touch controls and screenshot-based steering; no game-state injection"}
                (OUT/"result.json").write_text(json.dumps(result,indent=2)+"\n")
                report(json.dumps(result))
                return
            # The first move is safe, but may be followed by an occupied cell.
            self.step(route[0],1)
        raise AssertionError("Unable to reach collision target")

for attempt in range(1,4):
    try:
        p=Player(attempt)
        p.grow()
        capture("long-snake")
        p.collide()
        break
    except Exception as exc:
        report("Attempt %d failed: %r"%(attempt,exc))
        if attempt==3:raise
