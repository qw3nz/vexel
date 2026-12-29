#!/usr/bin/env python3
"""Копирует общий код в ios/gen и подгоняет его под Kotlin/Native. Исходники Android не меняются."""
import re, shutil
from pathlib import Path

root = Path(__file__).resolve().parent.parent
gen = root / "ios" / "gen"
app = root / "app/src/main/kotlin/github/qwenz/vexel"
desk = root / "desktop/src/main/kotlin"

SHARED = """data/Model data/TextSpans data/Tone data/Palette data/ProjectColors data/project/ProjectStore data/project/Templates
render/svg/IconLibrary render/svg/SvgImport render/IconUnpack render/DocRenderer render/Resources render/ImageAdjust
render/path/PathData render/path/ShapePaths render/glass/Backdrop
data/Clip data/DesignCheck data/Echo data/ProjectStyle render/path/PathOps render/path/Blend render/path/PathCut render/path/PathRaster
data/project/Library
ui/editor/EditorState ui/editor/EditorCanvas ui/editor/Gestures ui/editor/motion/PlayFxOverlay""".split()
DIRS = "data/layout data/play data/components anim shapes".split()
# замены Android: те же, что у компьютерной версии
BRIDGES = """android/content/Context android/graphics/Graphics android/net/Uri android/os/Build android/provider/OpenableColumns
android/util/LruCache androidx/compose/ui/graphics/AndroidBridges androidx/compose/ui/text/font/AssetFont
github/qwenz/vexel/render/SkiaCanvas github/qwenz/vexel/render/LiquidGlass""".split()

def patch(text):
    text = text.replace("java.lang.String.format(", "String.format(")
    text = re.sub(r"@Volatile\b", "@kotlin.concurrent.Volatile", text)
    text = re.sub(r"object : LinkedHashMap<Key, TextLaid>\(64, 0\.75f, true\) \{.*?\n    \}",
                  "ios.compat.BoundedMap<Key, TextLaid>(256)", text, flags=re.S)
    # импорт совместимости: после package
    return re.sub(r"(?m)^(package .*)$", r"\1\n\nimport ios.compat.*", text, count=1)

def put(src, rel):
    dst = gen / rel
    dst.parent.mkdir(parents=True, exist_ok=True)
    text = src.read_text()
    # холст редактора подписывает фреймы «родным» холстом: на Skia это расширение из render
    if src.name == "EditorCanvas.kt":
        text = text.replace("import github.qwenz.vexel.render.drawNodes", "import github.qwenz.vexel.render.drawNodes\nimport github.qwenz.vexel.render.drawText")
    dst.write_text(patch(text))

shutil.rmtree(gen, ignore_errors=True)
for name in SHARED:
    put(app / f"{name}.kt", f"shared/{name}.kt")
# из инструментов пера нужны только функции: диалоги в этом файле рисуются Android-обвязкой
pen = (app / "ui/editor/PenTools.kt").read_text()
start, end = pen.index("/** Строит контуры"), pen.index("/** Многоугольник и звезда")
head = "\n".join(l for l in pen[:pen.index("\n/**")].splitlines() if ".ui.common" not in l)
(gen / "shared/ui/editor").mkdir(parents=True, exist_ok=True)
(gen / "shared/ui/editor/PenTools.kt").write_text(patch(head + "\n\n" + pen[start:end]))
for d in DIRS:
    for f in (app / d).rglob("*.kt"):
        put(f, f"shared/{f.relative_to(app)}")
for name in BRIDGES:
    put(desk / f"{name}.kt", f"bridges/{name}.kt")
print(sum(1 for _ in gen.rglob("*.kt")), "files")
