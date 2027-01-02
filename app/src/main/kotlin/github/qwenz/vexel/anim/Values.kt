package github.qwenz.vexel.anim

import kotlin.math.abs

/** Исходное значение свойства у слоя (когда ключей нет). Для групп - нейтральное. */
fun MotionDoc.restNumber(t: Target, p: Prop): Float {
    val n = nodeOf(t)
    return when (p) {
        Prop.X, Prop.Y, Prop.ROTATION, Prop.ROT_X, Prop.ROT_Y -> 0f
        Prop.SCALE, Prop.SCALE_X, Prop.SCALE_Y, Prop.OPACITY -> 1f
        Prop.CORNER -> n?.corner ?: 0f
        Prop.BLUR -> n?.softBlur ?: 0f
        Prop.THICKEN -> n?.thicken ?: 0f
        Prop.SHADOW -> n?.shadowBlur ?: 0f
        Prop.WIDTH -> n?.w ?: 0f
        Prop.HEIGHT -> n?.h ?: 0f
        else -> 0f
    }
}

fun MotionDoc.restColor(t: Target): Int = nodeOf(t)?.fill ?: 0xFF808080.toInt()

fun MotionDoc.restShape(t: Target): String = nodeOf(t)?.shapeId?.ifEmpty { null } ?: "circle"

/** Значение числового свойства цели в момент [ms] с учётом ключей. */
fun MotionDoc.valueAt(t: Target, p: Prop, ms: Float): Float {
    val tr = trackOf(t, p) ?: return restNumber(t, p)
    return Evaluator.numberAt(tr, ms, restNumber(t, p))
}

fun MotionDoc.colorAt(t: Target, ms: Float): Int {
    val tr = trackOf(t, Prop.FILL) ?: return restColor(t)
    return Evaluator.colorAt(tr, ms, restColor(t))
}

fun MotionDoc.shapeNow(t: Target, ms: Float): String {
    val tr = trackOf(t, Prop.SHAPE) ?: return restShape(t)
    val b = Evaluator.shapeAt(tr, ms, restShape(t))
    return if (b.progress >= 0.5f) b.to else b.from
}

/** Кривая по умолчанию для нового ключа: движение - Emphasized, прозрачность и цвет - Standard, морфинг - пружина. */
fun defaultCurveFor(p: Prop): Curve = when (p) {
    Prop.OPACITY, Prop.FILL, Prop.BLUR, Prop.SHADOW -> CurvePresets.Standard
    Prop.SHAPE -> CurvePresets.SpatialDefault
    else -> CurvePresets.Emphasized
}

/**
 * Записывает значение в момент [tMs]: обновляет ключ, если он там уже есть, иначе создаёт.
 * Если на дорожке ещё ничего нет, а момент не нулевой, в начале ставится ключ с исходным значением,
 * чтобы движение шло ОТ исходного состояния, а не висело на одном значении всё время.
 */
fun MotionDoc.setNumberAt(target: Target, prop: Prop, tMs: Int, v: Float): MotionDoc {
    var d = this
    val tr = trackOf(target, prop)
    if ((tr == null || tr.keys.isEmpty()) && tMs > 1) {
        d = d.withKey(target, prop, Key(0, v = restNumber(target, prop), curve = defaultCurveFor(prop)))
    }
    val existing = d.trackOf(target, prop)?.keys?.firstOrNull { abs(it.t - tMs) <= 1 }
    return d.withKey(target, prop, (existing ?: Key(tMs, curve = defaultCurveFor(prop))).copy(t = tMs, v = v))
}

fun MotionDoc.setColorAt(target: Target, tMs: Int, argb: Int): MotionDoc {
    var d = this
    val tr = trackOf(target, Prop.FILL)
    if ((tr == null || tr.keys.isEmpty()) && tMs > 1) {
        d = d.withKey(target, Prop.FILL, Key(0, argb = restColor(target), curve = defaultCurveFor(Prop.FILL)))
    }
    val existing = d.trackOf(target, Prop.FILL)?.keys?.firstOrNull { abs(it.t - tMs) <= 1 }
    return d.withKey(target, Prop.FILL, (existing ?: Key(tMs, curve = defaultCurveFor(Prop.FILL))).copy(t = tMs, argb = argb))
}

