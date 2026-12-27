package ltd.matrixstudios.skeleton.hosting

import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

object HostedServerRepository
{
    fun insert(server: HostedServer)
    {
        transaction {
            HostedServerTable.insert {
                it[id] = server.id
                it[ownerId] = server.ownerId
                it[slug] = server.slug
                it[templateId] = server.templateId
                it[memoryMb] = server.memoryMb
                it[cpuCores] = server.cpuCores
                it[desiredState] = server.desiredState
                it[createdAt] = server.createdAt
            }
        }
    }

    fun findById(id: String): HostedServer? = transaction {
        HostedServerTable.selectAll()
            .where { HostedServerTable.id eq id }
            .singleOrNull()
            ?.toHostedServer()
    }

    fun findBySlug(slug: String): HostedServer? = transaction {
        HostedServerTable.selectAll()
            .where { HostedServerTable.slug eq slug }
            .singleOrNull()
            ?.toHostedServer()
    }

    fun findByOwner(ownerId: String): List<HostedServer> = transaction {
        HostedServerTable.selectAll()
            .where { HostedServerTable.ownerId eq ownerId }
            .orderBy(HostedServerTable.createdAt)
            .map { it.toHostedServer() }
    }

    fun findAll(): List<HostedServer> = transaction {
        HostedServerTable.selectAll()
            .orderBy(HostedServerTable.createdAt)
            .map { it.toHostedServer() }
    }

    fun updateDesiredState(id: String, state: HostedServerState)
    {
        transaction {
            HostedServerTable.update({ HostedServerTable.id eq id }) {
                it[desiredState] = state
            }
        }
    }

    fun updateResources(id: String, memory: Int, cpu: Double)
    {
        transaction {
            HostedServerTable.update({ HostedServerTable.id eq id }) {
                it[memoryMb] = memory
                it[cpuCores] = cpu
            }
        }
    }

    fun updateOwner(id: String, owner: String)
    {
        transaction {
            HostedServerTable.update({ HostedServerTable.id eq id }) {
                it[ownerId] = owner
            }
        }
    }

    fun delete(id: String)
    {
        transaction {
            HostedServerTable.deleteWhere { HostedServerTable.id eq id }
        }
    }

    private fun ResultRow.toHostedServer() = HostedServer(
        id = this[HostedServerTable.id],
        ownerId = this[HostedServerTable.ownerId],
        slug = this[HostedServerTable.slug],
        templateId = this[HostedServerTable.templateId],
        memoryMb = this[HostedServerTable.memoryMb],
        cpuCores = this[HostedServerTable.cpuCores],
        desiredState = this[HostedServerTable.desiredState],
        createdAt = this[HostedServerTable.createdAt]
    )
}
