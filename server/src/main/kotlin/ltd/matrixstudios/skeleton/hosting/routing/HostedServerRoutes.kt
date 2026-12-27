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
import ltd.matrixstudios.skeleton.plugins.caller

object HostedServerRoutes
{
    fun Route.configureHostedServerRoutes()
    {
        get("/templates") {
            call.respond(HostedServerService.templates())
        }

        route("/servers") {
            get {
                val caller = call.caller()
                val ownerId = call.request.queryParameters["ownerId"]

                call.respond(blocking { HostedServerService.list(caller, ownerId) })
            }

            post {
                val caller = call.caller()
                val request = call.receive<CreateServerRequest>()

                call.respond(HttpStatusCode.Created, blocking { HostedServerService.create(caller, request) })
            }

            route("/{id}") {
                get {
                    val caller = call.caller()
                    val id = call.serverId()

                    call.respond(blocking { HostedServerService.get(caller, id) })
                }

                post("/start") {
                    val caller = call.caller()
                    val id = call.serverId()

                    call.respond(blocking { HostedServerService.start(caller, id) })
                }

                post("/stop") {
                    val caller = call.caller()
                    val id = call.serverId()

                    call.respond(blocking { HostedServerService.stop(caller, id) })
                }

                post("/restart") {
                    val caller = call.caller()
                    val id = call.serverId()

                    call.respond(blocking { HostedServerService.restart(caller, id) })
                }

                delete {
                    val caller = call.caller()
                    val id = call.serverId()

                    blocking { HostedServerService.delete(caller, id) }
                    call.respond(HttpStatusCode.NoContent)
                }
            }
        }
    }

    private fun ApplicationCall.serverId(): String = parameters["id"]
        ?: throw HostingException(HttpStatusCode.BadRequest, "Missing the server id")

    private suspend fun <T> blocking(action: () -> T): T = withContext(Dispatchers.IO) { action() }
}
