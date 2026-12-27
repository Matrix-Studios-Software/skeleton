package ltd.matrixstudios.skeleton

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import io.ktor.server.application.*
import ltd.matrixstudios.skeleton.auth.AuthSettings
import ltd.matrixstudios.skeleton.auth.BearerAuthenticator
import ltd.matrixstudios.skeleton.automation.routine.AutomaticScaleRoutine
import ltd.matrixstudios.skeleton.configuration.SkeletonConfigurationService
import ltd.matrixstudios.skeleton.console.SkeletonConsole
import ltd.matrixstudios.skeleton.database.DatabaseManager
import ltd.matrixstudios.skeleton.core.HttpPassthroughManagement.configureHTTP
import ltd.matrixstudios.skeleton.deployment.repository.RepositoryTemplateService
import ltd.matrixstudios.skeleton.health.ContainerHealthRoutine
import ltd.matrixstudios.skeleton.hosting.HostedServerService
import ltd.matrixstudios.skeleton.hosting.routine.HostedServerReconcileRoutine
import ltd.matrixstudios.skeleton.plugins.configureErrorHandling
import ltd.matrixstudios.skeleton.plugins.configureMonitoring
import ltd.matrixstudios.skeleton.plugins.configureSecurity
import ltd.matrixstudios.skeleton.plugins.configureSerialization
import ltd.matrixstudios.skeleton.redis.RedisDatabaseManager
import ltd.matrixstudios.skeleton.route.SkeletonRoutingManager.configureRouting

val GSON: Gson = GsonBuilder()
    .setPrettyPrinting()
    .serializeNulls()
    .create()

fun Application.module()
{
    SkeletonConfigurationService.load()

    val authSettings = AuthSettings.fromConfig()

    configureSerialization()
    configureErrorHandling()
    configureMonitoring()
    configureHTTP(authSettings.allowedOrigins)
    configureSecurity(BearerAuthenticator(authSettings))
    configureRouting()

    RedisDatabaseManager.load(
        config().getRedisHost(),
        config().getRedisPort(),
        config().getRedisPassword().takeUnless { it.isBlank() || it == "None" }
    )
    DatabaseManager.connect()
    RepositoryTemplateService.loadFiles()
    HostedServerService.prepare()

    ContainerHealthRoutine.start()
    HostedServerReconcileRoutine.start()
    AutomaticScaleRoutine.startScaling()

    SkeletonConsole.start()
}

fun config() = SkeletonConfigurationService.config

fun String.formatId(): String = "sha256:$this"

fun log(message: String)
{
    SkeletonConsole.printAbove("[Skeleton] $message")
}
