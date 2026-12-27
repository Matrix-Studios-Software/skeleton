package ltd.matrixstudios.skeleton.hosting

import io.ktor.http.*
import ltd.matrixstudios.skeleton.auth.Caller
import ltd.matrixstudios.skeleton.config
import ltd.matrixstudios.skeleton.deployment.repository.RepositoryTemplateService
import ltd.matrixstudios.skeleton.deployment.targets.DeploymentTemplate
import ltd.matrixstudios.skeleton.hosting.routing.CreateServerRequest
import ltd.matrixstudios.skeleton.hosting.routing.HostedServerView
import ltd.matrixstudios.skeleton.hosting.routing.TemplateView
import ltd.matrixstudios.skeleton.log
import org.jetbrains.exposed.v1.exceptions.ExposedSQLException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

object HostedServerService
{
    private const val MINIMUM_MEMORY_MB = 256
    private const val MINIMUM_CPU_CORES = 0.1
    private const val MAXIMUM_OWNER_ID_LENGTH = 128

    private val locks = ConcurrentHashMap<String, ReentrantLock>()

    fun prepare()
    {
        HostedServerContainers.dataRoot().mkdirs()
        HostedServerContainers.ensureNetwork()
    }

    fun templates(): List<TemplateView> = RepositoryTemplateService.templates.values
        .sortedBy { it.id }
        .map { TemplateView(it.id, it.name) }

    fun list(caller: Caller, ownerId: String?): List<HostedServerView>
    {
        val owner = when (caller)
        {
            Caller.Admin -> ownerId
            is Caller.User ->
            {
                if (ownerId != null && ownerId != caller.id)
                {
                    throw HostingException(HttpStatusCode.Forbidden, "You can only list your own servers")
                }

                caller.id
            }
        }

        val servers = if (owner == null) HostedServerRepository.findAll() else HostedServerRepository.findByOwner(owner)
        val statuses = HostedServerContainers.statusesByServerId()

        return servers.map { it.toView(statuses[it.id] ?: HostedServerContainers.MISSING_STATUS) }
    }

    fun get(caller: Caller, id: String): HostedServerView = findAccessibleOrThrow(caller, id).let { it.toView(statusOf(it)) }

    fun create(caller: Caller, request: CreateServerRequest): HostedServerView
    {
        val slug = SlugPolicy.normalize(request.slug)
        val ownerId = ownerFor(caller, request.ownerId)

        SlugPolicy.problemWith(slug)?.let { throw HostingException(HttpStatusCode.BadRequest, it) }

        validateOwner(ownerId)
        validateResources(request.memoryMb, request.cpuCores)

        val template = RepositoryTemplateService.templates[request.templateId]
            ?: throw HostingException(HttpStatusCode.UnprocessableEntity, "The template ${request.templateId} does not exist")

        val server = HostedServer(
            id = UUID.randomUUID().toString(),
            ownerId = ownerId,
            slug = slug,
            templateId = template.id,
            memoryMb = request.memoryMb,
            cpuCores = request.cpuCores,
            desiredState = HostedServerState.RUNNING,
            createdAt = System.currentTimeMillis()
        )

        return withLock(server.id) {
            try
            {
                insertOrThrowConflict(server)
            } catch (exception: Exception)
            {
                locks.remove(server.id)
                throw exception
            }

            var containerId: String? = null

            try
            {
                containerId = HostedServerContainers.create(server, template)
                HostedServerContainers.start(containerId)
            } catch (exception: Exception)
            {
                containerId?.let { HostedServerContainers.remove(it) }
                HostedServerRepository.delete(server.id)
                HostedServerContainers.deleteData(server.id)
                locks.remove(server.id)

                log("[Servers] Could not create ${server.slug}: ${exception.message}")
                throw HostingException(HttpStatusCode.InternalServerError, "Could not create the server, try again shortly")
            }

            log("[Servers] Created ${server.slug} (${server.id}) for ${server.ownerId}.")
            server.toView(statusOf(server))
        }
    }

    fun start(caller: Caller, id: String): HostedServerView = findAccessibleOrThrow(caller, id).let { startUnchecked(id) }

