package androidx.compose.ui.graphics

// Переходники, которые на Android есть в самом Compose.

fun Path.asAndroidPath(): android.graphics.Path = android.graphics.Path(this)

fun android.graphics.Path.asComposePath(): Path = c

fun ImageBitmap.asAndroidBitmap(): android.graphics.Bitmap = android.graphics.Bitmap(asSkiaBitmap())

fun android.graphics.Bitmap.asImageBitmap(): ImageBitmap = sk.asComposeImageBitmap()

/** Матрица Android 3x3 -> матрица Compose 4x4, включая перспективу. */
fun Matrix.setFrom(m: android.graphics.Matrix) {
    val v = m.values
    reset()
    this[0, 0] = v[0]; this[1, 0] = v[1]; this[3, 0] = v[2]
    this[0, 1] = v[3]; this[1, 1] = v[4]; this[3, 1] = v[5]
    this[0, 3] = v[6]; this[1, 3] = v[7]; this[3, 3] = v[8]
}
