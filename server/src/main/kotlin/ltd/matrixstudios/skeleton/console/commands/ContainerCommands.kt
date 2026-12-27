package ltd.matrixstudios.skeleton.console.commands

import com.github.dockerjava.api.model.Container
import ltd.matrixstudios.skeleton.GSON
import ltd.matrixstudios.skeleton.console.Argument
import ltd.matrixstudios.skeleton.console.ArgumentKind
import ltd.matrixstudios.skeleton.console.Command
import ltd.matrixstudios.skeleton.console.CommandContext
import ltd.matrixstudios.skeleton.console.CommandException
import ltd.matrixstudios.skeleton.console.Formatting
import ltd.matrixstudios.skeleton.console.table
import ltd.matrixstudios.skeleton.deployment.container.ContainerTools
import ltd.matrixstudios.skeleton.hosting.HostedServerContainers
import ltd.matrixstudios.skeleton.hosting.HostedServerRepository

object ContainerCommands
{
    private val container = Argument("container", ArgumentKind.CONTAINER)

    val commands: List<Command> = listOf(
        Command(
            listOf("container", "list"),
            "List running Docker containers. Add all to include stopped ones",
            listOf(Argument("all", optional = true))
        ) {
            val includeStopped = when (textOrNull("all")?.lowercase())
            {
                null -> false
                "all" -> true
                else -> throw CommandException("Usage: ${command.usage}")
            }

            val slugs = HostedServerRepository.findAll().associate { it.id to it.slug }

            out.table(
                listOf("NAME", "IMAGE", "STATE", "STATUS", "SERVER", "ID"),
                ContainerTools.list(includeStopped).map {
                    listOf(
                        ContainerTools.displayName(it),
                        it.image.orEmpty().let { image -> if (image.startsWith("sha256:")) Formatting.shortId(image) else image },
                        it.state.orEmpty(),
                        it.status.orEmpty(),
                        it.labels?.get(HostedServerContainers.SERVER_LABEL)?.let { id -> slugs[id] ?: "unknown" }.orEmpty(),
                        Formatting.shortId(it.id)
                    )
                },
                if (includeStopped) "There are no containers." else "No containers are running. Use container list all to include stopped ones."
            )
        },
        Command(listOf("container", "info"), "Show a container's full Docker inspection", listOf(container)) {
            out.line(GSON.toJson(ContainerTools.inspect(CommandSupport.container(text("container")).id)))
        },
        Command(
            listOf("container", "logs"),
            "Show the last lines of a container's log, 50 by default",
            listOf(container, Argument("lines", ArgumentKind.NUMBER, optional = true))
        ) {
            val lines = CommandSupport.logLines(intOrNull("lines"))

            ContainerTools.logs(CommandSupport.container(text("container")).id, lines).forEach { out.line(it) }
        },
        Command(listOf("container", "follow"), "Stream a container's log until you press Enter", listOf(container)) {
            CommandSupport.follow(CommandSupport.container(text("container")).id, out)
        },
        Command(listOf("container", "stats"), "Show a container's CPU, memory, network and process use", listOf(container)) {
            val target = CommandSupport.container(text("container"))

            CommandSupport.printStats(target.id, ContainerTools.displayName(target), out)
        },
        Command(listOf("container", "start"), "Start a container that Skeleton does not manage as a hosted server", listOf(container)) {
            change("Started") { ContainerTools.start(it.id) }
        },
        Command(listOf("container", "stop"), "Stop a container that Skeleton does not manage as a hosted server", listOf(container)) {
            change("Stopped") { ContainerTools.stop(it.id) }
        },
        Command(listOf("container", "restart"), "Restart a container that Skeleton does not manage as a hosted server", listOf(container)) {
            change("Restarted") { ContainerTools.restart(it.id) }
        },
        Command(listOf("container", "kill"), "Kill a container that Skeleton does not manage as a hosted server", listOf(container)) {
            change("Killed") { ContainerTools.kill(it.id) }
        },
        Command(listOf("container", "remove"), "Remove a container that Skeleton does not manage as a hosted server", listOf(container)) {
            val target = unmanaged(text("container"))

            if (out.confirm("Remove ${ContainerTools.displayName(target)}? It is stopped first if it is running."))
            {
                ContainerTools.remove(target.id)
                out.line("Removed ${ContainerTools.displayName(target)}.")
            } else
            {
                out.line("Cancelled.")
            }
        }
    )

    private fun CommandContext.change(done: String, action: (Container) -> Unit)
    {
        val target = unmanaged(text("container"))

        action(target)
        out.line("$done ${ContainerTools.displayName(target)}.")
    }

    private fun unmanaged(reference: String): Container
    {
        val target = CommandSupport.container(reference)
        val serverId = target.labels?.get(HostedServerContainers.SERVER_LABEL) ?: return target
        val slug = HostedServerRepository.findById(serverId)?.slug ?: serverId

        throw CommandException(
            "${ContainerTools.displayName(target)} belongs to the hosted server $slug. Use the server commands so Skeleton keeps it in the right state."
        )
    }
}
