"""Прогон приложения на эмуляторе: настройки через run-as, касания по надписям, скриншоты в shots/."""
import re, subprocess, sys, time, os
import xml.etree.ElementTree as ET

PKG = "github.qwenz.vexel"
os.makedirs("shots", exist_ok=True)

def adb(*a, data=None):
    return subprocess.run(["adb", *a], input=data, capture_output=True, timeout=120).stdout

def shot(name, check=True):
    if check: nodes()
    open(f"shots/{name}.png", "wb").write(adb("exec-out", "screencap", "-p"))
    print("кадр", name, flush=True)

def nodes():
    """Узлы экрана. Окно «приложение не отвечает» от медленного эмулятора закрывается само."""
    for _ in range(4):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        x = adb("shell", "cat", "/sdcard/ui.xml")
        try:
            found = list(ET.fromstring(x).iter("node"))
            wait = [n for n in found if n.get("text") == "Wait"]
            if wait:
                a, b = center(wait[0])
                adb("shell", "input", "tap", str(a), str(b))
                time.sleep(3)
                continue
            return found
        except ET.ParseError:
            time.sleep(2)
    return []

def center(n):
    a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds")))
    return (a + c) // 2, (b + d) // 2

def find(label, last=False):
    hits = [n for n in nodes() if label in (n.get("text"), n.get("content-desc"))]
    if not hits:
        print("нет на экране:", label, "| есть:", sorted({n.get("text") or n.get("content-desc") for n in nodes()} - {""})[:60], flush=True)
        return None
    return center(hits[-1 if last else 0])

def tap(label, wait=3, last=False):
    p = find(label, last)
    if p:
        adb("shell", "input", "tap", str(p[0]), str(p[1]))
        time.sleep(wait)
    return p

def prefs(name, values):
    rows = []
    for k, v in values.items():
        if isinstance(v, bool): rows.append(f'<boolean name="{k}" value="{str(v).lower()}" />')
        elif isinstance(v, int): rows.append(f'<int name="{k}" value="{v}" />')
        else: rows.append(f'<string name="{k}">{v}</string>')
    xml = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>" + "".join(rows) + "</map>\n"
    adb("shell", f"run-as {PKG} sh -c 'mkdir -p shared_prefs && cat > shared_prefs/{name}.xml'", data=xml.encode())

def start(**extra):
    adb("shell", "am", "force-stop", PKG)
    base = {"onboarded": True, "news_seen": 102, "hints": False, "lang": "ru", "theme": 2}
    base.update(extra)
    prefs("qwel", base)
    prefs("upd", {"auto": False})
    prefs("qwel_lang", {"lang": "ru"})
    adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity")
    time.sleep(12)

def slow(k):
    adb("shell", "settings", "put", "global", "animator_duration_scale", str(k))

def mid_tab(label, name):
    """Кадр в середине переезда подсветки: анимации замедлены в 10 раз."""
    p = find(label, last=True)
    if not p: return
    slow(10)
    time.sleep(1)
    adb("shell", "input", "tap", str(p[0]), str(p[1]))
    time.sleep(0.5)
    shot(name + "-1", False)
    shot(name + "-2", False)
    slow(1)
    time.sleep(3)


def clickables():
    out=[]
    for n in nodes():
        if n.get("clickable")=="true":
            a,b,c,d=map(int,re.findall(r"\d+",n.get("bounds")))
            out.append((a,b,c,d,n.get("text") or n.get("content-desc")))
    return out

def dump(tag):
    print("== ",tag, sorted({n.get("text") or n.get("content-desc") for n in nodes()}-{""})[:80], flush=True)

def tapxy(x,y,wait=3):
    adb("shell","input","tap",str(int(x)),str(int(y))); time.sleep(wait)

def swipe(x1,y1,x2,y2,ms=500,wait=2):
    adb("shell","input","swipe",str(x1),str(y1),str(x2),str(y2),str(ms)); time.sleep(wait)

