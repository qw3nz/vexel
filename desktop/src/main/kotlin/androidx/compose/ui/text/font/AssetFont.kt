package androidx.compose.ui.text.font

import android.content.res.AssetManager

fun Font(path: String, assetManager: AssetManager, weight: FontWeight): Font =
    androidx.compose.ui.text.platform.Font(path, assetManager.open(path).use { it.readBytes() }, weight)
