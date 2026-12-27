package ltd.matrixstudios.skeleton.console

enum class ArgumentKind
{
    TEXT,
    NUMBER,
    SERVER,
    TEMPLATE,
    CONTAINER,
    IMAGE,
    LOGGER,
    LEVEL,
    GROUP
}

data class Argument(
    val name: String,
    val kind: ArgumentKind = ArgumentKind.TEXT,
    val optional: Boolean = false,
    val variadic: Boolean = false
)
{
    override fun toString(): String
    {
        val label = if (variadic) "$name..." else name

        return if (optional) "[$label]" else "<$label>"
    }
}

class Command(
    val path: List<String>,
    val description: String,
    val arguments: List<Argument> = emptyList(),
    val action: CommandContext.() -> Unit
)
{
    val name: String
        get() = path.joinToString(" ")

    val group: String
        get() = path.first()

    val usage: String
        get() = (path + arguments.map { it.toString() }).joinToString(" ")

    private val requiredCount = arguments.count { !it.optional }
    private val variadic = arguments.lastOrNull()?.variadic == true

    fun accepts(count: Int): Boolean = count >= requiredCount && (variadic || count <= arguments.size)

    fun argumentAt(index: Int): Argument? = arguments.getOrNull(index) ?: arguments.lastOrNull()?.takeIf { it.variadic }
}

class CommandException(message: String) : RuntimeException(message)

class CommandContext(val command: Command, private val values: List<String>, val out: ConsoleOutput)
{
    fun text(name: String): String = textOrNull(name)
        ?: throw CommandException("Missing $name. Usage: ${command.usage}")

    fun textOrNull(name: String): String? = values.getOrNull(indexOf(name))

    fun rest(name: String): List<String> = values.drop(indexOf(name))

    fun int(name: String): Int = number(name) { it.toIntOrNull() }

    fun intOrNull(name: String): Int? = textOrNull(name)?.let { int(name) }

    fun double(name: String): Double = number(name) { value -> value.toDoubleOrNull()?.takeIf { it.isFinite() } }

    fun doubleOrNull(name: String): Double? = textOrNull(name)?.let { double(name) }

    private fun indexOf(name: String): Int = command.arguments.indexOfFirst { it.name == name }.also {
        require(it >= 0) { "${command.name} has no argument called $name" }
    }

    private fun <T> number(name: String, convert: (String) -> T?): T
    {
        val value = text(name)

        return convert(value) ?: throw CommandException("$name must be a number, not $value")
    }
}
