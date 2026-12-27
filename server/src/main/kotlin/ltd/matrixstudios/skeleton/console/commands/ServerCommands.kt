package ltd.matrixstudios.skeleton.console.commands

import ltd.matrixstudios.skeleton.auth.Caller
import ltd.matrixstudios.skeleton.config
import ltd.matrixstudios.skeleton.console.Argument
import ltd.matrixstudios.skeleton.console.ArgumentKind
import ltd.matrixstudios.skeleton.console.Command
import ltd.matrixstudios.skeleton.console.ConsoleOutput
import ltd.matrixstudios.skeleton.console.Formatting
import ltd.matrixstudios.skeleton.console.fields
import ltd.matrixstudios.skeleton.console.table
import ltd.matrixstudios.skeleton.deployment.container.ContainerTools
import ltd.matrixstudios.skeleton.hosting.HostedServer
import ltd.matrixstudios.skeleton.hosting.HostedServerContainers
import ltd.matrixstudios.skeleton.hosting.HostedServerService
import ltd.matrixstudios.skeleton.hosting.routing.CreateServerRequest
import ltd.matrixstudios.skeleton.hosting.routing.HostedServerView

object ServerCommands
{
    private const val RCON_MISSING_EXIT_CODE = 127L
    private const val MEBIBYTE = 1024L * 1024L

    private val server = Argument("server", ArgumentKind.SERVER)
    private val memory = Argument("memoryMb", ArgumentKind.NUMBER)
    private val cpu = Argument("cpuCores", ArgumentKind.NUMBER, optional = true)

    val commands: List<Command> = listOf(
        Command(listOf("server", "list"), "List hosted servers, or only one owner's", listOf(Argument("owner", optional = true))) {
            val servers = HostedServerService.list(Caller.Admin, textOrNull("owner"))

            out.table(
                listOf("SLUG", "OWNER", "TEMPLATE", "MEMORY", "CPU", "DESIRED", "STATUS", "ID"),
                servers.map {
                    listOf(it.slug, it.ownerId, it.templateId, "${it.memoryMb} MB", it.cpuCores.toString(), it.desiredState.name.lowercase(), it.status, it.id)
                },
                "There are no hosted servers yet."
            )
        },
        Command(listOf("server", "info"), "Show everything about a hosted server", listOf(server)) {
            info(CommandSupport.server(text("server")), out)
        },
        Command(
            listOf("server", "create"),
            "Create and start a hosted server",
            listOf(Argument("owner"), Argument("slug"), Argument("template", ArgumentKind.TEMPLATE), memory, cpu)
        ) {
            val view = HostedServerService.create(
                Caller.Admin,
                CreateServerRequest(
                    ownerId = text("owner"),
                    slug = text("slug"),
                    templateId = CommandSupport.template(text("template")).id,
                    memoryMb = int("memoryMb"),
                    cpuCores = doubleOrNull("cpuCores") ?: 1.0
                )
            )

            out.line("Created ${view.slug} for ${view.ownerId} at ${view.address}. It is ${view.status}.")
        },
        Command(listOf("server", "start"), "Start a hosted server", listOf(server)) {
            report(HostedServerService.start(Caller.Admin, CommandSupport.server(text("server")).id), out)
        },
        Command(listOf("server", "stop"), "Stop a hosted server gracefully, waiting up to 60 seconds", listOf(server)) {
            val target = CommandSupport.server(text("server"))

            out.line("Stopping ${target.slug}. This can take up to a minute while the world saves.")
            report(HostedServerService.stop(Caller.Admin, target.id), out)
        },
        Command(listOf("server", "restart"), "Restart a hosted server", listOf(server)) {
            val target = CommandSupport.server(text("server"))

            out.line("Restarting ${target.slug}.")
            report(HostedServerService.restart(Caller.Admin, target.id), out)
        },
        Command(listOf("server", "delete"), "Delete a hosted server and move its world to the trash", listOf(server)) {
            val target = CommandSupport.server(text("server"))

            if (out.confirm("Delete ${target.slug}, owned by ${target.ownerId}? Its world moves to the trash."))
            {
                HostedServerService.delete(Caller.Admin, target.id)
                out.line("Deleted ${target.slug}. Its world is in the trash.")
            } else
            {
                out.line("Cancelled.")
            }
        },
        Command(
            listOf("server", "logs"),
            "Show the last lines of a hosted server's log, 50 by default",
            listOf(server, Argument("lines", ArgumentKind.NUMBER, optional = true))
        ) {
            val lines = CommandSupport.logLines(intOrNull("lines"))

            ContainerTools.logs(CommandSupport.containerOf(CommandSupport.server(text("server"))).id, lines).forEach { out.line(it) }
        },
        Command(listOf("server", "follow"), "Stream a hosted server's log until you press Enter", listOf(server)) {
            CommandSupport.follow(CommandSupport.containerOf(CommandSupport.server(text("server"))).id, out)
        },
        Command(listOf("server", "stats"), "Show a hosted server's CPU, memory, network and process use", listOf(server)) {
            val target = CommandSupport.server(text("server"))

            CommandSupport.printStats(CommandSupport.containerOf(target).id, target.slug, out)
        },
        Command(
            listOf("server", "cmd"),
            "Send a command to the Minecraft console through rcon-cli",
            listOf(server, Argument("command", variadic = true))
        ) {
            val container = CommandSupport.containerOf(CommandSupport.server(text("server")))
            val result = ContainerTools.exec(container.id, listOf("rcon-cli") + rest("command"), CommandSupport.EXEC_TIMEOUT_SECONDS)

            CommandSupport.printExec(result, out)

            if (result.exitCode == RCON_MISSING_EXIT_CODE)
            {
                out.error("This image has no rcon-cli. Images built on itzg/minecraft-server include it.")
            }
        },
        Command(
            listOf("server", "exec"),
            "Run a program inside a hosted server's container",
            listOf(server, Argument("program", variadic = true))
        ) {
            val container = CommandSupport.containerOf(CommandSupport.server(text("server")))

            CommandSupport.printExec(ContainerTools.exec(container.id, rest("program"), CommandSupport.EXEC_TIMEOUT_SECONDS), out)
        },
        Command(
            listOf("server", "resize"),
            "Change a hosted server's memory and CPU, which recreates its container",
            listOf(server, memory, cpu)
        ) {
            val target = CommandSupport.server(text("server"))
            val memoryMb = int("memoryMb")
            val cpuCores = doubleOrNull("cpuCores") ?: target.cpuCores

            if (out.confirm("Resize ${target.slug} to $memoryMb MB and $cpuCores cores? This restarts it."))
            {
                report(HostedServerService.resize(Caller.Admin, target.id, memoryMb, cpuCores), out)
            } else
            {
                out.line("Cancelled.")
            }
        },
        Command(
            listOf("server", "recreate"),
            "Recreate a hosted server's container, such as after a template rebuild. The world is kept",
            listOf(server)
        ) {
            val target = CommandSupport.server(text("server"))

            if (out.confirm("Recreate the container for ${target.slug}? This restarts it."))
            {
                report(HostedServerService.recreate(Caller.Admin, target.id), out)
            } else
            {
                out.line("Cancelled.")
            }
        },
        Command(listOf("server", "transfer"), "Give a hosted server to another owner", listOf(server, Argument("owner"))) {
            val view = HostedServerService.transfer(Caller.Admin, CommandSupport.server(text("server")).id, text("owner"))

            out.line("${view.slug} now belongs to ${view.ownerId}.")
        }
    )