    private fun startUnchecked(id: String): HostedServerView = withLock(id) {
        val server = findOrThrow(id).copy(desiredState = HostedServerState.RUNNING)

        HostedServerRepository.updateDesiredState(id, HostedServerState.RUNNING)

        val container = HostedServerContainers.find(id)

        when (container?.state)
        {
            null -> HostedServerContainers.start(HostedServerContainers.create(server, templateFor(server)))
            "paused" -> HostedServerContainers.unpause(container.id)
            else -> HostedServerContainers.start(container.id)
        }

        server.toView(statusOf(server))
    }

    fun stop(caller: Caller, id: String): HostedServerView = findAccessibleOrThrow(caller, id).let { stopUnchecked(id) }

    private fun stopUnchecked(id: String): HostedServerView = withLock(id) {
        val server = findOrThrow(id).copy(desiredState = HostedServerState.STOPPED)

        HostedServerRepository.updateDesiredState(id, HostedServerState.STOPPED)
        HostedServerContainers.find(id)?.let { HostedServerContainers.stop(it.id) }

        server.toView(statusOf(server))
    }

    fun restart(caller: Caller, id: String): HostedServerView = findAccessibleOrThrow(caller, id).let { restartUnchecked(id) }

    private fun restartUnchecked(id: String): HostedServerView = withLock(id) {
        val server = findOrThrow(id).copy(desiredState = HostedServerState.RUNNING)

        HostedServerRepository.updateDesiredState(id, HostedServerState.RUNNING)

        val container = HostedServerContainers.find(id)

        if (container == null)
        {
            HostedServerContainers.start(HostedServerContainers.create(server, templateFor(server)))
        } else
        {
            HostedServerContainers.restart(container.id)
        }

        server.toView(statusOf(server))
    }

    fun resize(caller: Caller, id: String, memoryMb: Int, cpuCores: Double): HostedServerView
    {
        findAccessibleOrThrow(caller, id)
        validateResources(memoryMb, cpuCores)

        return withLock(id) {
            HostedServerRepository.updateResources(id, memoryMb, cpuCores)
            recreateContainer(findOrThrow(id))
        }
    }

    fun recreate(caller: Caller, id: String): HostedServerView
    {
        findAccessibleOrThrow(caller, id)

        return withLock(id) { recreateContainer(findOrThrow(id)) }
    }

    fun transfer(caller: Caller, id: String, ownerId: String): HostedServerView
    {
        if (caller !is Caller.Admin)
        {
            throw HostingException(HttpStatusCode.Forbidden, "Only the admin token can transfer servers")
        }

        val owner = ownerId.trim()

        validateOwner(owner)
        findOrThrow(id)

        return withLock(id) {
            HostedServerRepository.updateOwner(id, owner)

            val server = findOrThrow(id)

            log("[Servers] Transferred ${server.slug} to $owner.")
            server.toView(statusOf(server))
        }
    }

    fun delete(caller: Caller, id: String)
    {
        findAccessibleOrThrow(caller, id)

        withLock(id) {
            val server = findOrThrow(id)

            HostedServerContainers.find(id)?.let {
                HostedServerContainers.stop(it.id)
                HostedServerContainers.remove(it.id)
            }

            HostedServerContainers.moveDataToTrash(id)
            HostedServerRepository.delete(id)

            log("[Servers] Deleted ${server.slug} (${server.id}).")
        }

        locks.remove(id)
    }

    fun reconcileAll()
    {
        for (server in HostedServerRepository.findAll())
        {
            val lock = lockFor(server.id)

            if (!lock.tryLock())
            {
                continue
            }

            try
            {
                HostedServerRepository.findById(server.id)?.let { reconcile(it) }
            } catch (exception: Exception)
            {
                log("[Servers] Could not reconcile ${server.slug}: ${exception.message}")
            } finally
            {
                lock.unlock()
            }
        }
    }

    private fun reconcile(server: HostedServer)
    {
        val container = HostedServerContainers.find(server.id)

        when (server.desiredState)
        {
            HostedServerState.RUNNING -> when (container?.state)
            {
                null ->
                {
                    HostedServerContainers.start(HostedServerContainers.create(server, templateFor(server)))
                    log("[Servers] Recreated the missing container for ${server.slug}.")
                }

                "created", "exited" ->
                {
                    HostedServerContainers.start(container.id)
                    log("[Servers] Started ${server.slug} because it should be running.")
                }
            }

            HostedServerState.STOPPED -> if (container?.state == "running")
            {
                HostedServerContainers.stop(container.id)
                log("[Servers] Stopped ${server.slug} because it should be stopped.")
            }
        }
    }

