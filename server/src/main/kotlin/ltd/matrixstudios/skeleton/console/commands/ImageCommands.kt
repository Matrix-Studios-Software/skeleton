package ltd.matrixstudios.skeleton.console.commands

import com.github.dockerjava.api.model.Image
import ltd.matrixstudios.skeleton.GSON
import ltd.matrixstudios.skeleton.console.Argument
import ltd.matrixstudios.skeleton.console.ArgumentKind
import ltd.matrixstudios.skeleton.console.Command
import ltd.matrixstudios.skeleton.console.CommandException
import ltd.matrixstudios.skeleton.console.Formatting
import ltd.matrixstudios.skeleton.console.table
import ltd.matrixstudios.skeleton.deployment.image.DockerImageManager
import ltd.matrixstudios.skeleton.deployment.manage.DeploymentLogicService
import ltd.matrixstudios.skeleton.deployment.manage.DeploymentRequest
import java.util.concurrent.ThreadLocalRandom

object ImageCommands
{
    private const val DEFAULT_CONTAINER_PORT = 25565
    private const val RANDOM_PORT_START = 25565
    private const val RANDOM_PORT_END = 25699
    private const val MAXIMUM_REPLICAS = 20
    private const val MINIMUM_ID_PREFIX = 4

    val commands: List<Command> = listOf(
        Command(listOf("image", "list"), "List Docker images") {
            out.table(
                listOf("TAGS", "ID", "SIZE", "CREATED"),
                DockerImageManager.listImages().sortedByDescending { it.created ?: 0L }.map {
                    listOf(
                        it.repoTags.orEmpty().filter { tag -> tag != "<none>:<none>" }.joinToString().ifEmpty { "untagged" },
                        Formatting.shortId(it.id),
                        Formatting.bytes(it.size ?: 0L),
                        it.created?.let { seconds -> Formatting.timestamp(seconds * 1000) }.orEmpty()
                    )
                },
                "There are no images."
            )
        },
        Command(listOf("image", "info"), "Show an image's details by tag or id", listOf(Argument("image", ArgumentKind.IMAGE))) {
            out.line(GSON.toJson(image(text("image"))))
        },
        Command(
            listOf("image", "launch"),
            "Launch legacy replicas of a template. Use random for hostPort to pick one",
            listOf(
                Argument("template", ArgumentKind.TEMPLATE),
                Argument("hostPort"),
                Argument("containerPort", ArgumentKind.NUMBER, optional = true),
                Argument("hostIp", optional = true),
                Argument("replicas", ArgumentKind.NUMBER, optional = true)
            )
        ) {
            val target = CommandSupport.template(text("template"))
            val image = DockerImageManager.getImageDataFromTag(target.imageTag)
                ?: throw CommandException("${target.imageTag} is not built yet. Run template rebuild ${target.id}")
            val random = text("hostPort").equals("random", ignoreCase = true)
            val replicas = intOrNull("replicas") ?: 1

            if (replicas !in 1..MAXIMUM_REPLICAS)
            {
                throw CommandException("replicas must be between 1 and $MAXIMUM_REPLICAS")
            }

            val firstPort = if (random) randomPort() else CommandSupport.port(int("hostPort"), "hostPort")
            val request = DeploymentRequest(
                templateId = target.id,
                exposedPort = CommandSupport.port(intOrNull("containerPort") ?: DEFAULT_CONTAINER_PORT, "containerPort"),
                bindedPort = firstPort,
                hostName = textOrNull("hostIp") ?: "0.0.0.0"
            )

            repeat(replicas) { index ->
                if (index > 0)
                {
                    request.bindedPort = randomPort()
                }

                DeploymentLogicService.launchWithDeploymentRequest(image.id, request)
                out.line("Launched ${target.id} on ${request.hostName}:${request.bindedPort}.")
            }
        }
    )

    private fun randomPort(): Int = ThreadLocalRandom.current().nextInt(RANDOM_PORT_START, RANDOM_PORT_END)

    private fun image(reference: String): Image
    {
        val images = DockerImageManager.listImages()
        val wanted = reference.lowercase().removePrefix("sha256:")

        return images.firstOrNull { image -> image.repoTags.orEmpty().any { it.equals(reference, ignoreCase = true) } }
            ?: images.firstOrNull { image -> image.repoTags.orEmpty().any { it.equals("$reference:latest", ignoreCase = true) } }
            ?: images.filter { wanted.length >= MINIMUM_ID_PREFIX && it.id.removePrefix("sha256:").startsWith(wanted) }.singleOrNull()
            ?: throw CommandException("There is no image called $reference")
    }
}
