package ltd.matrixstudios.skeleton.core

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.defaultheaders.*
import ltd.matrixstudios.skeleton.auth.AllowedOrigin

object HttpPassthroughManagement
{
    fun Application.configureHTTP(allowedOrigins: List<AllowedOrigin>)
    {
        install(DefaultHeaders) {
            header("X-Engine", "Skeleton")
        }
        install(CORS) {
            allowedOrigins.forEach { allowHost(it.host, schemes = listOf(it.scheme)) }
            allowMethod(HttpMethod.Delete)
            allowHeader(HttpHeaders.Authorization)
            allowHeader(HttpHeaders.ContentType)
        }
    }
}
