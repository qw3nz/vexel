package github.qwenz.vexel.ui.projects

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.qwenz.vexel.AppController
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.ui.common.Seasons

private val Green = Color(0xFF33FF66)
private val Mono = FontFamily.Monospace

/**
 * Настоящий терминал вместо главного экрана: приглашение root@vexel, команды help, ls, open, new, cat, neofetch, cowsay, fortune,
 * ASCII-редактор (команда ascii) и выход. Проекты открываются командой open.
 */
@Composable
internal fun TerminalScreen(
    controller: AppController,
    onOpen: (Project) -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lines = remember {
        mutableStateListOf(
            "OpenBSD 7.6 (GENERIC.MP) #0",
            "Copyright (c) 1982, 1986, 1989, 1991, 1993 The Regents of the University of California.",
            "Type 'help' for the list of commands.",
            "",
        )
    }
    var input by remember { mutableStateOf("") }
    var ascii by remember { mutableStateOf(false) }
    var matrix by remember { mutableStateOf(false) }
    var vim by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size) { if (lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex) }

    fun sorted() = controller.projects.sortedByDescending { it.updated }

    fun run(raw: String) {
        val c = raw.trim()
        lines.add("vexel# $raw")
        if (c.isEmpty()) return
        val parts = c.split(Regex("\\s+"))
        val cmd = parts[0]
        val args = parts.drop(1)
        when (cmd) {
            "help" -> lines.addAll(listOf(
                "help              this list",
                "ls                list projects",
                "open N|NAME       open a project",
                "new NAME          create a project",
                "cat N|NAME        project info",
                "neofetch          system info",
                "uname [-a]        kernel",
                "date, whoami, echo, clear",
                "cowsay TEXT, fortune",
                "ascii             ASCII art editor",
                "cmatrix           digital rain (tap to quit)",
                "vi                the editor you cannot leave",
                "bsod, fireworks   easter eggs",
                "settings          open settings",
                "exit              leave the terminal",
            ))
            "ls" -> {
                val l = sorted()
                if (l.isEmpty()) lines.add("total 0") else l.forEachIndexed { i, p -> lines.add("%2d  %-24s %4.0fx%-4.0f".format(i + 1, p.name.take(24), p.width, p.height)) }
            }
            "open", "cat" -> {
                val key = args.joinToString(" ")
                val l = sorted()
                val p = key.toIntOrNull()?.let { l.getOrNull(it - 1) } ?: l.firstOrNull { it.name.equals(key, true) }
                if (p == null) lines.add("$cmd: $key: no such project")
                else if (cmd == "open") { lines.add("opening ${p.name}..."); onOpen(p) }
                else {
                    lines.add("name:    ${p.name}")
                    lines.add("size:    ${p.width.toInt()}x${p.height.toInt()}")
                    lines.add("objects: ${p.nodes.size}")
                    lines.add("created: ${java.util.Date(p.created)}")
                }
            }
            "new" -> {
                val name = args.joinToString(" ").ifEmpty { "untitled" }
                lines.add("creating $name...")
                controller.create(name, 1080f, 1920f)
            }
            "neofetch" -> {
                val art = listOf("      ,-~~-.", "   .-'  o   `-.", "  /  \\|||||//  \\", " |  .  ____   . |", "  \\   `----'   /", "   `-.______.-'", "", "")
                val rt = Runtime.getRuntime()
                val used = (rt.totalMemory() - rt.freeMemory()) / 1048576
                val info = listOf(
                    "root@vexel", "-----------", "OS: OpenBSD 7.6 arm64",
                    "Host: ${Build.MANUFACTURER} ${Build.MODEL}", "Kernel: ${System.getProperty("os.version")}",
                    "Shell: ksh", "Projects: ${controller.projects.size}", "Memory: ${used}M / ${rt.maxMemory() / 1048576}M",
                )
                for (i in info.indices) lines.add(art.getOrElse(i) { "" }.padEnd(22) + info[i])
            }
            "uname" -> lines.add(if (args.contains("-a")) "OpenBSD vexel.my.domain 7.6 GENERIC.MP#0 arm64" else "OpenBSD")
            "date" -> lines.add(java.util.Date().toString())
            "whoami" -> lines.add("root")
            "echo" -> lines.add(args.joinToString(" "))
            "clear" -> lines.clear()
            "ascii" -> ascii = true
            "cmatrix" -> matrix = true
            "vi", "vim" -> vim = true
            "bsod" -> github.qwenz.vexel.ui.common.Eggs.bsod = true
            "fireworks" -> github.qwenz.vexel.ui.common.Eggs.fireworks()
            "settings" -> onSettings()
            "exit", "logout" -> controller.updateTerminal(false)
            "sudo" -> lines.add("root is already you")
            "rm" -> lines.add(if (args.any { it.contains("/") }) "nice try" else "rm: permission denied (this is a vector editor)")
            "fortune" -> lines.add(listOf(
                "Real programmers use butterflies.", "There is no cloud, it is just someone else's computer.",
                "It works on my machine.", "Have you tried turning it off and on again?",
            ).random())
            "cowsay" -> {
                val t = args.joinToString(" ").ifEmpty { "moo" }
                lines.addAll(listOf(" " + "_".repeat(t.length + 2), "< $t >", " " + "-".repeat(t.length + 2),
                    "        \\   ^__^", "         \\  (oo)\\_______", "            (__)\\       )\\/\\", "                ||----w |", "                ||     ||"))
            }
            else -> lines.add("ksh: $cmd: not found")
        }
    }

    if (vim) { FakeVim(onExit = { vim = false }, modifier = Modifier.fillMaxSize()); return }
    if (matrix) { CMatrix(onExit = { matrix = false }, modifier = modifier.fillMaxSize()); return }
    Column(modifier.fillMaxSize().background(Color.Black).statusBarsPadding().padding(top = 4.dp).navigationBarsPadding().imePadding()) {
        if (ascii) AsciiEditor(
            onDump = { rows -> lines.addAll(rows); ascii = false },
            onClose = { ascii = false },
            modifier = Modifier.weight(1f),
        ) else LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp), state = listState) {
            items(lines.size) { i ->
                Text(lines[i], color = Green, fontFamily = Mono, fontSize = 12.sp, softWrap = false)
            }
        }
        if (!ascii) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text("vexel# ", color = Green, fontFamily = Mono, fontSize = 13.sp)
                BasicTextField(
                    value = input, onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(color = Green, fontFamily = Mono, fontSize = 13.sp),
                    cursorBrush = SolidColor(Green), singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { val s = input; input = ""; run(s) }),
                )
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in listOf("help", "ls", "neofetch", "ascii", "clear", "settings", "exit")) TermButton(c, false) { run(c) }
                for (c in listOf("open 1", "new ")) TermButton(c.trim(), false) { input = c }
            }
        }
    }
}

