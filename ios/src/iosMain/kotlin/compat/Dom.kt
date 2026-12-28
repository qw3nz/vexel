package org.w3c.dom

open class Node(open val nodeType: Short) {
    var nextSibling: Node? = null
    open val textContent: String? get() = null

    companion object {
        const val ELEMENT_NODE: Short = 1
        const val TEXT_NODE: Short = 3
    }
}

class Text(private val value: String) : Node(3) {
    override val textContent: String get() = value
}

class Element(val tagName: String, private val attributes: Map<String, String>) : Node(1) {
    private val children = ArrayList<Node>()
    val firstChild: Node? get() = children.firstOrNull()

    fun append(n: Node) {
        children.lastOrNull()?.nextSibling = n
        children.add(n)
    }

    fun getAttribute(name: String): String = attributes[name] ?: ""
    override val textContent: String get() = children.joinToString("") { it.textContent.orEmpty() }
}

class Document(val documentElement: Element)
