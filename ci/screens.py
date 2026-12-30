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

def has(label):
    return any(label in (n.get("text"), n.get("content-desc")) for n in nodes())

def openmotion():
    fresh(); tap("Ещё"); tap("Прямоугольник",5); tap("Меню",4)
    if not has("Анимация"): dump("меню"); swipe(540,2000,540,900,600)
    tap("Анимация",4)

def up():
    for i in range(3): swipe(540,1750,540,2200,200,1)

def panelback():
    up(); tap("Назад",3,True)

def down():
    swipe(540,2150,540,1800,600)

if WHAT=="tabs":
    start(); shot("01-home"); dump("home")
    mid_tab("Проекты","02-mid"); shot("03-projects")
    mid_tab("Настройки","04-mid"); shot("05-settings")

elif WHAT=="comp":
    for tag,label in (("bar","Navigation bar"),("flex","Navigation bar (flexible)")):
        fresh(); tap("Ещё"); tap("Компоненты",4); dump("панель")
        tap("Поиск компонента",4)
        adb("shell","input","text","flexible" if tag=="flex" else "Navigation%sbar"); time.sleep(3); back()
        shot(tag+"-0-list"); tap(label,4); shot(tag+"-1-inserted"); dump("вставлен")
        if not tap("Играть",4):
            tap("Ещё"); tap("Играть",4)
        shot(tag+"-2-play")
        first=adb("exec-out","screencap","-p")
        hit=None
        for y in range(700,2100,70):
            adb("shell","input","tap","850",str(y)); time.sleep(1.5)
            now=adb("exec-out","screencap","-p")
            if len(now)!=len(first) and now!=first: hit=y
            if hit: break
        print(tag,"попали по y =",hit,flush=True)
        time.sleep(2); shot(tag+"-3-third",False)
        if hit:
            adb("shell","input","tap","230",str(hit))
            shot(tag+"-4-mid",False); time.sleep(2); shot(tag+"-5-first",False)
        alive(tag)

else:
    openmotion(); shot("40-list"); dump("list")
    tap("+ Новый пустой слот"); shot("41-empty"); dump("empty")
    tap("Записать по кадрам"); shot("42-rec"); dump("rec")
    swipe(300,700,300,500,500)
    tap("+0.50",2,True); swipe(300,500,800,900,500); shot("43-recorded"); alive("pose")
    down(); shot("43b-sliders")
    swipe(540,1800,540,2150,600)
    tap("Готово",2,True); shot("44-filled"); dump("filled"); alive("done")
    down(); shot("44b-tracks")
    if tap("Скорость движения",3): down(); shot("44c-curves"); alive("curves")
    panelback(); shot("45-list")
    for i in range(3):
        if has("+ Новый пустой слот"): break
        down()
    tap("+ Новый пустой слот")
    if tap("Взять шаблон",5):
        shot("46-catalog"); dump("catalog")
        if tap("Появление",3): shot("46b-enter")
        for i in range(14):
            if has("Пружинное появление"): break
            swipe(540,1900,540,700,400,1)
        if not tap("Пружинное появление",5): tap("Закрыть",3)
        shot("47-template"); alive("template")
    panelback()
    for i in range(3):
        if has("+ Новый пустой слот"): break
        down()
    tap("+ Новый пустой слот")
    if tap("Вести пальцем",4):
        shot("48-live-wait")
        swipe(250,600,850,850,2000,4); shot("49-live"); dump("live"); alive("live")
    panelback(); shot("50-list"); dump("list end")
    tap("Экран и видео",3); shot("51-screen")
logger.kill()
