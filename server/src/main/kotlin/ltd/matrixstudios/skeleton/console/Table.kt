package ltd.matrixstudios.skeleton.console

object Table
{
    fun render(headers: List<String>, rows: List<List<String>>): List<String>
    {
        val widths = headers.indices.map { column ->
            (listOf(headers[column]) + rows.map { it.getOrElse(column) { "" } }).maxOf { it.length }
        }

        fun format(cells: List<String>): String = headers.indices
            .joinToString("  ") { column -> cells.getOrElse(column) { "" }.padEnd(widths[column]) }
            .trimEnd()

        return listOf(format(headers)) + rows.map { format(it) }
    }
}
