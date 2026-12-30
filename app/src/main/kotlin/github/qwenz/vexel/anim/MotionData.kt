package github.qwenz.vexel.anim

import github.qwenz.vexel.data.Project
import github.qwenz.vexel.data.newId
import org.json.JSONArray
import org.json.JSONObject

/** Автопереход: на [t] мс анимации экрана [from] игра сама открывает экран [to]. */
data class Jump(val t: Int, val from: String, val to: String)

/** Анимация проекта: слоты слоёв, длительность и зацикливание. */
data class MotionData(
    val slots: List<MotionSlot> = emptyList(),
    val durationMs: Int = 3000,
    val loop: Boolean = true,
    val jumps: List<Jump> = emptyList(),
) {
    val isEmpty: Boolean get() = slots.isEmpty() && jumps.isEmpty()

    /** Дорожки для расчёта кадра: содержимое всех слотов на общей шкале времени. */
    val tracks: List<Track> by lazy { flattenSlots(slots) }

    /** Документ для расчёта кадра на слоях [project]. */
    fun doc(project: Project): MotionDoc =
        MotionDoc(project.id, project.name, project, durationMs, 60, loop, tracks)

    fun encode(): JSONObject = JSONObject().apply {
        put("dur", durationMs); put("loop", loop)
        if (jumps.isNotEmpty()) put("jumps", JSONArray().also { a -> jumps.forEach { j -> a.put(JSONObject().put("t", j.t).put("from", j.from).put("to", j.to)) } })
        put("slots", JSONArray().also { arr ->
            slots.forEach { sl ->
                arr.put(JSONObject().apply {
                    put("id", sl.id); put("group", sl.target.group); put("ref", sl.target.ref)
                    put("name", sl.name); put("kind", sl.kind); put("start", sl.start); put("len", sl.len)
                    put("tracks", JSONArray().also { ta -> sl.tracks.forEach { ta.put(encodeTrack(it)) } })
                })
            }
        })
    }

    private fun encodeTrack(tr: Track): JSONObject = JSONObject().apply {
        put("id", tr.id)
        put("prop", tr.prop.id)
        put("keys", JSONArray().also { ka ->
            tr.keys.forEach { k ->
                ka.put(JSONObject().apply {
                    put("t", k.t)
                    if (tr.prop.numeric) put("v", k.v.toDouble())
                    if (tr.prop == Prop.FILL) put("c", k.argb)
                    if (tr.prop == Prop.SHAPE) put("s", k.shape)
                    put("e", k.curve.encode())
                })
            }
        })
    }

    companion object {
        private fun decodeKeys(t: JSONObject): List<Pair<Key, String>> {
            val ka = t.optJSONArray("keys") ?: JSONArray()
            return (0 until ka.length()).map { j ->
                val k = ka.getJSONObject(j)
                Key(
                    t = k.optInt("t"), v = k.optDouble("v", 0.0).toFloat(), argb = k.optInt("c"),
                    shape = k.optString("s"), curve = Curve.decode(k.optString("e", "lin")),
                ) to k.optString("b", "")
            }.sortedBy { it.first.t }
        }

        fun decode(o: JSONObject): MotionData {
            val ja = o.optJSONArray("jumps") ?: JSONArray()
            val jumps = (0 until ja.length()).map { ja.getJSONObject(it) }.map { Jump(it.optInt("t"), it.optString("from"), it.optString("to")) }
            val sa = o.optJSONArray("slots")
            val slots = if (sa != null) (0 until sa.length()).map { i ->
                val s = sa.getJSONObject(i)
                val target = Target(s.optBoolean("group"), s.optString("ref"))
                val ta = s.optJSONArray("tracks") ?: JSONArray()
                val tracks = (0 until ta.length()).mapNotNull { j ->
                    val t = ta.getJSONObject(j)
                    val prop = Prop.byId(t.optString("prop")) ?: return@mapNotNull null
                    Track(t.optString("id"), target, prop, decodeKeys(t).map { it.first })
                }
                MotionSlot(s.optString("id"), target, s.optString("name"), s.optString("kind"), s.optInt("start"), s.optInt("len", 1000), tracks)
            } else migrate(o.optJSONArray("tracks") ?: JSONArray())
            return MotionData(slots, o.optInt("dur", 3000), o.optBoolean("loop", true), jumps)
        }

        /** Старый формат (дорожки с метками блоков): каждый блок слоя становится отдельным слотом. */
        private fun migrate(ta: JSONArray): List<MotionSlot> {
            val groups = LinkedHashMap<Pair<Target, String>, MutableList<Pair<Prop, List<Key>>>>()
            for (i in 0 until ta.length()) {
                val t = ta.getJSONObject(i)
                val prop = Prop.byId(t.optString("prop")) ?: continue
                val target = Target(t.optBoolean("group"), t.optString("ref"))
                for ((blk, keys) in decodeKeys(t).groupBy({ it.second }, { it.first })) {
                    groups.getOrPut(target to blk) { ArrayList() }.add(prop to keys)
                }
            }
            return groups.map { (id, list) ->
                val (target, blk) = id
                val start = list.minOf { p -> p.second.first().t }
                val end = list.maxOf { p -> p.second.last().t }
                MotionSlot(
                    newId(), target, "", blk.substringBefore('#'), start, (end - start).coerceAtLeast(MotionSlot.MIN_LEN),
                    list.map { (prop, keys) -> Track(newId(), target, prop, keys.map { it.copy(t = it.t - start) }) },
                )
            }.sortedBy { it.start }
        }
    }
}
