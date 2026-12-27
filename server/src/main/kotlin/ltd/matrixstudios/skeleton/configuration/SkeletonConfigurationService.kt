package ltd.matrixstudios.skeleton.configuration

import ltd.matrixstudios.amber.AmberConfigurationService
import ltd.matrixstudios.amber.configurations.annotate.EntryName
import ltd.matrixstudios.amber.configurations.extension.default
import ltd.matrixstudios.amber.configurations.extension.key
import ltd.matrixstudios.skeleton.SkeletonServer
import ltd.matrixstudios.skeleton.log
import org.simpleyaml.configuration.file.YamlFile
import java.io.File

object SkeletonConfigurationService
{
    private const val FILE_NAME = "skeleton-configuration.yaml"

    lateinit var config: SkeletonConfiguration

    fun load()
    {
        val parentPath = codeLocation().path

        println("Loading configuration file into path: $parentPath")

        AmberConfigurationService.make(
            parentPath,
            "ltd.matrixstudios.skeleton",
            true
        )

        addMissingEntries(File(parentPath, FILE_NAME))

        config = AmberConfigurationService.from(SkeletonConfiguration::class.java, FILE_NAME)
    }

    private fun addMissingEntries(file: File)
    {
        if (!file.exists())
        {
            return
        }

        val yaml = YamlFile(file).apply { load() }
        val missing = SkeletonConfiguration::class.java.methods
            .filter { it.isAnnotationPresent(EntryName::class.java) && !yaml.contains(it.key()) }

        if (missing.isEmpty())
        {
            return
        }

        missing.forEach { yaml.set(it.key(), it.default()) }
        yaml.save()

        log("[Configuration] Added missing entries to $FILE_NAME: ${missing.joinToString { it.key() }}")
    }

    fun getParentFolder(): File
    {
        val path = config.getTemplatePath()

        return if (path == "JAR_PATH")
        {
            codeLocation()
        } else
        {
            File(path)
        }
    }

    fun configFolder(): File = codeLocation()

    fun configFile(): File = File(codeLocation(), FILE_NAME)

    private fun codeLocation(): File = File(SkeletonServer::class.java.protectionDomain.codeSource.location.toURI()).parentFile
}
