package github.qwenz.vexel.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Проекты хранятся как JSON-файлы в filesDir/projects/<id>.json. */
class ProjectStore(context: Context) {
    private val dir = File(context.filesDir, "projects").apply { mkdirs() }

    /** Файлы проектов, свежие первыми (по времени изменения файла). */
    fun files(): List<File> =
        (dir.listFiles { f -> f.extension == "json" } ?: emptyArray()).sortedByDescending { it.lastModified() }

    fun read(f: File): Project? = runCatching { decode(JSONObject(f.readText())) }.getOrNull()

    fun loadAll(): List<Project> =
        (dir.listFiles { f -> f.extension == "json" } ?: emptyArray())
            .mapNotNull { f -> runCatching { decode(JSONObject(f.readText())) }.getOrNull() }
            .sortedByDescending { it.updated }

    fun save(p: Project) {
        val tmp = File(dir, "${p.id}.json.tmp")
        tmp.writeText(encode(p).toString())
        tmp.renameTo(File(dir, "${p.id}.json"))
        snapshot(p)
    }

    fun delete(id: String) {
        File(dir, "$id.json").delete()
        File(dir, "versions/$id").deleteRecursively()
    }

    private val lastSnap = HashMap<String, Long>()

    /** Копия проекта для отката: не чаще раза в 4 минуты, хранится 25 последних. Вызывается при сохранении. */
    private fun snapshot(p: Project) {
        val now = System.currentTimeMillis()
        if (now - (lastSnap[p.id] ?: 0L) < 240_000L) return
        lastSnap[p.id] = now
        runCatching {
            val vd = File(dir, "versions/${p.id}").apply { mkdirs() }
            File(vd, "$now.json").writeText(encode(p).toString())
            (vd.listFiles() ?: emptyArray()).sortedByDescending { it.name }.drop(25).forEach { it.delete() }
        }
    }

    /**
     * Картинки всех сохранённых проектов и их версий (по всем экранам). Нужно перед чисткой хранилища картинок:
     * файл, на который ссылается хоть что-то, удалять нельзя.
     */
    fun referencedAssets(): Set<String> {
        val out = HashSet<String>()
        val pattern = Regex("\"asset\":\"([^\"]+)\"")
        dir.walkTopDown().filter { it.isFile }.forEach { f ->
            runCatching { pattern.findAll(f.readText()).forEach { out.add(it.groupValues[1]) } }
        }
        return out
    }

    /** Версии проекта, свежие первыми: время и файл. */
    fun versions(id: String): List<Pair<Long, File>> =
        ((File(dir, "versions/$id").listFiles() ?: emptyArray()).mapNotNull { f -> f.nameWithoutExtension.toLongOrNull()?.let { it to f } })
            .sortedByDescending { it.first }

