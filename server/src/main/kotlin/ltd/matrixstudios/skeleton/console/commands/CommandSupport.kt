package ltd.matrixstudios.skeleton.console.commands

import com.github.dockerjava.api.model.Container
import ltd.matrixstudios.skeleton.console.CommandException
import ltd.matrixstudios.skeleton.console.ConsoleOutput
import ltd.matrixstudios.skeleton.console.Formatting
import ltd.matrixstudios.skeleton.console.fields
import ltd.matrixstudios.skeleton.deployment.container.ContainerTools
import ltd.matrixstudios.skeleton.deployment.container.ExecResult
import ltd.matrixstudios.skeleton.deployment.repository.RepositoryTemplateService
import ltd.matrixstudios.skeleton.deployment.targets.DeploymentTemplate
import ltd.matrixstudios.skeleton.hosting.HostedServer
import ltd.matrixstudios.skeleton.hosting.HostedServerContainers
import ltd.matrixstudios.skeleton.hosting.HostedServerRepository
import ltd.matrixstudios.skeleton.hosting.SlugPolicy

object CommandSupport
{
    const val DEFAULT_LOG_LINES = 50
    const val MAXIMUM_LOG_LINES = 5000
    const val FOLLOW_TAIL_LINES = 20
    const val EXEC_TIMEOUT_SECONDS = 120L

    fun server(reference: String): HostedServer = HostedServerRepository.findById(reference)
        ?: HostedServerRepository.findBySlug(SlugPolicy.normalize(reference))
        ?: throw CommandException("There is no hosted server called $reference")

    fun containerOf(server: HostedServer): Container = HostedServerContainers.find(server.id)
        ?: throw CommandException("${server.slug} has no container right now. Start it with server start ${server.slug}")

    fun template(reference: String): DeploymentTemplate = RepositoryTemplateService.templates[reference]
        ?: RepositoryTemplateService.templates.values.firstOrNull { it.id.equals(reference, ignoreCase = true) }
        ?: throw CommandException("There is no template called $reference. Run template list to see them")

    fun container(reference: String): Container = ContainerTools.resolve(reference)
        ?: throw CommandException("There is no container called $reference")

    fun logLines(requested: Int?): Int
    {
        val lines = requested ?: DEFAULT_LOG_LINES

        if (lines !in 1..MAXIMUM_LOG_LINES)
        {
            throw CommandException("lines must be between 1 and $MAXIMUM_LOG_LINES")
        }

        return lines
    }

    fun port(value: Int, name: String): Int
    {
        if (value !in 1..65535)
        {
            throw CommandException("$name must be between 1 and 65535")
        }

        return value
    }

    fun follow(containerId: String, out: ConsoleOutput)
    {
        val stream = ContainerTools.follow(containerId, FOLLOW_TAIL_LINES) { out.printAbove(it) }

        try
        {
            out.prompt("Following the log. Press Enter to stop. ")
        } finally
        {
            stream.close()
        }
    }

    fun printExec(result: ExecResult, out: ConsoleOutput)
    {
        result.output.forEach { out.line(it) }

        when (result.exitCode)
        {
            null -> out.error("Still running after $EXEC_TIMEOUT_SECONDS seconds, so the output stops here.")
            0L -> Unit
            else -> out.error("Exited with code ${result.exitCode}.")
        }
    }

    fun printStats(containerId: String, label: String, out: ConsoleOutput)
    {
        val stats = ContainerTools.stats(containerId) ?: throw CommandException("$label is not running")
        val memoryShare = if (stats.memoryLimit > 0) " (${Formatting.percent(stats.memoryUsage * 100.0 / stats.memoryLimit)})" else ""

        out.fields(
            listOf(
                "CPU" to Formatting.percent(stats.cpuPercent),
                "Memory" to "${Formatting.bytes(stats.memoryUsage)} of ${Formatting.bytes(stats.memoryLimit)}$memoryShare",
                "Network" to "${Formatting.bytes(stats.networkReceived)} received, ${Formatting.bytes(stats.networkSent)} sent",
                "Processes" to stats.processes.toString()
            )
        )
    }
}
