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
if WHAT=="icons":
    start()
    tap("Пустой лист",10); tap("Пропустить",3)
    # значки
    tap("Ещё"); tap("Иконки",40); shot("02-icons",False); dump("icons"); alive("icons")
    if not find("Нарисовать свою"):
        swipe(540,1900,540,900); shot("02b-icons")
    if tap("Нарисовать свою",5):
        shot("03-studio"); dump("studio")
        swipe(300,500,800,900); tap("Круг",2); swipe(300,600,700,1000); shot("04-studio-drawn"); alive("studio draw")
        swipe(540,2000,540,1500); dump("studio2")
        tap("Сохранить",5); shot("05-after-save"); dump("after save"); alive("save icon")
    if tap("Из SVG",4):
        shot("06-paste"); dump("paste"); back()
        if find("Отмена"): tap("Отмена")
    alive("paste")


elif WHAT=="props":
    # прямоугольник и свойства
    start()
    tap("Пустой лист",10); tap("Пропустить",3)
    tap("Ещё"); tap("Прямоугольник",5); shot("07-rect"); tap("Свойства",4); shot("07b-props"); dump("rect")
    def section(name):
        if find(name): return True
        cur=None
        for label in ("Заливка","Обводка","Эффекты","Размер","Прозрачность","Скругление","Раскладка","Ещё"):
            cur=find(label)
            if cur: break
        if not cur: return False
        row=sorted([c for c in clickables() if c[1]<=cur[1]<=c[3]])
        print("вкладки",row,flush=True)
        for i in range(len(row)):
            r=sorted([c for c in clickables() if c[1]<=cur[1]<=c[3]])
            if i>=len(r): break
            tapxy((r[i][0]+r[i][2])/2,(r[i][1]+r[i][3])/2,2)
            if find(name): return True
        return False
    for name,tag in (("Обводка","08-stroke"),("Эффекты","09-effects"),("Ещё","10-more")):
        ok=section(name)
        print("раздел",name,ok)
        swipe(540,2100,540,1300); shot(tag); dump(tag); alive(tag)
        if name=="Обводка":
            for c in clickables():
                pass
        if name=="Эффекты":
            tap("Пульс",3); shot("09b-pulse"); shot("09c-pulse"); alive("loop")
        swipe(540,1500,540,2100)
    if tap("Код (SVG, Compose, XML)",5):
        shot("11-code"); dump("code"); tap("Compose",3); shot("12-compose"); tap("Android XML",3); shot("13-xml"); tap("Закрыть",3); alive("code")
    if tap("Сохранить как значок",4):
        shot("14-save-icon"); tap("Сохранить",4); alive("save from layer")


else:
    # индикаторы
    start()
    tap("Пустой лист",10); tap("Пропустить",3)
    tap("Ещё"); tap("Компоненты",8); shot("15-components"); dump("components")
    for i in range(3):
        if tap("Сообщения",4): break
        swipe(900,1300,200,1300)
    swipe(540,2000,540,900); shot("16-loaders"); dump("loaders"); alive("loaders")


logger.kill()
