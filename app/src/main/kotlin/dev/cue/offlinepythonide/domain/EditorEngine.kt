package dev.cue.offlinepythonide.domain

import java.util.Locale

/** Small, allocation-conscious editor primitives shared by UI and tests. */
object EditorEngine {
    enum class TokenKind { KEYWORD, BUILTIN, STRING, COMMENT, NUMBER, DECORATOR }
    data class Token(val start: Int, val end: Int, val kind: TokenKind)
    data class Edit(val text: String, val cursor: Int)
    data class Completion(val label: String, val detail: String, val insertText: String)

    private val keywords = setOf(
        "False", "None", "True", "and", "as", "assert", "async", "await", "break", "class", "continue",
        "def", "del", "elif", "else", "except", "finally", "for", "from", "global", "if", "import",
        "in", "is", "lambda", "nonlocal", "not", "or", "pass", "raise", "return", "try", "while", "with", "yield",
    )
    private val builtins = setOf(
        "abs", "all", "any", "bool", "bytes", "callable", "chr", "classmethod", "dict", "dir", "enumerate",
        "filter", "float", "format", "getattr", "hasattr", "hash", "help", "id", "int", "isinstance", "iter",
        "len", "list", "map", "max", "min", "object", "open", "print", "property", "range", "repr", "reversed",
        "round", "set", "slice", "sorted", "staticmethod", "str", "sum", "super", "tuple", "type", "zip",
    )
    private val completionNames = (keywords.map { Completion(it, "Python keyword", it) } +
        builtins.map { Completion(it, "Python built-in", "$it(") } + listOf(
            Completion("if __name__ == '__main__':", "Main guard", "if __name__ == '__main__':\n    "),
            Completion("def", "Function definition", "def function_name():\n    pass"),
            Completion("for", "For loop", "for item in items:\n    "),
            Completion("class", "Class definition", "class ClassName:\n    pass"),
        )).distinctBy { it.label }.sortedBy { it.label }

    fun lineCount(text: String): Int = 1 + text.count { it == '\n' }

    fun lineForOffset(text: String, offset: Int): Int {
        val end = offset.coerceIn(0, text.length)
        var line = 1
        for (index in 0 until end) if (text[index] == '\n') line++
        return line
    }

    fun lineStartOffset(text: String, lineNumber: Int): Int {
        if (lineNumber <= 1) return 0
        var currentLine = 1
        for (index in text.indices) {
            if (text[index] == '\n' && ++currentLine == lineNumber) return index + 1
        }
        return text.length
    }

    /** Builds one line-start index for the UI to reuse across gutter and cursor calculations. */
    fun lineStartOffsets(text: String): IntArray {
        var starts = IntArray(16)
        var count = 1
        starts[0] = 0
        for (index in text.indices) {
            if (text[index] == '\n') {
                if (count == starts.size) starts = starts.copyOf(starts.size * 2)
                starts[count++] = index + 1
            }
        }
        return starts.copyOf(count)
    }

    /** Returns a zero-based line index, using the cached line-start array from [lineStartOffsets]. */
    fun lineIndexForOffset(lineStarts: IntArray, offset: Int): Int {
        if (lineStarts.isEmpty()) return 0
        val target = offset.coerceAtLeast(0)
        val found = lineStarts.binarySearch(target)
        return (if (found >= 0) found else -found - 2).coerceIn(0, lineStarts.lastIndex)
    }

    fun offsetForLine(lineStarts: IntArray, lineNumber: Int): Int =
        lineStarts.getOrElse((lineNumber - 1).coerceAtLeast(0)) { lineStarts.lastOrNull() ?: 0 }

    fun searchOffsets(text: String, query: String, matchCase: Boolean = false): List<Int> {
        if (query.isEmpty()) return emptyList()
        val source = if (matchCase) text else text.lowercase(Locale.ROOT)
        val target = if (matchCase) query else query.lowercase(Locale.ROOT)
        val result = ArrayList<Int>()
        var from = 0
        while (from <= source.length - target.length) {
            val hit = source.indexOf(target, from)
            if (hit < 0) break
            result += hit
            from = hit + maxOf(1, target.length)
        }
        return result
    }

    fun replaceAll(text: String, query: String, replacement: String, matchCase: Boolean = true): String {
        if (query.isEmpty()) return text
        if (matchCase) return text.replace(query, replacement)
        val regex = Regex(Regex.escape(query), RegexOption.IGNORE_CASE)
        return regex.replace(text) { replacement }
    }

    fun insertWithSmartPairing(text: String, cursor: Int, inserted: String, indentUnit: String = "    "): Edit {
        val at = cursor.coerceIn(0, text.length)
        val before = text.substring(0, at)
        val after = text.substring(at)
        if (inserted.length == 1) {
            val pairs = mapOf('(' to ')', '[' to ']', '{' to '}', '\'' to '\'', '"' to '"')
            val close = pairs[inserted[0]]
            if (close != null && after.firstOrNull() != close) {
                return Edit(before + inserted + close + after, at + 1)
            }
        }
        if (inserted == "\n") {
            val line = before.substringAfterLast('\n')
            val base = line.takeWhile { it == ' ' || it == '\t' }
            val trim = line.trimEnd()
            val continues = trim.endsWith(':') || trim.endsWith('(') || trim.endsWith('[') || trim.endsWith('{')
            val indent = base + if (continues) indentUnit else ""
            val addition = "\n$indent"
            return Edit(before + addition + after, at + addition.length)
        }
        return Edit(before + inserted + after, at + inserted.length)
    }

    fun completions(prefix: String, limit: Int = 12): List<Completion> {
        if (prefix.isBlank()) return emptyList()
        return completionNames.asSequence()
            .filter { it.label.startsWith(prefix, ignoreCase = true) }
            .take(limit.coerceIn(1, 100))
            .toList()
    }

    /** Lexes only the tokens needed for coloring; offsets always refer to the original source. */
    fun highlightTokens(source: String): List<Token> {
        val tokens = ArrayList<Token>()
        var i = 0
        while (i < source.length) {
            val c = source[i]
            if (c == '#') {
                val start = i
                while (i < source.length && source[i] != '\n') i++
                tokens += Token(start, i, TokenKind.COMMENT)
            } else if (c == '\'' || c == '"') {
                val start = i
                val quote = c
                val triple = i + 2 < source.length && source[i + 1] == quote && source[i + 2] == quote
                i += if (triple) 3 else 1
                while (i < source.length) {
                    if (source[i] == '\\') { i = (i + 2).coerceAtMost(source.length); continue }
                    if (source[i] == quote && (!triple || (i + 2 < source.length && source[i + 1] == quote && source[i + 2] == quote))) {
                        i += if (triple) 3 else 1
                        break
                    }
                    i++
                }
                tokens += Token(start, i, TokenKind.STRING)
            } else if (c.isDigit()) {
                val start = i++
                while (i < source.length && (source[i].isLetterOrDigit() || source[i] in "._")) i++
                tokens += Token(start, i, TokenKind.NUMBER)
            } else if (c == '_' || c.isLetter()) {
                val start = i++
                while (i < source.length && (source[i] == '_' || source[i].isLetterOrDigit())) i++
                val word = source.substring(start, i)
                val kind = when {
                    word in keywords -> TokenKind.KEYWORD
                    word in builtins -> TokenKind.BUILTIN
                    source.substring(0, start).trimEnd().endsWith('@') -> TokenKind.DECORATOR
                    else -> null
                }
                if (kind != null) tokens += Token(start, i, kind)
            } else i++
        }
        return tokens
    }
}
