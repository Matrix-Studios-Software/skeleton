package ltd.matrixstudios.skeleton.console.commands

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ltd.matrixstudios.amber.configurations.annotate.EntryName
import ltd.matrixstudios.amber.configurations.extension.key
import ltd.matrixstudios.skeleton.auth.AuthSettings
import ltd.matrixstudios.skeleton.auth.Caller
import ltd.matrixstudios.skeleton.config
import ltd.matrixstudios.skeleton.configuration.SkeletonConfiguration
import ltd.matrixstudios.skeleton.configuration.SkeletonConfigurationService
import ltd.matrixstudios.skeleton.console.Argument
import ltd.matrixstudios.skeleton.console.ArgumentKind
import ltd.matrixstudios.skeleton.console.Command
import ltd.matrixstudios.skeleton.console.CommandException
import ltd.matrixstudios.skeleton.console.CommandRegistry
import ltd.matrixstudios.skeleton.console.CompletionSources
import ltd.matrixstudios.skeleton.console.ConsoleOutput
import ltd.matrixstudios.skeleton.console.Formatting
import ltd.matrixstudios.skeleton.console.fields
import ltd.matrixstudios.skeleton.console.table
import ltd.matrixstudios.skeleton.database.DatabaseManager
import ltd.matrixstudios.skeleton.deployment.DeploymentService
import ltd.matrixstudios.skeleton.deployment.repository.RepositoryTemplateService
import ltd.matrixstudios.skeleton.health.ContainerHealthRoutine
import ltd.matrixstudios.skeleton.hosting.HostedServerService
import ltd.matrixstudios.skeleton.redis.RedisDatabaseManager
import java.lang.management.ManagementFactory
import kotlin.system.exitProcess

object SystemCommands
{
    private val secretSuffixes = listOf("-token", "-secret", "-password")

    fun commands(registry: () -> CommandRegistry): List<Command> = listOf(
        Command(
            listOf("help"),
            "Show every command, or only one group's",
            listOf(Argument("group", ArgumentKind.GROUP, optional = true))
        ) {
            help(registry(), textOrNull("group"), out)
        },
        Command(listOf("status"), "Show the health of Skeleton, Docker, Redis and Postgres") {
            status(out)
        },
        Command(listOf("config"), "Show the loaded configuration, with secrets hidden") {
            configuration(out)
        },
        Command(
            listOf("loglevel"),
            "Show log levels, or change one, such as loglevel skeleton.metrics info",
            listOf(Argument("logger", ArgumentKind.LOGGER, optional = true), Argument("level", ArgumentKind.LEVEL, optional = true))
        ) {
            logLevel(textOrNull("logger"), textOrNull("level"), out)
        },
        Command(listOf("reconcile"), "Start, stop or recreate hosted servers to match their desired state now") {
            HostedServerService.reconcileAll()
            out.line("Every hosted server now matches its desired state.")
        },
        Command(listOf("health"), "Run the legacy replica health check now") {
            ContainerHealthRoutine.pruneStoppedReplicas()
            out.line("The health check finished.")
        },
        Command(listOf("clear"), "Clear the screen") {
            out.clear()
        },
        Command(listOf("stop"), "Shut down Skeleton. Hosted servers keep running") {
            if (out.confirm("Shut down Skeleton? Hosted servers keep running."))
            {
                out.line("Shutting down.")
                exitProcess(0)
            }

            out.line("Cancelled.")
        }
    )

    private fun help(registry: CommandRegistry, requested: String?, out: ConsoleOutput)
    {
        if (requested == null)
        {
            val (general, grouped) = registry.commands.partition { it.path.size == 1 }

            out.line("General:")
            registry.printCommands(general, out)

            grouped.groupBy { it.group }.forEach { (group, commands) ->
                out.line("${group.replaceFirstChar { it.uppercase() }}:")
                registry.printCommands(commands, out)
            }

            out.line()
            out.line("Tab completes commands, servers, templates, containers and loggers. Quote arguments that contain spaces.")
            return
        }

        val group = registry.normalize(listOf(requested)).first()
        val commands = registry.inGroup(group)

        if (commands.isEmpty())
        {
            throw CommandException("There is no command group called $requested. Groups: ${registry.groups.joinToString()}")
        }

        registry.printCommands(commands, out)
    }