@Composable
private fun TermButton(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.border(1.dp, Green).background(if (active) Green else Color.Transparent).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
    ) { Text(label, color = if (active) Color.Black else Green, fontFamily = Mono, fontSize = 12.sp, maxLines = 1) }
}

/** ASCII-редактор: сетка символов, кисть из набора знаков, заливка, очистка, копирование и вывод в терминал. */
@Composable
private fun AsciiEditor(onDump: (List<String>) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val cols = 28
    val rows = 16
    val grid = remember { mutableStateListOf<String>().apply { repeat(rows) { add(" ".repeat(cols)) } } }
    var brush by remember { mutableStateOf('#') }
    var fill by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(IntSize(1, 1)) }
    val measurer = rememberTextMeasurer()
    val ctx = LocalContext.current

    fun put(c: Int, r: Int, ch: Char) {
        if (c !in 0 until cols || r !in 0 until rows || grid[r][c] == ch) return
        val s = grid[r].toCharArray(); s[c] = ch; grid[r] = String(s)
    }
    fun flood(c0: Int, r0: Int) {
        val target = grid[r0][c0]
        if (target == brush) return
        val stack = ArrayList<Int>()
        stack.add(r0 * cols + c0)
        while (stack.isNotEmpty()) {
            val p = stack.removeAt(stack.lastIndex)
            val c = p % cols; val r = p / cols
            if (grid[r][c] != target) continue
            put(c, r, brush)
            if (c > 0) stack.add(p - 1)
            if (c < cols - 1) stack.add(p + 1)
            if (r > 0) stack.add(p - cols)
            if (r < rows - 1) stack.add(p + cols)
        }
    }
    fun cellAt(o: Offset): Pair<Int, Int> = Pair((o.x / (size.width.toFloat() / cols)).toInt(), (o.y / (size.height.toFloat() / rows)).toInt())
    fun text() = grid.joinToString("\n") { it.trimEnd() }.trimEnd()

    Column(modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("ascii: draw with the brush, tap or drag", color = Green, fontFamily = Mono, fontSize = 12.sp)
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(cols / (rows * 1.7f)).border(1.dp, Green)
                .onSizeChanged { size = it }
                .pointerInput(fill, brush) {
                    detectTapGestures { o ->
                        val (c, r) = cellAt(o)
                        if (c in 0 until cols && r in 0 until rows) { if (fill) flood(c, r) else put(c, r, brush) }
                    }
                }
                .pointerInput(fill, brush) {
                    detectDragGestures { change, _ ->
                        if (!fill) { val (c, r) = cellAt(change.position); put(c, r, brush) }
                    }
                },
        ) {
            val cw = this.size.width / cols
            val cellH = this.size.height / rows
            for (r in 0 until rows) for (c in 0 until cols) {
                val x = c * cw; val y = r * cellH
                drawRect(Green.copy(alpha = 0.06f), Offset(x, y), androidx.compose.ui.geometry.Size(cw - 1f, cellH - 1f))
                val chr = grid[r][c]
                if (chr != ' ') drawText(measurer, chr.toString(), Offset(x + cw * 0.15f, y), TextStyle(color = Green, fontFamily = Mono, fontSize = (minOf(cw, cellH / 1.6f)).toSp()))
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (b in listOf('#', '@', '*', '+', 'o', '.', '=', '-', '|', '/', '\\', '_', ' ')) {
                TermButton(if (b == ' ') "del" else b.toString(), brush == b && !fill) { brush = b; fill = false }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TermButton("fill", fill) { fill = !fill }
            TermButton("clear", false) { for (r in 0 until rows) grid[r] = " ".repeat(cols) }
            TermButton("copy", false) {
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("ascii", text()))
            }
            TermButton("print", false) { onDump(text().split("\n")) }
            TermButton("quit", false, onClose)
        }
    }
}

