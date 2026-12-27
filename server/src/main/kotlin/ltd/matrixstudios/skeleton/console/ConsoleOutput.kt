package ltd.matrixstudios.skeleton.console

interface ConsoleOutput
{
    fun line(text: String = "")

    fun error(text: String)

    fun printAbove(text: String)

    fun prompt(text: String): String?

    fun clear()
    {
    }

    fun confirm(question: String): Boolean = prompt("$question [y/N] ")?.trim()?.lowercase() in setOf("y", "yes")
}

fun ConsoleOutput.table(headers: List<String>, rows: List<List<String>>, empty: String)
{
    if (rows.isEmpty())
    {
        line(empty)
        return
    }

    Table.render(headers, rows).forEach { line(it) }
}

fun ConsoleOutput.fields(values: List<Pair<String, String>>)
{
    val width = values.maxOfOrNull { it.first.length } ?: 0

    values.forEach { (name, value) -> line("  ${name.padEnd(width)}  $value") }
}