def back():
    adb("shell","input","keyevent","4"); time.sleep(3)

def alive(tag):
    c=adb("logcat","-d","-b","crash").decode(errors="replace")
    adb("shell","true")
    if "qwenz" in c:
        print("=== ПАДЕНИЕ после",tag,"==="); print(c[-6000:]); adb("logcat","-c","-b","crash")

import sys
WHAT=sys.argv[1]
logfile=open("shots/logcat.txt","wb")
adb("logcat","-G","16M"); adb("logcat","-c")
logger=subprocess.Popen(["adb","logcat"],stdout=logfile)
adb("shell","settings","put","global","hide_error_dialogs","1")
time.sleep(60)
def fresh():
    start(); tap("Пустой лист",10); tap("Пропустить",3)

def hold(label):
    p=find(label)
    if p: swipe(p[0],p[1],p[0],p[1],900,3)
    return p


import json
marks={}
def rec(name):
    global T0,proc,cur
    cur=name; marks[name]=[]
    proc=subprocess.Popen(["adb","shell","screenrecord","--bit-rate","8000000","/sdcard/%s.mp4"%name])
    time.sleep(1.5); T0=time.time()
def mark(tag,x=None,y=None): marks[cur].append([tag,round(time.time()-T0,2),x,y]); print("метка",cur,marks[cur][-1],flush=True)
def stop():
    mark("end"); adb("shell","pkill","-INT","screenrecord"); proc.wait(timeout=30); time.sleep(3)
    adb("pull","/sdcard/%s.mp4"%cur,"shots/%s.mp4"%cur)
    json.dump(marks,open("shots/marks.json","w"),ensure_ascii=False)
def pos(label):
    p=find(label); print("где",label,p,flush=True); return p
def hit(p,tag,wait=1.2):
    if not p: return
    mark(tag,p[0],p[1]); adb("shell","input","tap",str(p[0]),str(p[1])); time.sleep(wait)
def draw(tag,x1,y1,x2,y2,ms=900):
    mark(tag,x2,y2); swipe(x1,y1,x2,y2,ms,1.0)
def fresh():
    start(); tap("Пустой лист",10); tap("Пропустить",3)

adb("shell","settings","put","system","show_touches","1")

# 1. рисуем значок
fresh(); tap("Ещё"); tap("Иконки",20); swipe(540,1160,540,200,600,3)
if tap("Нарисовать свою",6):
    circle,rect,save=pos("Круг"),pos("Прямоугольник"),pos("Сохранить")
    rec("studio")
    hit(circle,"circle"); draw("draw1",250,400,850,1000,1500)
    hit(rect,"rect"); draw("draw2",400,550,700,850,1200)
    draw("width",540,1950,800,1950,1200)
    hit(save,"save",4)
    stop()

# 2. пульс
fresh(); tap("Ещё"); tap("Прямоугольник",5); tap("Свойства",4)
for label in ("Заливка",):
    hits=[n for n in nodes() if n.get("text")==label]
y=center(hits[0])[1] if hits else 1500
row=sorted([c for c in clickables() if c[1]<=y<=c[3] and c[2]-c[0]<600])
print("вкладки",len(row),y,flush=True)
if len(row)>5:
    tapxy((row[5][0]+row[5][2])/2,y,3)
    for i in range(2): swipe(540,1950,540,1500,800)
    p=pos("Пульс")
    rec("pulse")
    time.sleep(1); hit(p,"pulse",1.5)
    mark("close"); adb("shell","input","keyevent","4"); time.sleep(5)
    stop()

# 3. индикаторы
fresh(); tap("Ещё"); tap("Компоненты",8)
tap("Поиск компонента",3); adb("shell","input","text","spinner"); time.sleep(5)
adb("shell","input","keyevent","111"); time.sleep(3)
p=pos("iOS spinner")
if p:
    rec("loader")
    time.sleep(1); hit(p,"spinner",2)
    mark("close"); adb("shell","input","keyevent","4"); time.sleep(6)
    stop()
logger.kill()
