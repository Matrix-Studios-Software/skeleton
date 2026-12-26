package ltd.matrixstudios.skeleton.route

import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.routing.*
import ltd.matrixstudios.skeleton.deployment.container.routing.ContainerSpecificRoutes.configureContainerRoutes
import ltd.matrixstudios.skeleton.deployment.image.routing.ImageSpecificRoutes.configureImageRoutes
import ltd.matrixstudios.skeleton.hosting.routing.HostedServerRoutes.configureHostedServerRoutes
import ltd.matrixstudios.skeleton.plugins.SKELETON_AUTH
import ltd.matrixstudios.skeleton.plugins.adminOnly
import ltd.matrixstudios.skeleton.redis.routing.RedisSpecificRoutes.configureRedisRoutes

object SkeletonRoutingManager
{
    fun Application.configureRouting() {
        routing {
            route("/v1") {
                authenticate(SKELETON_AUTH) {
                    adminOnly {
                        configureImageRoutes()
                        configureContainerRoutes()
                        configureRedisRoutes()
                    }

                    configureHostedServerRoutes()
                }
            }
        }
    }
}