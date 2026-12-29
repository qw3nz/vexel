package java.io

import kotlinx.cinterop.BooleanVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.posix.SEEK_SET
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fread
import platform.posix.fseek
import platform.posix.memcpy

interface Closeable : AutoCloseable

class FileNotFoundException(message: String) : Exception(message)
class EOFException : Exception()

private val fm get() = NSFileManager.defaultManager

class File(path: String) {
    val path: String = path.trimEnd('/').ifEmpty { "/" }

    constructor(parent: File?, child: String) : this(if (parent == null) child else "${parent.path}/$child")
    constructor(parent: String, child: String) : this("$parent/$child")

    val name: String get() = path.substringAfterLast('/')
    val extension: String get() = name.substringAfterLast('.', "")
    val nameWithoutExtension: String get() = name.substringBeforeLast('.')
    val parentFile: File? get() = if ('/' in path) File(path.substringBeforeLast('/')) else null
    val absolutePath: String get() = path

    fun resolve(child: String) = File(this, child)

    private fun directoryFlag(): Boolean? = memScoped {
        val dir = alloc<BooleanVar>()
        if (fm.fileExistsAtPath(path, dir.ptr)) dir.value else null
    }

    fun exists(): Boolean = directoryFlag() != null
    val isFile: Boolean get() = directoryFlag() == false
    val isDirectory: Boolean get() = directoryFlag() == true

    private fun attribute(key: Any?): Any? = fm.attributesOfItemAtPath(path, null)?.get(key)
    fun length(): Long = (attribute(NSFileSize) as? NSNumber)?.longLongValue ?: 0L
    fun lastModified(): Long = ((attribute(NSFileModificationDate) as? NSDate)?.timeIntervalSince1970?.times(1000))?.toLong() ?: 0L

    fun mkdirs(): Boolean = fm.createDirectoryAtPath(path, true, null, null)
    fun delete(): Boolean = fm.removeItemAtPath(path, null)
    fun deleteRecursively(): Boolean = !exists() || fm.removeItemAtPath(path, null)

    fun renameTo(to: File): Boolean {
        if (to.exists()) to.delete()
        return fm.moveItemAtPath(path, to.path, null)
    }

    fun list(): Array<String>? =
        if (!isDirectory) null else fm.contentsOfDirectoryAtPath(path, null)?.map { it as String }?.toTypedArray()

    fun listFiles(): Array<File>? = list()?.map { File(this, it) }?.toTypedArray()
    fun listFiles(filter: (File) -> Boolean): Array<File>? = listFiles()?.filter(filter)?.toTypedArray()

    fun walkTopDown(): Sequence<File> = sequence {
        yield(this@File)
        listFiles()?.forEach { yieldAll(it.walkTopDown()) }
    }

    fun readBytes(): ByteArray {
        val data = NSData.dataWithContentsOfFile(path) ?: throw FileNotFoundException(path)
        val n = data.length.toInt()
        val out = ByteArray(n)
        if (n > 0) out.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
        return out
    }

    fun writeBytes(bytes: ByteArray) {
        val data = if (bytes.isEmpty()) NSData() else bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.convert()) }
        if (!data.writeToFile(path, true)) throw FileNotFoundException(path)
    }

    fun readText(): String = readBytes().decodeToString()
    fun writeText(text: String) = writeBytes(text.encodeToByteArray())

    fun inputStream(): InputStream = InputStream(readBytes())
    fun outputStream(): OutputStream = FileOutputStream(this)
}

/** Читает из памяти: файлы проекта и ресурсы небольшие. */
open class InputStream(private val data: ByteArray) : Closeable {
    private var pos = 0

    fun read(into: ByteArray): Int {
        if (pos >= data.size) return -1
        val n = minOf(into.size, data.size - pos)
        data.copyInto(into, 0, pos, pos + n)
        pos += n
        return n
    }

    fun readBytes(): ByteArray = data.copyOfRange(pos, data.size).also { pos = data.size }

    fun copyTo(out: OutputStream, bufferSize: Int = 0): Long {
        val rest = readBytes()
        out.write(rest)
        return rest.size.toLong()
    }

    fun buffered(size: Int = 0): InputStream = this
    fun bufferedReader(): Reader = Reader(this)
    override fun close() {}
}

class ByteArrayInputStream(data: ByteArray) : InputStream(data)

class Reader(private val source: InputStream) : Closeable {
    fun readText(): String = source.readBytes().decodeToString()
    override fun close() {}
}

abstract class OutputStream : Closeable {
    abstract fun write(bytes: ByteArray)
    override fun close() {}
}

class FileOutputStream(private val file: File) : OutputStream() {
    private val parts = ArrayList<ByteArray>()

    override fun write(bytes: ByteArray) { parts.add(bytes.copyOf()) }

    override fun close() {
        val out = ByteArray(parts.sumOf { it.size })
        var at = 0
        for (p in parts) { p.copyInto(out, at); at += p.size }
        file.writeBytes(out)
    }
}

class DataInputStream(source: InputStream) : Closeable {
    private val data = source.readBytes()
    private var pos = 0

    private fun byte(): Int {
        if (pos >= data.size) throw EOFException()
        return data[pos++].toInt() and 0xFF
    }

    fun readUnsignedShort(): Int = (byte() shl 8) or byte()
    fun readInt(): Int = (byte() shl 24) or (byte() shl 16) or (byte() shl 8) or byte()

    fun readFully(into: ByteArray) {
        if (pos + into.size > data.size) throw EOFException()
        data.copyInto(into, 0, pos, pos + into.size)
        pos += into.size
    }

    fun skipBytes(n: Int): Int {
        val k = minOf(n, data.size - pos)
        pos += k
        return k
    }

    override fun close() {}
}

class RandomAccessFile(file: File, mode: String) : Closeable {
    private val handle = fopen(file.path, "rb") ?: throw FileNotFoundException(file.path)

    fun seek(offset: Long) { fseek(handle, offset.convert(), SEEK_SET) }

    fun readFully(into: ByteArray) {
        if (into.isEmpty()) return
        val n = into.usePinned { fread(it.addressOf(0), 1.convert(), into.size.convert(), handle) }
        if (n.toInt() != into.size) throw EOFException()
    }

    override fun close() { fclose(handle) }
}
