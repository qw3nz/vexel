package javax.xml.parsers

import java.io.InputStream
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Text

/** Разбор XML в объёме, нужном для SVG: элементы, атрибуты, текст. */
class DocumentBuilderFactory {
    var isNamespaceAware = false
    fun setFeature(name: String, value: Boolean) {}
    fun newDocumentBuilder() = DocumentBuilder()

    companion object {
        fun newInstance() = DocumentBuilderFactory()
    }
}

class DocumentBuilder {
    private val attr = Regex("([^\\s=/]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')")
    private val entity = Regex("&(#x?[0-9a-fA-F]+|[a-z]+);")

    private fun unescape(s: String): String = if ('&' !in s) s else entity.replace(s) { m ->
        val e = m.groupValues[1]
        when {
            e == "amp" -> "&"
            e == "lt" -> "<"
            e == "gt" -> ">"
            e == "quot" -> "\""
            e == "apos" -> "'"
            e.startsWith("#x") -> e.substring(2).toInt(16).toChar().toString()
            e.startsWith("#") -> e.substring(1).toInt().toChar().toString()
            else -> m.value
        }
    }

    fun parse(input: InputStream): Document {
        val s = input.readBytes().decodeToString()
        val open = ArrayList<Element>()
        var root: Element? = null
        var i = 0
        fun after(mark: String): Int = s.indexOf(mark, i).let { require(it >= 0) { "unclosed" }; it + mark.length }
        while (i < s.length) {
            if (s[i] != '<') {
                val end = s.indexOf('<', i).let { if (it < 0) s.length else it }
                open.lastOrNull()?.append(Text(unescape(s.substring(i, end))))
                i = end
                continue
            }
            when {
                s.startsWith("<!--", i) -> i = after("-->")
                s.startsWith("<![CDATA[", i) -> {
                    val end = after("]]>")
                    open.lastOrNull()?.append(Text(s.substring(i + 9, end - 3)))
                    i = end
                }
                s.startsWith("<?", i) -> i = after("?>")
                s.startsWith("<!", i) -> i = after(">")
                s.startsWith("</", i) -> { open.removeLastOrNull(); i = after(">") }
                else -> {
                    var j = i + 1
                    var q = ' '
                    while (j < s.length && (q != ' ' || s[j] != '>')) {
                        val c = s[j]
                        if (q == ' ' && (c == '"' || c == '\'')) q = c else if (c == q) q = ' '
                        j++
                    }
                    require(j < s.length) { "unclosed tag" }
                    var body = s.substring(i + 1, j)
                    val selfClosed = body.endsWith("/")
                    if (selfClosed) body = body.dropLast(1)
                    val name = body.takeWhile { !it.isWhitespace() }
                    val values = attr.findAll(body.substring(name.length)).associate {
                        it.groupValues[1] to unescape(it.groups[2]?.value ?: it.groups[3]?.value ?: "")
                    }
                    val el = Element(name, values)
                    open.lastOrNull()?.append(el) ?: run { if (root == null) root = el }
                    if (!selfClosed) open.add(el)
                    i = j + 1
                }
            }
        }
        return Document(requireNotNull(root) { "no root element" })
    }
}
