package ltd.matrixstudios.skeleton.console

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.LoggerContext
import ltd.matrixstudios.skeleton.deployment.container.ContainerTools
import ltd.matrixstudios.skeleton.deployment.image.DockerImageManager
import ltd.matrixstudios.skeleton.deployment.repository.RepositoryTemplateService
import ltd.matrixstudios.skeleton.hosting.HostedServerRepository
import org.jline.reader.Candidate
import org.jline.reader.Completer
import org.jline.reader.LineReader
import org.jline.reader.ParsedLine
import org.slf4j.LoggerFactory

class ConsoleCompleter(
    private val registry: CommandRegistry,
    private val source: (ArgumentKind) -> List<String> = CompletionSources::forKind
) : Completer
{
    override fun complete(reader: LineReader, line: ParsedLine, candidates: MutableList<Candidate>)
    {
        val previous = line.words().take(line.wordIndex()).filter { it.isNotBlank() }

        registry.completions(previous, source).forEach { candidates.add(Candidate(it)) }
    }
}

object CompletionSources
{
    val levels = listOf("trace", "debug", "info", "warn", "error", "off")

    fun forKind(kind: ArgumentKind): List<String> = try
    {
        when (kind)
        {
            ArgumentKind.SERVER -> HostedServerRepository.findAll().map { it.slug }
            ArgumentKind.TEMPLATE -> RepositoryTemplateService.templates.keys.sorted()
            ArgumentKind.CONTAINER -> ContainerTools.list(includeStopped = true).map { ContainerTools.displayName(it) }
            ArgumentKind.IMAGE -> DockerImageManager.listImages().flatMap { it.repoTags.orEmpty().toList() }.filter { it != "<none>:<none>" }
            ArgumentKind.LOGGER -> listOf("root") + loggerContext().loggerList.map { it.name }.filter { it != Logger.ROOT_LOGGER_NAME }
            ArgumentKind.LEVEL -> levels
            ArgumentKind.TEXT, ArgumentKind.NUMBER, ArgumentKind.GROUP -> emptyList()
        }
    } catch (exception: Exception)
    {
        emptyList()
    }

    fun loggerContext(): LoggerContext = LoggerFactory.getILoggerFactory() as LoggerContext
}
