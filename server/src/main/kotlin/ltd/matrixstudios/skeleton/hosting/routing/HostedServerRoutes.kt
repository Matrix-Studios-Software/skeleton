package ltd.matrixstudios.skeleton.hosting.routing

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ltd.matrixstudios.skeleton.hosting.HostedServerService
import ltd.matrixstudios.skeleton.hosting.HostingException

object HostedServerRoutes
{
    fun Route.configureHostedServerRoutes()
    {
        get("/templates") {
            call.respond(HostedServerService.templates())
        }

        route("/servers") {
            get {
                val ownerId = call.request.queryParameters["ownerId"]

                call.respond(blocking { HostedServerService.list(ownerId) })
            }

            post {
                val request = call.receive<CreateServerRequest>()

                call.respond(HttpStatusCode.Created, blocking { HostedServerService.create(request) })
            }

            route("/{id}") {
                get {
                    val id = call.serverId()

                    call.respond(blocking { HostedServerService.get(id) })
                }

                post("/start") {
                    val id = call.serverId()

                    call.respond(blocking { HostedServerService.start(id) })
                }

                post("/stop") {
                    val id = call.serverId()

                    call.respond(blocking { HostedServerService.stop(id) })
                }

                post("/restart") {
                    val id = call.serverId()

                    call.respond(blocking { HostedServerService.restart(id) })
                }

                delete {
                    val id = call.serverId()

                    blocking { HostedServerService.delete(id) }
                    call.respond(HttpStatusCode.NoContent)
                }
            }
        }
    }

    private fun ApplicationCall.serverId(): String = parameters["id"]
        ?: throw HostingException(HttpStatusCode.BadRequest, "Missing the server id")

    private suspend fun <T> blocking(action: () -> T): T = withContext(Dispatchers.IO) { action() }
}