    private fun status(out: ConsoleOutput)
    {
        val runtime = Runtime.getRuntime()
        val usedHeap = runtime.totalMemory() - runtime.freeMemory()
        val auth = AuthSettings.fromConfig()

        out.fields(
            listOf(
                "Uptime" to Formatting.duration(ManagementFactory.getRuntimeMXBean().uptime),
                "Java" to "${System.getProperty("java.version")} (${System.getProperty("java.vendor")})",
                "Heap" to "${Formatting.bytes(usedHeap)} used of ${Formatting.bytes(runtime.maxMemory())}",
                "Threads" to Thread.activeCount().toString(),
                "Docker" to check {
                    val info = DeploymentService.dockerClient.infoCmd().exec()

                    "${info.serverVersion}, ${info.containersRunning} of ${info.containers} containers running, ${info.images} images"
                },
                "Redis" to check { RedisDatabaseManager.useThenClose { it.ping() } },
                "Postgres" to check { if (DatabaseManager.isHealthy()) "connected" else "not responding" },
                "Servers" to check { serverSummary() },
                "Templates" to RepositoryTemplateService.templates.size.toString(),
                "Admin token" to if (auth.adminToken != null) "set" else "not set, so admin routes are refused",
                "User tokens" to if (auth.userTokenSecret != null) "accepted" else "refused, because user-token-secret is not set",
                "Origins" to auth.allowedOrigins.joinToString().ifEmpty { "none" }
            )
        )
    }

    private fun serverSummary(): String
    {
        val servers = HostedServerService.list(Caller.Admin, null)

        if (servers.isEmpty())
        {
            return "none"
        }

        val byStatus = servers.groupingBy { it.status }.eachCount().entries
            .sortedByDescending { it.value }
            .joinToString { "${it.value} ${it.key}" }

        return "${servers.size} in total: $byStatus"
    }

    private fun configuration(out: ConsoleOutput)
    {
        val loaded = config()
        val rows = SkeletonConfiguration::class.java.methods
            .filter { it.isAnnotationPresent(EntryName::class.java) }
            .sortedBy { it.key() }
            .map { method ->
                val key = method.key()
                val value = method.invoke(loaded)?.toString().orEmpty()
                val hidden = secretSuffixes.any { key.endsWith(it) } && value.isNotEmpty() && value != "None"

                listOf(key, if (hidden) "hidden (${value.length} characters)" else value)
            }

        out.line("Loaded from ${SkeletonConfigurationService.configFile().path}")
        out.table(listOf("ENTRY", "VALUE"), rows, "The configuration has no entries.")
    }

    private fun logLevel(name: String?, level: String?, out: ConsoleOutput)
    {
        val context = CompletionSources.loggerContext()

        if (name == null)
        {
            val rows = context.loggerList
                .filter { it.level != null }
                .map { listOf(if (it.name == Logger.ROOT_LOGGER_NAME) "root" else it.name, it.level.toString().lowercase()) }

            out.table(listOf("LOGGER", "LEVEL"), rows, "No log levels are set.")
            return
        }

        val logger = context.getLogger(if (name.equals("root", ignoreCase = true)) Logger.ROOT_LOGGER_NAME else name)

        if (level == null)
        {
            val explicit = logger.level?.toString()?.lowercase()

            out.line("$name logs at ${explicit ?: "${logger.effectiveLevel.toString().lowercase()}, inherited from a parent"}.")
            return
        }

        val parsed = Level.toLevel(level.uppercase(), null)
            ?: throw CommandException("Levels are ${CompletionSources.levels.joinToString()}")

        logger.level = parsed
        out.line("$name now logs at ${parsed.toString().lowercase()}.")
    }

    private fun check(action: () -> String): String = try
    {
        action()
    } catch (exception: Exception)
    {
        "unavailable: ${exception.message ?: exception::class.simpleName}"
    }
}
