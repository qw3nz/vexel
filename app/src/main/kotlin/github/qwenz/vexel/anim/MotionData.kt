package github.qwenz.vexel.anim

import github.qwenz.vexel.data.Project
import org.json.JSONArray
import org.json.JSONObject

/** Анимация проекта: дорожки поверх слоёв (связь по id слоя или имени группы), длительность и зацикливание. */
/** Автопереход: на [t] мс анимации экрана [from] игра сама открывает экран [to]. */
data class Jump(val t: Int, val from: String, val to: String)

data class MotionData(
    val tracks: List<Track> = emptyList(),
    val durationMs: Int = 3000,
    val loop: Boolean = true,
    val jumps: List<Jump> = emptyList(),
) {
    val isEmpty: Boolean get() = tracks.isEmpty() && jumps.isEmpty()

    /** Документ для расчёта кадра на слоях [project]. */
    fun doc(project: Project): MotionDoc =
        MotionDoc(project.id, project.name, project, durationMs, 60, loop, tracks)

    fun encode(): JSONObject = JSONObject().apply {
        put("dur", durationMs); put("loop", loop)
        if (jumps.isNotEmpty()) put("jumps", JSONArray().also { a -> jumps.forEach { j -> a.put(JSONObject().put("t", j.t).put("from", j.from).put("to", j.to)) } })
        put("tracks", JSONArray().also { arr ->
            tracks.forEach { tr ->
                arr.put(JSONObject().apply {
                    put("id", tr.id)
                    put("group", tr.target.group); put("ref", tr.target.ref)
                    put("prop", tr.prop.id)
                    put("keys", JSONArray().also { ka ->
                        tr.keys.forEach { k ->
                            ka.put(JSONObject().apply {
                                put("t", k.t)
                                if (tr.prop.numeric) put("v", k.v.toDouble())
                                if (tr.prop == Prop.FILL) put("c", k.argb)
                                if (tr.prop == Prop.SHAPE) put("s", k.shape)
                                put("e", k.curve.encode())
                                if (k.blk.isNotEmpty()) put("b", k.blk)
                            })
                        }
                    })
                })
            }
        })
    }

    companion object {
        fun decode(o: JSONObject): MotionData {
            val ta = o.optJSONArray("tracks") ?: JSONArray()
            val tracks = (0 until ta.length()).mapNotNull { i ->
                val t = ta.getJSONObject(i)
                val prop = Prop.byId(t.optString("prop")) ?: return@mapNotNull null
                val ka = t.optJSONArray("keys") ?: JSONArray()
                val keys = (0 until ka.length()).map { j ->
                    val k = ka.getJSONObject(j)
                    Key(
                        t = k.optInt("t"), v = k.optDouble("v", 0.0).toFloat(), argb = k.optInt("c"),
                        shape = k.optString("s"), curve = Curve.decode(k.optString("e", "lin")), blk = k.optString("b", ""),
                    )
                }.sortedBy { it.t }
                Track(t.optString("id"), Target(t.optBoolean("group"), t.optString("ref")), prop, keys)
            }
            val ja = o.optJSONArray("jumps") ?: JSONArray()
            val jumps = (0 until ja.length()).map { ja.getJSONObject(it) }.map { Jump(it.optInt("t"), it.optString("from"), it.optString("to")) }
            return MotionData(tracks, o.optInt("dur", 3000), o.optBoolean("loop", true), jumps)
        }
    }
}