fun MotionDoc.setShapeAt(target: Target, tMs: Int, shape: String): MotionDoc {
    var d = this
    val tr = trackOf(target, Prop.SHAPE)
    if ((tr == null || tr.keys.isEmpty()) && tMs > 1) {
        d = d.withKey(target, Prop.SHAPE, Key(0, shape = restShape(target), curve = defaultCurveFor(Prop.SHAPE)))
    }
    val existing = d.trackOf(target, Prop.SHAPE)?.keys?.firstOrNull { abs(it.t - tMs) <= 1 }
    return d.withKey(target, Prop.SHAPE, (existing ?: Key(tMs, curve = defaultCurveFor(Prop.SHAPE))).copy(t = tMs, shape = shape))
}

/** Есть ли у свойства цели ключ в момент [tMs]. */
fun MotionDoc.hasKeyAt(target: Target, prop: Prop, tMs: Int): Boolean =
    (trackOf(target, prop)?.keyAt(tMs) ?: -1) >= 0

/**
 * Ставит ключ на текущее значение свойства (кнопка 'ключ здесь'). Только один ключ, который просили:
 * ничего лишнего (вроде стартового ключа в нуле) не добавляется. Кривая существующего ключа сохраняется.
 */
fun MotionDoc.addKeyHere(target: Target, prop: Prop, tMs: Int): MotionDoc {
    val tr = trackOf(target, prop)
    val curve = tr?.keys?.getOrNull(tr.keyAt(tMs))?.curve ?: defaultCurveFor(prop)
    val key = when (prop) {
        Prop.FILL -> Key(tMs, argb = colorAt(target, tMs.toFloat()), curve = curve)
        Prop.SHAPE -> Key(tMs, shape = shapeNow(target, tMs.toFloat()), curve = curve)
        else -> Key(tMs, v = valueAt(target, prop, tMs.toFloat()), curve = curve)
    }
    return withKey(target, prop, key)
}

/** Код Compose для всей анимации: по Animatable на дорожку, ключи идут по очереди. */
fun MotionDoc.composeCode(fnName: String = "MotionDemo"): String {
    val sb = StringBuilder()
    sb.appendLine("// Сгенерировано Vexel Motion: ${name}, ${durationMs} мс")
    sb.appendLine("@Composable")
    sb.appendLine("fun $fnName() {")
    val numeric = tracks.filter { it.prop.numeric && it.keys.isNotEmpty() }
    for (tr in numeric) {
        val first = tr.keys.first().v
        sb.appendLine("    val ${varName(tr)} = remember { Animatable(${fmt(first)}f) } // ${targetName(tr.target)}: ${tr.prop.id}")
    }
    sb.appendLine("    LaunchedEffect(Unit) {")
    sb.appendLine("        coroutineScope {")
    for (tr in numeric) {
        sb.appendLine("            launch {")
        var cursor = 0
        val keys = tr.keys
        if (keys.first().t > 0) { sb.appendLine("                delay(${keys.first().t})"); cursor = keys.first().t }
        for (i in 1 until keys.size) {
            val a = keys[i - 1]; val b = keys[i]
            val dur = b.t - a.t
            sb.appendLine("                ${varName(tr)}.animateTo(${fmt(b.v)}f, ${a.curve.composeCode(dur)})")
            cursor = b.t
        }
        sb.appendLine("            }")
    }
    sb.appendLine("        }")
    sb.appendLine("    }")
    sb.appendLine("    // применяйте значения в graphicsLayer { translationX = ...; scaleX = ...; rotationZ = ...; alpha = ... }")
    sb.appendLine("}")
    return sb.toString()
}

private fun MotionDoc.varName(tr: Track): String {
    val i = tracks.indexOf(tr)
    return "${tr.prop.id}$i"
}

private fun fmt(v: Float): String = java.lang.String.format(java.util.Locale.US, "%.3f", v).trimEnd('0').trimEnd('.').ifEmpty { "0" }