    private fun report(view: HostedServerView, out: ConsoleOutput)
    {
        out.line("${view.slug} is ${view.status}.")
    }

    private fun info(server: HostedServer, out: ConsoleOutput)
    {
        val view = HostedServerService.get(Caller.Admin, server.id)
        val dataFolder = HostedServerContainers.dataDirectory(server.id)
        val containerLimit = (view.memoryMb.toLong() + config().getServerMemoryOverheadMb()) * MEBIBYTE
        val values = mutableListOf(
            "Id" to view.id,
            "Owner" to view.ownerId,
            "Address" to view.address,
            "Template" to view.templateId,
            "Memory" to "${view.memoryMb} MB heap, ${Formatting.bytes(containerLimit)} container limit",
            "CPU" to "${view.cpuCores} cores",
            "Desired state" to view.desiredState.name.lowercase(),
            "Status" to view.status,
            "Created" to Formatting.timestamp(view.createdAt),
            "Data" to "${dataFolder.path} (${Formatting.bytes(Formatting.directorySize(dataFolder))})"
        )

        HostedServerContainers.find(server.id)?.let { container ->
            val inspection = ContainerTools.inspect(container.id)

            values += "Container" to "${ContainerTools.displayName(container)} (${Formatting.shortId(container.id)})"
            values += "Image" to inspection.config?.image.orEmpty()
            values += "Started" to inspection.state?.startedAt.orEmpty()
            values += "Restarts" to (inspection.restartCount ?: 0).toString()
            values += "Network" to inspection.networkSettings?.networks.orEmpty().entries.joinToString { "${it.key} ${it.value.ipAddress}" }
        }

        out.line(view.slug)
        out.fields(values)
    }
}
