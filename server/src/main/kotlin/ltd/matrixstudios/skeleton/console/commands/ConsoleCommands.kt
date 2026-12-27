package ltd.matrixstudios.skeleton.console.commands

import ltd.matrixstudios.skeleton.console.CommandRegistry

object ConsoleCommands
{
    private val aliases = mapOf(
        "servers" to "server",
        "templates" to "template",
        "containers" to "container",
        "images" to "image",
        "exit" to "stop",
        "quit" to "stop",
        "shutdown" to "stop",
        "?" to "help"
    )

    fun registry(): CommandRegistry
    {
        lateinit var registry: CommandRegistry

        registry = CommandRegistry(
            SystemCommands.commands { registry } +
                ServerCommands.commands +
                TemplateCommands.commands +
                ContainerCommands.commands +
                ImageCommands.commands +
                RedisCommands.commands +
                AuthCommands.commands +
                TrashCommands.commands,
            aliases
        )

        return registry
    }
}
