package ltd.matrixstudios.skeleton.console

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CommandRegistryTest
{
    private class RecordingOutput(answers: List<String> = emptyList()) : ConsoleOutput
    {
        private val pending = ArrayDeque(answers)

        val lines = mutableListOf<String>()
        val errors = mutableListOf<String>()

        override fun line(text: String)
        {
            lines += text
        }

        override fun error(text: String)
        {
            errors += text
        }

        override fun printAbove(text: String)
        {
            lines += text
        }

        override fun prompt(text: String): String? = pending.removeFirstOrNull()
    }

    private val calls = mutableListOf<String>()

    private val registry = CommandRegistry(
        listOf(
            Command(listOf("status"), "Show status") { calls += "status" },
            Command(listOf("server", "list"), "List servers", listOf(Argument("owner", optional = true))) {
                calls += "list ${textOrNull("owner") ?: "everyone"}"
            },
            Command(
                listOf("server", "exec"),
                "Run a program",
                listOf(Argument("server", ArgumentKind.SERVER), Argument("program", variadic = true))
            ) {
                calls += "exec ${text("server")} ${rest("program").joinToString("|")}"
            },
            Command(listOf("server", "resize"), "Resize", listOf(Argument("server", ArgumentKind.SERVER), Argument("memoryMb", ArgumentKind.NUMBER))) {
                calls += "resize ${int("memoryMb")}"
            },
            Command(listOf("auth", "status"), "Auth status") { calls += "auth" },
            Command(listOf("fail"), "Fails") { throw IllegalStateException("boom") },
            Command(listOf("refuse"), "Refuses") { throw CommandException("not allowed") },
            Command(listOf("ask"), "Asks") { calls += "answer ${out.confirm("Sure?")}" },
            Command(listOf("help"), "Help", listOf(Argument("group", ArgumentKind.GROUP, optional = true))) { calls += "help" }
        ),
        mapOf("servers" to "server")
    )

    private fun run(vararg words: String, answers: List<String> = emptyList()): RecordingOutput =
        RecordingOutput(answers).also { registry.dispatch(words.toList(), it) }

    @Test
    fun runsTheMatchingCommandWithItsArguments()
    {
        run("server", "list", "alice")
        run("SERVER", "List")

        assertEquals(listOf("list alice", "list everyone"), calls)
    }

    @Test
    fun collectsVariadicArguments()
    {
        run("server", "exec", "myworld", "say", "hello world")

        assertEquals(listOf("exec myworld say|hello world"), calls)
    }

    @Test
    fun resolvesGroupAliases()
    {
        run("servers", "list")

        assertEquals(listOf("list everyone"), calls)
    }

    @Test
    fun runsListWhenOnlyTheGroupIsGiven()
    {
        run("servers")

        assertEquals(listOf("list everyone"), calls)
    }

    @Test
    fun showsTheGroupWhenItHasNoListCommand()
    {
        val output = run("auth")

        assertTrue(calls.isEmpty())
        assertTrue(output.errors.isEmpty())
        assertTrue(output.lines.any { it.contains("auth status") })
    }

    @Test
    fun reportsUnknownCommands()
    {
        assertTrue(run("nope").errors.single().contains("Type help"))

        val unknownSubcommand = run("server", "nope")

        assertEquals("Unknown command server nope.", unknownSubcommand.errors.single())
        assertTrue(unknownSubcommand.lines.any { it.contains("server list") })
    }

    @Test
    fun printsUsageForWrongArgumentCounts()
    {
        assertEquals("Usage: server exec <server> <program...>", run("server", "exec", "myworld").errors.single())
        assertEquals("Usage: status", run("status", "extra").errors.single())
        assertTrue(calls.isEmpty())
    }

    @Test
    fun explainsBadNumbers()
    {
        assertEquals("memoryMb must be a number, not lots", run("server", "resize", "myworld", "lots").errors.single())
    }

    @Test
    fun reportsFailuresWithoutThrowing()
    {
        assertEquals("not allowed", run("refuse").errors.single())
        assertEquals("fail failed: boom", run("fail").errors.single())
    }

    @Test
    fun confirmsOnlyOnYes()
    {
        run("ask", answers = listOf("y"))
        run("ask", answers = listOf("YES"))
        run("ask", answers = listOf(""))
        run("ask")

        assertEquals(listOf("answer true", "answer true", "answer false", "answer false"), calls)
    }

    @Test
    fun completesCommandsSubcommandsAndArguments()
    {
        val source = { kind: ArgumentKind -> if (kind == ArgumentKind.SERVER) listOf("myworld", "otherworld") else emptyList() }

        val topLevel = registry.completions(emptyList(), source)

        assertTrue(listOf("status", "server", "auth", "servers").all { it in topLevel }, topLevel.toString())
        assertEquals(listOf("list", "exec", "resize"), registry.completions(listOf("server"), source))
        assertEquals(listOf("list", "exec", "resize"), registry.completions(listOf("servers"), source))
        assertEquals(listOf("myworld", "otherworld"), registry.completions(listOf("server", "exec"), source))
        assertEquals(emptyList(), registry.completions(listOf("server", "exec", "myworld"), source))
        assertEquals(registry.groups, registry.completions(listOf("help"), source))
    }

    @Test
    fun refusesDuplicateCommands()
    {
        val duplicate = runCatching {
            CommandRegistry(listOf(Command(listOf("a"), "one") {}, Command(listOf("a"), "two") {}))
        }

        assertFalse(duplicate.isSuccess)
    }
}
