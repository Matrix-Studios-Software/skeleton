package ltd.matrixstudios.skeleton.hosting

import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update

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