    private fun insertOrThrowConflict(server: HostedServer)
    {
        if (HostedServerRepository.findBySlug(server.slug) != null)
        {
            throw HostingException(HttpStatusCode.Conflict, "The address ${server.slug} is already taken")
        }

        try
        {
            HostedServerRepository.insert(server)
        } catch (exception: ExposedSQLException)
        {
            if (HostedServerRepository.findBySlug(server.slug) != null)
            {
                throw HostingException(HttpStatusCode.Conflict, "The address ${server.slug} is already taken")
            }

            throw exception
        }
    }

    private fun recreateContainer(server: HostedServer): HostedServerView
    {
        HostedServerContainers.find(server.id)?.let {
            HostedServerContainers.stop(it.id)
            HostedServerContainers.remove(it.id)
        }

        if (server.desiredState == HostedServerState.RUNNING)
        {
            HostedServerContainers.start(HostedServerContainers.create(server, templateFor(server)))
        }

        log("[Servers] Recreated the container for ${server.slug}.")

        return server.toView(statusOf(server))
    }

    private fun validateOwner(ownerId: String)
    {
        if (ownerId.isEmpty() || ownerId.length > MAXIMUM_OWNER_ID_LENGTH)
        {
            throw HostingException(HttpStatusCode.BadRequest, "ownerId must be between 1 and $MAXIMUM_OWNER_ID_LENGTH characters")
        }
    }

    private fun validateResources(memoryMb: Int, cpuCores: Double)
    {
        val maximumMemory = config().getServerMaxMemoryMb()
        val maximumCpu = config().getServerMaxCpuCores()

        if (memoryMb !in MINIMUM_MEMORY_MB..maximumMemory)
        {
            throw HostingException(HttpStatusCode.BadRequest, "memoryMb must be between $MINIMUM_MEMORY_MB and $maximumMemory")
        }

        if (cpuCores.isNaN() || cpuCores < MINIMUM_CPU_CORES || cpuCores > maximumCpu)
        {
            throw HostingException(HttpStatusCode.BadRequest, "cpuCores must be between $MINIMUM_CPU_CORES and $maximumCpu")
        }
    }

    private fun templateFor(server: HostedServer): DeploymentTemplate = RepositoryTemplateService.templates[server.templateId]
        ?: throw HostingException(HttpStatusCode.InternalServerError, "The template ${server.templateId} is no longer installed")

    private fun findOrThrow(id: String): HostedServer = HostedServerRepository.findById(id)
        ?: throw HostingException(HttpStatusCode.NotFound, "The server $id does not exist")

    private fun findAccessibleOrThrow(caller: Caller, id: String): HostedServer
    {
        val server = findOrThrow(id)

        if (caller is Caller.User && server.ownerId != caller.id)
        {
            throw HostingException(HttpStatusCode.NotFound, "The server $id does not exist")
        }

        return server
    }

    private fun ownerFor(caller: Caller, requested: String?): String = when (caller)
    {
        Caller.Admin -> requested?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw HostingException(HttpStatusCode.BadRequest, "ownerId is required when using the admin token")

        is Caller.User ->
        {
            if (requested != null && requested != caller.id)
            {
                throw HostingException(HttpStatusCode.Forbidden, "You can only create servers for yourself")
            }

            caller.id
        }
    }

    private fun statusOf(server: HostedServer): String =
        HostedServerContainers.find(server.id)?.state ?: HostedServerContainers.MISSING_STATUS

    private fun lockFor(id: String): ReentrantLock = locks.computeIfAbsent(id) { ReentrantLock() }

    private fun <T> withLock(id: String, action: () -> T): T = lockFor(id).withLock(action)

    private fun HostedServer.toView(status: String) = HostedServerView(
        id = id,
        ownerId = ownerId,
        slug = slug,
        address = "$slug.${config().getServerDomain()}",
        templateId = templateId,
        memoryMb = memoryMb,
        cpuCores = cpuCores,
        desiredState = desiredState,
        status = status,
        createdAt = createdAt
    )
}
