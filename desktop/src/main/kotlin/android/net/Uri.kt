package android.net

import java.io.File

/** Замена android.net.Uri: на компьютере это просто файл. */
class Uri(val file: File) {
    companion object {
        fun fromFile(file: File) = Uri(file)
    }
}
