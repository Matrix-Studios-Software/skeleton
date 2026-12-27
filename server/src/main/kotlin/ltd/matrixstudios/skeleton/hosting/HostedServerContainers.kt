package ltd.matrixstudios.skeleton.hosting

import com.github.dockerjava.api.exception.NotFoundException
import com.github.dockerjava.api.exception.NotModifiedException
import com.github.dockerjava.api.model.Bind
import com.github.dockerjava.api.model.Container
import com.github.dockerjava.api.model.HostConfig
import com.github.dockerjava.api.model.RestartPolicy
import com.github.dockerjava.api.model.Volume
import ltd.matrixstudios.skeleton.config
import ltd.matrixstudios.skeleton.deployment.DeploymentService
import ltd.matrixstudios.skeleton.deployment.targets.DeploymentTemplate
import ltd.matrixstudios.skeleton.log
import java.io.File
import java.nio.file.Files

object HostedServerContainers
{
    const val SERVER_LABEL = "skeleton.server"
    const val MISSING_STATUS = "missing"

    private const val OWNER_LABEL = "skeleton.owner"
    private const val TEMPLATE_LABEL = "skeleton.template"
    private const val NAME_PREFIX = "mc-"
    private const val STOP_TIMEOUT_SECONDS = 60
    private const val PIDS_LIMIT = 1024L
    private const val MEBIBYTE = 1024L * 1024L
    private const val NANO_CPUS_PER_CORE = 1_000_000_000.0

    private val docker get() = DeploymentService.dockerClient

    fun containerName(slug: String) = "$NAME_PREFIX$slug"

    fun dataRoot() = File(config().getServerDataPath())

    fun dataDirectory(serverId: String) = File(dataRoot(), serverId)

    fun trashRoot() = File(dataRoot(), ".trash")

    fun trashEntries(): List<TrashEntry> = trashRoot().listFiles()
        ?.filter { it.isDirectory }
        ?.map { folder ->
            val separator = folder.name.lastIndexOf('-')
            val deletedAt = folder.name.substring(separator + 1).toLongOrNull()
            val serverId = if (deletedAt != null && separator > 0) folder.name.substring(0, separator) else folder.name

            TrashEntry(folder, serverId, deletedAt ?: folder.lastModified())
        }
        ?.sortedBy { it.deletedAt }
        .orEmpty()

    fun ensureNetwork()
    {
        val name = config().getServerNetwork()
        val exists = docker.listNetworksCmd().withNameFilter(name).exec().any { it.name == name }

        if (!exists)
        {
            docker.createNetworkCmd().withName(name).withDriver("bridge").exec()
            log("[Servers] Created the $name Docker network.")
        }
    }

    fun find(serverId: String): Container? = docker.listContainersCmd()
        .withShowAll(true)
        .withLabelFilter(mapOf(SERVER_LABEL to serverId))
        .exec()
        .firstOrNull()

    fun statusesByServerId(): Map<String, String> = docker.listContainersCmd()
        .withShowAll(true)
        .withLabelFilter(listOf(SERVER_LABEL))
        .exec()
        .mapNotNull { container ->
            container.labels?.get(SERVER_LABEL)?.let { it to (container.state ?: MISSING_STATUS) }
        }
        .toMap()

    fun create(server: HostedServer, template: DeploymentTemplate): String
    {
        val dataDirectory = dataDirectory(server.id).apply { mkdirs() }
        val memoryLimit = (server.memoryMb.toLong() + config().getServerMemoryOverheadMb()) * MEBIBYTE

        val hostConfig = HostConfig.newHostConfig()
            .withMemory(memoryLimit)
            .withMemorySwap(memoryLimit)
            .withNanoCPUs((server.cpuCores * NANO_CPUS_PER_CORE).toLong())
            .withPidsLimit(PIDS_LIMIT)
            .withBinds(Bind(dataDirectory.absolutePath, Volume("/data")))
            .withNetworkMode(config().getServerNetwork())
            .withRestartPolicy(RestartPolicy.unlessStoppedRestart())

        return docker.createContainerCmd(template.imageTag)
            .withName(containerName(server.slug))
            .withEnv(
                "MEMORY=${server.memoryMb}M",
                "SKELETON_SERVER_ID=${server.id}",
                "SKELETON_SERVER_ADDRESS=${server.slug}.${config().getServerDomain()}"
            )
            .withLabels(
                mapOf(
                    SERVER_LABEL to server.id,
                    OWNER_LABEL to server.ownerId,
                    TEMPLATE_LABEL to template.id
                )
            )
            .withHostConfig(hostConfig)
            .withStopTimeout(STOP_TIMEOUT_SECONDS)
            .exec()
            .id
    }

    fun start(container: String)
    {
        try
        {
            docker.startContainerCmd(container).exec()
        } catch (ignored: NotModifiedException)
        {
        }
    }

    fun unpause(container: String) = docker.unpauseContainerCmd(container).exec()

    fun stop(container: String)
    {
        try
        {
            docker.stopContainerCmd(container).withTimeout(STOP_TIMEOUT_SECONDS).exec()
        } catch (ignored: NotModifiedException)
        {
        } catch (ignored: NotFoundException)
        {
        }
    }

    fun restart(container: String) = docker.restartContainerCmd(container).withTimeout(STOP_TIMEOUT_SECONDS).exec()

    fun remove(container: String)
    {
        try
        {
            docker.removeContainerCmd(container).withForce(true).exec()
        } catch (ignored: NotFoundException)
        {
        }
    }

    fun moveDataToTrash(serverId: String)
    {
        val source = dataDirectory(serverId)

        if (!source.exists())
        {
            return
        }

        val trash = trashRoot().apply { mkdirs() }
        val target = File(trash, "$serverId-${System.currentTimeMillis()}")

        Files.move(source.toPath(), target.toPath())
    }

    fun deleteData(serverId: String)
    {
        dataDirectory(serverId).deleteRecursively()
    }
}

data class TrashEntry(val folder: File, val serverId: String, val deletedAt: Long)