/** cmatrix: падающий зелёный дождь знаков. Тап по экрану - выход. */
@Composable
private fun CMatrix(onExit: () -> Unit, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val glyphs = remember { "01abcdefghijklmnopqrstuvwxyz#$%&*+=<>?@アイウエオカキクケコサシスセソタチツテトナニヌネノ".toList() }
    val cols = 26
    val trail = 16
    var frame by remember { mutableStateOf(0L) }
    val heads = remember { FloatArray(cols) { -(it * 7 % 30).toFloat() } }
    val speeds = remember { FloatArray(cols) { 0.25f + (it * 37 % 10) / 14f } }
    val chars = remember { mutableStateOf(Array(cols) { CharArray(80) { glyphs.random() } }) }
    LaunchedEffect(Unit) {
        while (true) {
            androidx.compose.runtime.withFrameNanos { frame = it / 16_000_000L }
        }
    }
    Canvas(modifier.background(Color.Black).pointerInput(Unit) { detectTapGestures { onExit() } }) {
        val tick = frame
        val cw = size.width / cols
        val ch = cw * 1.5f
        val rowsN = (size.height / ch).toInt() + 1
        val grid = chars.value
        for (c in 0 until cols) {
            heads[c] += speeds[c]
            if (heads[c] - trail > rowsN) heads[c] = -(c * 5 % 12).toFloat()
            val col = grid[c]
            if (tick % 3L == 0L) col[((tick * 31 + c * 17) % col.size).toInt()] = glyphs.random()
            val h = heads[c].toInt()
            for (k in 0 until trail) {
                val r = h - k
                if (r < 0 || r >= rowsN) continue
                val a = if (k == 0) 1f else (1f - k / trail.toFloat()) * 0.8f
                val color = if (k == 0) Color(0xFFE8FFE8) else Green.copy(alpha = a)
                drawText(measurer, col[r % col.size].toString(), Offset(c * cw, r * ch), TextStyle(color = color, fontFamily = Mono, fontSize = (cw * 0.8f / density).sp))
            }
        }
    }
}

/** Редактор, из которого нельзя выйти: :q и :wq отказывают несколько раз подряд. */
@Composable
private fun FakeVim(onExit: () -> Unit, modifier: Modifier = Modifier) {
    var cmd by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var tries by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val refusals = listOf(
        "E37: No write since last change (add ! to override)",
        "E162: No write since last change for buffer \"[No Name]\"",
        "E45: 'readonly' option is set (add ! to override)",
        "E212: Can't open file for writing",
        "Fine. Leaving...",
    )
    Column(modifier.background(Color.Black).statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 10.dp)) {
        Column(Modifier.weight(1f)) {
            Text("", color = Green, fontFamily = Mono, fontSize = 13.sp)
            repeat(30) { Text("~", color = Color(0xFF3366FF), fontFamily = Mono, fontSize = 13.sp, maxLines = 1) }
        }
        Text(if (msg.isEmpty()) "-- INSERT --" else msg, color = Green, fontFamily = Mono, fontSize = 12.sp)
        Row {
            Text(":", color = Green, fontFamily = Mono, fontSize = 13.sp)
            BasicTextField(
                value = cmd, onValueChange = { cmd = it }, modifier = Modifier.weight(1f).padding(bottom = 6.dp),
                textStyle = TextStyle(color = Green, fontFamily = Mono, fontSize = 13.sp), cursorBrush = SolidColor(Green), singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    val c = cmd.trim().removePrefix(":")
                    cmd = ""
                    if (c in listOf("q", "wq", "x", "q!", "wq!", "qa", "qa!", "ZZ")) {
                        tries++
                        if (tries >= refusals.size) onExit() else msg = refusals[tries - 1]
                    } else msg = "E492: Not an editor command: $c"
                }),
            )
        }
    }
}
