package dev.cue.offlinepythonide

import dev.cue.offlinepythonide.domain.EditorEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/** One million deterministic, bounded-memory cases exercise the Kotlin editor core. */
class MillionEditorCasesTest {
    @Test
    fun cachedLineIndexMatchesExistingLineHelpers() {
        val sources = listOf("", "one", "one\ntwo", "\n\n", "alpha\nbeta\ngamma\n")
        sources.forEach { source ->
            val starts = EditorEngine.lineStartOffsets(source)
            assertEquals(EditorEngine.lineCount(source), starts.size)
            for (offset in 0..source.length) {
                val lineIndex = EditorEngine.lineIndexForOffset(starts, offset)
                assertEquals(EditorEngine.lineForOffset(source, offset) - 1, lineIndex)
            }
            for (line in 1..starts.size) {
                assertEquals(EditorEngine.lineStartOffset(source, line), EditorEngine.offsetForLine(starts, line))
            }
        }
    }

    @Test
    fun oneMillionEditorPropertyCases() {
        var checksum = 0L
        val openers = charArrayOf('(', '[', '{', '\'', '"')

        repeat(CASE_COUNT) { case ->
            val source = "def f$case(x):\n    print($case)  # marker\n"
            val expectedLines = 1 + source.count { it == '\n' }
            assertCase(EditorEngine.lineCount(source) == expectedLines, case, "line count")

            val offset = ((case.toLong() * 2_654_435_761L) ushr 8).rem(source.length + 1).toInt()
            val expectedLine = 1 + source.substring(0, offset).count { it == '\n' }
            assertCase(EditorEngine.lineForOffset(source, offset) == expectedLine, case, "line at offset $offset")
            val expectedStart = source.lastIndexOf('\n', (offset - 1).coerceAtLeast(-1)).let { if (it < 0) 0 else it + 1 }
            assertCase(EditorEngine.lineStartOffset(source, expectedLine) == expectedStart, case, "line start")

            val tokens = EditorEngine.highlightTokens(source)
            var previousEnd = 0
            for (token in tokens) {
                assertCase(token.start >= previousEnd && token.start < token.end && token.end <= source.length, case, "highlight range")
                previousEnd = token.end
            }
            assertCase(tokens.any { it.kind == EditorEngine.TokenKind.KEYWORD && source.substring(it.start, it.end) == "def" }, case, "keyword token")
            assertCase(tokens.any { it.kind == EditorEngine.TokenKind.BUILTIN && source.substring(it.start, it.end) == "print" }, case, "builtin token")
            assertCase(tokens.any { it.kind == EditorEngine.TokenKind.COMMENT }, case, "comment token")

            val hit = EditorEngine.searchOffsets(source, "marker")
            assertCase(hit.size == 1 && source.startsWith("marker", hit[0]), case, "search result")
            val replaced = EditorEngine.replaceAll(source, "marker", "label")
            assertCase("label" in replaced && "marker" !in replaced, case, "replace result")

            val opener = openers[case % openers.size]
            val closer = when (opener) { '(' -> ')'; '[' -> ']'; '{' -> '}'; '\'' -> '\''; else -> '"' }
            val paired = EditorEngine.insertWithSmartPairing("", 0, opener.toString())
            assertCase(paired.text == "$opener$closer" && paired.cursor == 1, case, "smart pair")

            val indented = EditorEngine.insertWithSmartPairing("if ready:", 9, "\n")
            assertCase(indented.text == "if ready:\n    " && indented.cursor == indented.text.length, case, "smart indentation")
            assertCase(EditorEngine.completions("pri").any { it.label == "print" }, case, "completion")
            checksum += tokens.size + hit.size + offset
        }
        if (checksum == 0L) fail("Unexpected empty stress-test checksum")
        println("PASS: $CASE_COUNT deterministic editor property cases; checksum=$checksum")
    }

    private fun assertCase(condition: Boolean, case: Int, property: String) {
        if (!condition) fail("Case $case failed: $property")
    }

    companion object { private const val CASE_COUNT = 1_000_000 }
}
