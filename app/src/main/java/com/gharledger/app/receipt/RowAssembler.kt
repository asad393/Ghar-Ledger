package com.gharledger.app.receipt

/** A line of OCR text with its on-screen position. */
data class OcrLine(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val centerY: Int get() = (top + bottom) / 2
    val height: Int get() = (bottom - top).coerceAtLeast(1)
}

/**
 * OCR returns item names and prices as separate blocks when they sit in
 * different columns. This joins pieces that share the same visual row, so
 * "1x Zinger Burger" and "Rs. 650" become "1x Zinger Burger  Rs. 650".
 */
object RowAssembler {
    fun assemble(lines: List<OcrLine>): List<String> {
        if (lines.isEmpty()) return emptyList()
        if (lines.all { it.top == 0 && it.bottom == 0 }) return lines.map { it.text }
        val sorted = lines.sortedWith(compareBy({ it.centerY }, { it.left }))
        val rows = mutableListOf<MutableList<OcrLine>>()
        for (line in sorted) {
            val row = rows.lastOrNull()
            if (row != null) {
                val rowCenter = row.sumOf { it.centerY } / row.size
                val rowHeight = row.maxOf { it.height }
                if (kotlin.math.abs(line.centerY - rowCenter) <= maxOf(rowHeight, line.height) / 2) {
                    row.add(line)
                    continue
                }
            }
            rows.add(mutableListOf(line))
        }
        return rows.map { r -> r.sortedBy { it.left }.joinToString("  ") { it.text.trim() } }
    }
}