    companion object {
        fun encode(p: Project): JSONObject = JSONObject().apply {
            put("v", 1)
            put("id", p.id); put("name", p.name)
            put("w", p.width.toDouble()); put("h", p.height.toDouble())
            put("bg", p.background)
            put("created", p.created); put("updated", p.updated)
            put("bgToken", p.bgToken)
            put("glass", p.glassMode)
            if (p.style.isNotEmpty()) put("style", p.style)
            if (!p.motion.isEmpty) put("motion", p.motion.encode())
            put("tone", JSONObject().apply {
                put("mode", p.tone.mode); put("seed", p.tone.seed); put("dark", p.tone.dark)
                put("colors", JSONArray().also { a -> p.tone.colors.forEach { a.put(it) } })
            })
            put("nodes", JSONArray().also { arr -> p.nodes.forEach { arr.put(encodeNode(it)) } })
            if (p.pages.size > 1) {
                put("active", p.activePage)
                put("pages", JSONArray().also { arr ->
                    p.pages.forEach { pg ->
                        arr.put(JSONObject().apply {
                            put("id", pg.id); put("name", pg.name)
                            if (pg.transition.isNotEmpty()) put("trn", pg.transition)
                            if (pg.transitionMs > 0) put("trms", pg.transitionMs)
                            put("nodes", JSONArray().also { a -> pg.nodes.forEach { a.put(encodeNode(it)) } })
                        })
                    }
                })
            }
        }

        fun decode(o: JSONObject): Project {
            val arr = o.getJSONArray("nodes")
            val nodes = (0 until arr.length()).map { decodeNode(arr.getJSONObject(it)) }
            val pagesArr = o.optJSONArray("pages")
            val pages = if (pagesArr == null) emptyList() else (0 until pagesArr.length()).map { i ->
                val po = pagesArr.getJSONObject(i)
                val na = po.getJSONArray("nodes")
                Page(po.optString("id", newId()), po.optString("name"), (0 until na.length()).map { decodeNode(na.getJSONObject(it)) }, po.optString("trn", ""), po.optInt("trms", 0))
            }
            val active = o.optInt("active", 0).coerceIn(0, (pages.size - 1).coerceAtLeast(0))
            return Project(
                id = o.getString("id"), name = o.getString("name"),
                width = o.getDouble("w").toFloat(), height = o.getDouble("h").toFloat(),
                background = o.getInt("bg"), nodes = nodes,
                created = o.optLong("created"), updated = o.optLong("updated"),
                tone = o.optJSONObject("tone")?.let { decodeTone(it) } ?: Tone.Baseline,
                bgToken = o.optInt("bgToken", -1),
                glassMode = o.optInt("glass", -1),
                style = o.optString("style", ""),
                motion = o.optJSONObject("motion")?.let { github.qwenz.vexel.anim.MotionData.decode(it) } ?: github.qwenz.vexel.anim.MotionData(),
                pages = pages, activePage = active,
            )
        }

        private fun decodeTone(o: JSONObject): Tone {
            val arr = o.optJSONArray("colors")
            val colors = if (arr != null && arr.length() == Tok.COUNT) (0 until arr.length()).map { arr.getInt(it) }
            else Tone.Baseline.colors
            return Tone(o.optInt("mode", 0), o.optInt("seed", Tone.BASE_SEED), o.optBoolean("dark", false), colors)
        }

        private fun encodeNode(n: Node) = JSONObject().apply {
            put("id", n.id); put("kind", n.kind.name); put("name", n.name)
            put("x", n.x.toDouble()); put("y", n.y.toDouble()); put("w", n.w.toDouble()); put("h", n.h.toDouble())
            put("rot", n.rotation.toDouble())
            if (n.rotX != 0f) put("rx", n.rotX.toDouble()); if (n.rotY != 0f) put("ry", n.rotY.toDouble())
            put("fill", n.fill); put("stroke", n.stroke); put("sw", n.strokeWidth.toDouble())
            put("op", n.opacity.toDouble()); put("corner", n.corner.toDouble()); if (n.cornerTok > 0f) put("ctok", n.cornerTok.toDouble())
            if (n.hasCorners) put("c4", org.json.JSONArray(listOf(n.cTL, n.cTR, n.cBR, n.cBL).map { it.toDouble() }))
            put("shape", n.shapeId); put("text", n.text)
            put("fs", n.fontSize.toDouble()); put("fw", n.weight); if (n.textTok > 0f) put("ttok", n.textTok.toDouble())
            if (n.fixW) put("tfw", true)
            if (n.txs != 1f) put("txs", n.txs.toDouble())
            if (n.tys != 1f) put("tys", n.tys.toDouble())
            if (n.lockAxis != 0) put("lax", n.lockAxis)
            if (n.spans.isNotEmpty()) put("sp", n.spans)
            if (n.fixH) put("tfh", true)
            if (n.textAlign != 0) put("tal", n.textAlign)
            if (n.textVAlign != 0) put("tva", n.textVAlign)
            if (n.outer.isNotEmpty()) put("outer", n.outer)
            put("group", n.group); put("vis", n.visible); put("lock", n.locked); put("ratio", n.ratioLock)
            if (n.path.isNotEmpty()) put("path", n.path)
            if (n.evenOdd) put("eo", true)
            if (n.asset.isNotEmpty()) put("asset", n.asset)
            if (n.font.isNotEmpty()) put("font", n.font)
            if (n.fillToken >= 0) put("ft", n.fillToken)
            if (n.strokeToken >= 0) put("st", n.strokeToken)
            if (n.blur > 0f) put("blur", n.blur.toDouble())
            if (n.softBlur > 0f) put("sb", n.softBlur.toDouble())
            if (n.liquid > 0f) put("lq", n.liquid.toDouble())
            if (n.lqDepth != 1f) put("lqd", n.lqDepth.toDouble())
            if (n.lqPower != 1f) put("lqp", n.lqPower.toDouble())
            if (n.lqHl != 1f) put("lqh", n.lqHl.toDouble())
            if (n.lqHlW != 1f) put("lqhw", n.lqHlW.toDouble())
            if (n.pressCorner >= 0f) put("pc", n.pressCorner.toDouble())
            if (n.action.isNotEmpty()) put("ac", n.action)
            if (n.appear != 0) put("ap", n.appear)
            if (n.appearSpring != 2) put("aps", n.appearSpring)
            if (n.mask) put("mask", true)
            if (n.widget.isNotEmpty()) put("wd", n.widget)
            if (n.lay.isNotEmpty()) put("ly", n.lay)
            if (n.mar.isNotEmpty()) put("mr", n.mar)
            if (n.gradKind != 0) { put("gk", n.gradKind); put("f2", n.fill2); put("ga", n.gradAngle.toDouble()) }
            if (n.shadowBlur > 0f) {
                put("shb", n.shadowBlur.toDouble()); put("shx", n.shadowDx.toDouble())
                put("shy", n.shadowDy.toDouble()); put("shc", n.shadowColor)
            }
            if (n.imgBright != 0f) put("ib", n.imgBright.toDouble())
            if (n.imgContrast != 1f) put("ic", n.imgContrast.toDouble())
            if (n.imgSat != 1f) put("isa", n.imgSat.toDouble())
            if (n.imgHue != 0f) put("ih", n.imgHue.toDouble())
            if (n.imgFilter != 0) put("iflt", n.imgFilter)
            if (n.flipX) put("fx", true)
            if (n.flipY) put("fy", true)
            if (n.cropL > 0f) put("cl", n.cropL.toDouble())
            if (n.cropT > 0f) put("ct", n.cropT.toDouble())
            if (n.cropR > 0f) put("cr", n.cropR.toDouble())
            if (n.cropB > 0f) put("cb", n.cropB.toDouble())
            if (n.thicken != 0f) put("tk", n.thicken.toDouble())
            if (n.cap != 0) put("cap", n.cap)
            if (n.join != 0) put("join", n.join)
            if (n.dash > 0f) { put("da", n.dash.toDouble()); put("dg", n.dashGap.toDouble()) }
            if (n.blend != 0) put("bm", n.blend)
            if (n.loop != 0) { put("lp", n.loop); put("lpms", n.loopMs); put("lpph", n.loopPhase.toDouble()) }
        }

        private fun decodeNode(o: JSONObject) = Node(
            id = o.getString("id"),
            kind = runCatching { NodeKind.valueOf(o.getString("kind")) }.getOrDefault(NodeKind.RECT),
            name = o.optString("name"),
            x = o.getDouble("x").toFloat(), y = o.getDouble("y").toFloat(),
            w = o.getDouble("w").toFloat(), h = o.getDouble("h").toFloat(),
            rotation = o.optDouble("rot", 0.0).toFloat(),
            rotX = o.optDouble("rx", 0.0).toFloat(), rotY = o.optDouble("ry", 0.0).toFloat(),
            fill = o.optInt("fill"), stroke = o.optInt("stroke"), strokeWidth = o.optDouble("sw", 0.0).toFloat(),
            opacity = o.optDouble("op", 1.0).toFloat(), corner = o.optDouble("corner", 0.0).toFloat(), cornerTok = o.optDouble("ctok", 0.0).toFloat(),
            cTL = o.optJSONArray("c4")?.optDouble(0, -1.0)?.toFloat() ?: -1f, cTR = o.optJSONArray("c4")?.optDouble(1, -1.0)?.toFloat() ?: -1f,
            cBR = o.optJSONArray("c4")?.optDouble(2, -1.0)?.toFloat() ?: -1f, cBL = o.optJSONArray("c4")?.optDouble(3, -1.0)?.toFloat() ?: -1f,
            shapeId = o.optString("shape"), text = o.optString("text"),
            fontSize = o.optDouble("fs", 16.0).toFloat(), textTok = o.optDouble("ttok", 0.0).toFloat(), weight = o.optInt("fw", 400),
            spans = o.optString("sp", ""),
            fixW = o.optBoolean("tfw", false), fixH = o.optBoolean("tfh", false),
            txs = o.optDouble("txs", 1.0).toFloat(), tys = o.optDouble("tys", 1.0).toFloat(), lockAxis = o.optInt("lax", 0),
            textAlign = o.optInt("tal", 0), textVAlign = o.optInt("tva", 0),
            group = o.optString("group"), outer = o.optString("outer"), visible = o.optBoolean("vis", true),
            locked = o.optBoolean("lock", false), ratioLock = o.optBoolean("ratio", false),
            path = o.optString("path"), evenOdd = o.optBoolean("eo", false),
            asset = o.optString("asset"), font = o.optString("font"),
            fillToken = o.optInt("ft", -1), strokeToken = o.optInt("st", -1),
            blur = o.optDouble("blur", 0.0).toFloat(),
            softBlur = o.optDouble("sb", 0.0).toFloat(),
            liquid = o.optDouble("lq", 0.0).toFloat(),
            lqDepth = o.optDouble("lqd", 1.0).toFloat(),
            lqPower = o.optDouble("lqp", 1.0).toFloat(),
            lqHl = o.optDouble("lqh", 1.0).toFloat(),
            lqHlW = o.optDouble("lqhw", 1.0).toFloat(),
            pressCorner = o.optDouble("pc", -1.0).toFloat(),
            action = o.optString("ac", ""),
            appear = o.optInt("ap", 0),
            appearSpring = o.optInt("aps", 2),
            mask = o.optBoolean("mask", false),
            widget = o.optString("wd", ""),
            lay = o.optString("ly", ""), mar = o.optString("mr", ""),
            gradKind = o.optInt("gk", 0), fill2 = o.optInt("f2", 0xFF000000.toInt()),
            gradAngle = o.optDouble("ga", 90.0).toFloat(),
            shadowBlur = o.optDouble("shb", 0.0).toFloat(), shadowDx = o.optDouble("shx", 0.0).toFloat(),
            shadowDy = o.optDouble("shy", 4.0).toFloat(), shadowColor = o.optInt("shc", 0x59000000),
            imgBright = o.optDouble("ib", 0.0).toFloat(), imgContrast = o.optDouble("ic", 1.0).toFloat(),
            imgSat = o.optDouble("isa", 1.0).toFloat(), imgHue = o.optDouble("ih", 0.0).toFloat(), imgFilter = o.optInt("iflt", 0),
            flipX = o.optBoolean("fx", false), flipY = o.optBoolean("fy", false),
            cropL = o.optDouble("cl", 0.0).toFloat(), cropT = o.optDouble("ct", 0.0).toFloat(),
            cropR = o.optDouble("cr", 0.0).toFloat(), cropB = o.optDouble("cb", 0.0).toFloat(),
            thicken = o.optDouble("tk", 0.0).toFloat(), cap = o.optInt("cap", 0), join = o.optInt("join", 0),
            dash = o.optDouble("da", 0.0).toFloat(), dashGap = o.optDouble("dg", 0.0).toFloat(), blend = o.optInt("bm", 0),
            loop = o.optInt("lp", 0), loopMs = o.optInt("lpms", 1000), loopPhase = o.optDouble("lpph", 0.0).toFloat(),
        )
    }
}
