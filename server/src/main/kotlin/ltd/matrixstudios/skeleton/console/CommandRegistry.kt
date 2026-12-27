package ltd.matrixstudios.skeleton.console

import ltd.matrixstudios.skeleton.hosting.HostingException
import org.slf4j.LoggerFactory

class CommandRegistry(val commands: List<Command>, private val aliases: Map<String, String> = emptyMap())
{
    private val logger = LoggerFactory.getLogger("skeleton.console")

    init
    {
        val duplicates = commands.groupBy { it.name }.filterValues { it.size > 1 }.keys

        require(duplicates.isEmpty()) { "Duplicate console commands: $duplicates" }
    }

    val groups: List<String>
        get() = commands.map { it.group }.distinct()

    fun inGroup(group: String): List<Command> = commands.filter { it.group == group }

    fun normalize(words: List<String>): List<String>
    {
        if (words.isEmpty())
        {
            return words
        }

        val first = words.first().lowercase()

        return listOf(aliases[first] ?: first) + words.drop(1)
    }

    fun find(words: List<String>): Pair<Command, List<String>>?
    {
        val normalized = normalize(words)

        return commands
            .filter { matchesPath(it, normalized) }
            .maxByOrNull { it.path.size }
            ?.let { it to normalized.drop(it.path.size) }
    }

    fun dispatch(words: List<String>, out: ConsoleOutput)
    {
        val match = find(words)

        if (match == null)
        {
            handleUnknown(words, out)
            return
        }

        val (command, values) = match

        if (!command.accepts(values.size))
        {
            out.error("Usage: ${command.usage}")
            return
        }

        try
        {
            command.action(CommandContext(command, values, out))
        } catch (exception: CommandException)
        {
            out.error(exception.message ?: "The command failed")
        } catch (exception: HostingException)
        {
            out.error(exception.message ?: exception.status.description)
        } catch (exception: Exception)
        {
            out.error("${command.name} failed: ${exception.message ?: exception::class.simpleName}")
            logger.warn("The console command ${command.name} failed", exception)
        }
    }

    fun printCommands(list: List<Command>, out: ConsoleOutput)
    {
        val width = list.maxOfOrNull { it.usage.length } ?: 0

        list.forEach { out.line("  ${it.usage.padEnd(width)}  ${it.description}") }
    }

    fun completions(previous: List<String>, source: (ArgumentKind) -> List<String>): List<String>
    {
        val normalized = normalize(previous)

        val nextPathWords = commands
            .filter { it.path.size > normalized.size && normalized.indices.all { index -> it.path[index] == normalized[index].lowercase() } }
            .map { it.path[normalized.size] }

        if (previous.isEmpty())
        {
            return (nextPathWords + aliases.keys).distinct().sorted()
        }

        val argumentWords = find(previous)?.let { (command, values) ->
            when (val kind = command.argumentAt(values.size)?.kind)
            {
                null -> emptyList()
                ArgumentKind.GROUP -> groups
                else -> source(kind)
            }
        }.orEmpty()

        return (nextPathWords + argumentWords).distinct()
    }

    private fun matchesPath(command: Command, words: List<String>): Boolean =
        words.size >= command.path.size && command.path.indices.all { words[it].lowercase() == command.path[it] }

    private fun handleUnknown(words: List<String>, out: ConsoleOutput)
    {
        val normalized = normalize(words)
        val group = normalized.first().lowercase()
        val groupCommands = inGroup(group)

        if (groupCommands.isEmpty())
        {
            out.error("Unknown command ${words.first()}. Type help to see every command.")
            return
        }

        if (normalized.size == 1)
        {
            val list = groupCommands.firstOrNull { it.path == listOf(group, "list") }

            if (list != null)
            {
                dispatch(list.path, out)
                return
            }
        } else
        {
            out.error("Unknown command ${normalized.take(2).joinToString(" ")}.")
        }

        out.line("Commands for $group:")
        printCommands(groupCommands, out)
    }
}
