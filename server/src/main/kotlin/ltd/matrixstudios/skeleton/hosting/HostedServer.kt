package ltd.matrixstudios.skeleton.hosting

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class HostedServer(
    val id: String,
    val ownerId: String,
    val slug: String,
    val templateId: String,
    val memoryMb: Int,
    val cpuCores: Double,
    val desiredState: HostedServerState,
    val createdAt: Long
)

@Serializable
enum class HostedServerState
{
    @SerialName("running")
    RUNNING,

    @SerialName("stopped")
    STOPPED
}
