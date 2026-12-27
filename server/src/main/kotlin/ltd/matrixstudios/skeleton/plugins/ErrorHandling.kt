package ltd.matrixstudios.skeleton.plugins

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import ltd.matrixstudios.skeleton.hosting.HostingException
import ltd.matrixstudios.skeleton.hosting.routing.ErrorResponse

fun Application.configureErrorHandling()
{
    install(StatusPages) {
        exception<HostingException> { call, cause ->
            call.respond(cause.status, ErrorResponse(cause.message ?: cause.status.description))
        }

        exception<BadRequestException> { call, cause ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse(cause.message ?: "The request was not valid"))
        }

        exception<ContentTransformationException> { call, _ ->
            call.respond(HttpStatusCode.UnsupportedMediaType, ErrorResponse("Send the request body as application/json"))
        }

        status(HttpStatusCode.Unauthorized) { call, status ->
            call.respond(status, ErrorResponse("Send a valid bearer token in the Authorization header"))
        }

        status(HttpStatusCode.UnsupportedMediaType) { call, status ->
            call.respond(status, ErrorResponse("Send the request body as application/json"))
        }

        exception<Throwable> { call, cause ->
            call.application.environment.log.error("Unhandled error on ${call.request.local.uri}", cause)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Internal server error"))
        }
    }
}
