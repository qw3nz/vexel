package java.util.zip

import java.io.File
import java.io.InputStream
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import platform.zlib.Z_NO_FLUSH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.ZLIB_VERSION
import platform.zlib.inflate
import platform.zlib.inflateEnd
import platform.zlib.inflateInit2_
import platform.zlib.z_stream

/** [windowBits]: 31 для gzip, -15 для записи внутри zip. */
private fun inflateAll(src: ByteArray, windowBits: Int): ByteArray = memScoped {
    require(src.isNotEmpty()) { "empty stream" }
    val z = alloc<z_stream>()
    check(inflateInit2_(z.ptr, windowBits, ZLIB_VERSION, sizeOf<z_stream>().toInt()) == Z_OK) { "inflate init" }
    val chunk = ByteArray(1 shl 16)
    val parts = ArrayList<ByteArray>()
    try {
        src.usePinned { input ->
            chunk.usePinned { output ->
                z.next_in = input.addressOf(0).reinterpret()
                z.avail_in = src.size.convert()
                while (true) {
                    z.next_out = output.addressOf(0).reinterpret()
                    z.avail_out = chunk.size.convert()
                    val code = inflate(z.ptr, Z_NO_FLUSH)
                    check(code == Z_OK || code == Z_STREAM_END) { "inflate $code" }
                    parts.add(chunk.copyOf(chunk.size - z.avail_out.toInt()))
                    if (code == Z_STREAM_END) break
                }
            }
        }
    } finally {
        inflateEnd(z.ptr)
    }
    val out = ByteArray(parts.sumOf { it.size })
    var at = 0
    for (p in parts) { p.copyInto(out, at); at += p.size }
    out
}

class GZIPInputStream(source: InputStream, bufferSize: Int = 0) : InputStream(inflateAll(source.readBytes(), 31))

class ZipEntry(val name: String, internal val method: Int, internal val packed: Int, internal val header: Int) {
    val isDirectory: Boolean get() = name.endsWith("/")
}

class ZipFile(file: File) : AutoCloseable {
    private val data = file.readBytes()
    private val list = LinkedHashMap<String, ZipEntry>()

    private fun u16(at: Int) = (data[at].toInt() and 0xFF) or ((data[at + 1].toInt() and 0xFF) shl 8)
    private fun u32(at: Int) = u16(at) or (u16(at + 2) shl 16)

    init {
        var end = data.size - 22
        while (end >= 0 && u32(end) != 0x06054b50) end--
        require(end >= 0) { "not a zip" }
        var at = u32(end + 16)
        repeat(u16(end + 10)) {
            require(u32(at) == 0x02014b50) { "bad zip directory" }
            val nameLen = u16(at + 28)
            val name = data.decodeToString(at + 46, at + 46 + nameLen)
            list[name] = ZipEntry(name, u16(at + 10), u32(at + 20), u32(at + 42))
            at += 46 + nameLen + u16(at + 30) + u16(at + 32)
        }
    }

    fun entries(): Iterator<ZipEntry> = list.values.iterator()
    fun getEntry(name: String): ZipEntry? = list[name]

    fun getInputStream(e: ZipEntry): InputStream {
        val start = e.header + 30 + u16(e.header + 26) + u16(e.header + 28)
        val raw = data.copyOfRange(start, start + e.packed)
        return InputStream(if (e.method == 0) raw else inflateAll(raw, -15))
    }

    override fun close() {}
}
