package ltd.matrixstudios.skeleton.console.commands

import ltd.matrixstudios.skeleton.console.Argument
import ltd.matrixstudios.skeleton.console.ArgumentKind
import ltd.matrixstudios.skeleton.console.Command
import ltd.matrixstudios.skeleton.console.Formatting
import ltd.matrixstudios.skeleton.console.fields
import ltd.matrixstudios.skeleton.console.table
import ltd.matrixstudios.skeleton.deployment.image.DockerImageManager
import ltd.matrixstudios.skeleton.deployment.repository.RepositoryTemplateService
import ltd.matrixstudios.skeleton.hosting.HostedServerRepository

object TemplateCommands
{
    private val template = Argument("template", ArgumentKind.TEMPLATE)

    val commands: List<Command> = listOf(
        Command(listOf("template", "list"), "List templates, whether their image is built, and how many servers use them") {
            val images = DockerImageManager.listImages()
            val servers = HostedServerRepository.findAll().groupingBy { it.templateId }.eachCount()

            out.table(
                listOf("ID", "NAME", "IMAGE", "BUILT", "SERVERS"),
                RepositoryTemplateService.templates.values.sortedBy { it.id }.map { template ->
                    val image = images.firstOrNull { it.repoTags.orEmpty().contains(template.imageTag) }

                    listOf(
                        template.id,
                        template.name,
                        template.imageTag,
                        image?.let { "yes, ${Formatting.bytes(it.size ?: 0L)}" } ?: "no",
                        (servers[template.id] ?: 0).toString()
                    )
                },
                "No templates are loaded. Add one to the targets folder, then run template reload."
            )
        },
        Command(listOf("template", "info"), "Show a template's image, folder and replication settings", listOf(template)) {
            val target = CommandSupport.template(text("template"))
            val image = DockerImageManager.getImageDataFromTag(target.imageTag)
            val replication = target.replicationProperties

            out.line(target.name)
            out.fields(
                listOf(
                    "Id" to target.id,
                    "Image" to target.imageTag,
                    "Image id" to (image?.id?.let { Formatting.shortId(it) } ?: "not built"),
                    "Image size" to (image?.size?.let { Formatting.bytes(it) } ?: "not built"),
                    "Built" to (image?.created?.let { Formatting.timestamp(it * 1000) } ?: "not built"),
                    "Folder" to target.directory.orEmpty(),
                    "Space" to "${target.space} MB",
                    "Replication" to (replication?.let { "${it.minimumReplications} to ${it.maximumReplications}, ${it.replicationRate} at a time" } ?: "none"),
                    "Hosted servers" to HostedServerRepository.findAll().count { it.templateId == target.id }.toString()
                )
            )
        },
        Command(listOf("template", "rebuild"), "Rebuild a template's image from its Dockerfile", listOf(template)) {
            val target = CommandSupport.template(text("template"))
            val dockerfile = target.getDockerfile()

            out.line("Building ${target.imageTag} from ${dockerfile.path}. This can take a while.")

            val imageId = DockerImageManager.createImage(dockerfile)

            DockerImageManager.applyImageTag(imageId, target.id, "1.0")
            out.line("Built ${target.imageTag} (${Formatting.shortId(imageId)}). Existing servers keep their old image until server recreate.")
        },
        Command(listOf("template", "reload"), "Load new templates from the targets folder and build their images") {
            val before = RepositoryTemplateService.templates.keys.toSet()

            RepositoryTemplateService.loadFiles()

            val added = RepositoryTemplateService.templates.keys - before
            val total = RepositoryTemplateService.templates.size

            out.line(if (added.isEmpty()) "No new templates. $total are loaded." else "Loaded ${added.sorted().joinToString()}. $total templates are loaded.")
        }
    )
}
