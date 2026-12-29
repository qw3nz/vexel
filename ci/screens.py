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

if WHAT=="icons":
    def expand(): swipe(540,1160,540,200,600,3)
    def tile():
        t=[c for c in clickables() if 150<c[2]-c[0]<320 and 150<c[3]-c[1]<360 and c[1]>500 and c[3]<2150]
        print("плитки",t[:4],flush=True)
        return ((t[0][0]+t[0][2])//2,(t[0][1]+t[0][3])//2) if t else None
    fresh(); tap("Ещё"); tap("Иконки",20); expand(); shot("01-gallery")
    if tap("Нарисовать свою",5):
        tap("Круг",2); swipe(250,400,850,1000); tap("Прямоугольник",2); swipe(400,550,700,850)
        shot("02-studio"); tap("Сохранить",6); shot("03-after-save"); dump("after save"); alive("save")
    t=tile()
    if t:
        swipe(t[0],t[1],t[0],t[1],1000,4); shot("04-code"); dump("code")
        if tap("Compose",3): shot("05-compose")
        tap("Закрыть",3); alive("code from gallery")
        t=tile()
        if t: tapxy(t[0],t[1],4); shot("06-inserted"); alive("insert own")
    if tap("Из SVG",4): shot("07-paste"); tap("Отмена",3); alive("paste")

elif WHAT=="props":
    def tabs():
        for label in ("Заливка","Обводка","Размер","Скругление","Прозрачность","Эффекты","Раскладка","Ещё"):
            hits=[n for n in nodes() if n.get("text")==label]
            if hits:
                y=center(hits[0])[1]
                row=sorted([c for c in clickables() if c[1]<=y<=c[3] and c[2]-c[0]<600])
                if len(row)>=3: return row,y
        return [],0
    def openprops():
        fresh(); tap("Ещё"); tap("Прямоугольник",5); tap("Свойства",4)
    def pick(i):
        row,y=tabs(); print("вкладки",len(row),y,flush=True)
        if row: tapxy((row[i][0]+row[i][2])/2,y,3)
    def down(n=1):
        for i in range(n): swipe(540,1950,540,1500,800)

    openprops(); pick(1); shot("10-stroke"); down(); shot("11-stroke-b"); dump("stroke"); alive("stroke")
    openprops(); pick(5); shot("12-effects"); down(); shot("13-effects-b"); dump("effects")
    if tap("Умножение",3): shot("14-blend"); alive("blend")
    down(); shot("15-effects-c"); dump("effects c")
    if tap("Пульс",3): shot("16-pulse"); alive("loop")

    openprops()
    row,y=tabs()
    if y:
        for i in range(2): swipe(950,y,100,y,600)
        row=sorted([c for c in clickables() if c[1]<=y<=c[3] and c[2]-c[0]<600])
        print("конец вкладок",row,flush=True)
        if row: tapxy((row[-1][0]+row[-1][2])/2,y,3)
    shot("17-more"); dump("more")
    for i in range(3):
        if find("Код (SVG, Compose, XML)"): break
        down()
    shot("18-more-b"); dump("more b")
    if tap("Код (SVG, Compose, XML)",5):
        shot("19-code"); tap("Compose",3); shot("20-compose"); tap("Закрыть",3); alive("code")
    if tap("Сохранить как значок",4):
        shot("21-save-icon"); tap("Сохранить",4); alive("save from layer")

else:
    fresh()
    tap("Ещё"); tap("Компоненты",8)
    for i in range(6):
        if find("Связь"): break
        hits=[n for n in nodes() if n.get("text")=="Действия" or n.get("text")=="Контейнеры" or n.get("text")=="Навигация"]
        y=center(hits[0])[1] if hits else 1617
        swipe(450,y,750,y,700)
    tap("Связь",4); shot("30-communication"); dump("communication")
    for i in range(6):
        if find("iOS spinner"): break
        swipe(540,1900,540,1400,700)
    shot("31-loaders"); dump("loaders")
    if tap("iOS spinner",5): shot("32-inserted"); shot("33-inserted"); alive("loader")
logger.kill()
