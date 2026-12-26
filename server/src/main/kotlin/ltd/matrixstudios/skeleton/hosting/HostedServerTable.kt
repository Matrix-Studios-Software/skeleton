package ltd.matrixstudios.skeleton.hosting

import org.jetbrains.exposed.v1.core.Table

object HostedServerTable : Table("hosted_servers")
{
    val id = varchar("id", 36)
    val ownerId = varchar("owner_id", 128).index()
    val slug = varchar("slug", 32).uniqueIndex()
    val templateId = varchar("template_id", 64)
    val memoryMb = integer("memory_mb")
    val cpuCores = double("cpu_cores")
    val desiredState = enumerationByName("desired_state", 16, HostedServerState::class)
    val createdAt = long("created_at")

    override val primaryKey = PrimaryKey(id)
}
