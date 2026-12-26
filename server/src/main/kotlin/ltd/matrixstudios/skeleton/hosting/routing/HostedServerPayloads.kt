package ltd.matrixstudios.skeleton.hosting.routing

import kotlinx.serialization.Serializable
import ltd.matrixstudios.skeleton.hosting.HostedServerState

@Serializable
data class CreateServerRequest(
    val ownerId: String? = null,
    val slug: String,
    val templateId: String,
    val memoryMb: Int,
    val cpuCores: Double = 1.0
)

@Serializable
data class HostedServerView(
    val id: String,
    val ownerId: String,
    val slug: String,
    val address: String,
    val templateId: String,
    val memoryMb: Int,
    val cpuCores: Double,
    val desiredState: HostedServerState,
    val status: String,
    val createdAt: Long
)

@Serializable
data class TemplateView(
    val id: String,
    val name: String
)

@Serializable
data class ErrorResponse(
    val error: String
)
