package ltd.matrixstudios.skeleton.plugins

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.routing.*
import ltd.matrixstudios.skeleton.auth.BearerAuthenticator
import ltd.matrixstudios.skeleton.auth.Caller
import ltd.matrixstudios.skeleton.hosting.HostingException
import ltd.matrixstudios.skeleton.log

const val SKELETON_AUTH = "skeleton"

fun Application.configureSecurity(authenticator: BearerAuthenticator)
{
    if (!authenticator.adminEnabled)
    {
        log("[Auth] admin-token is not set, so every admin route will be refused.")
    }

    if (!authenticator.userTokensEnabled)
    {
        log("[Auth] user-token-secret is not set, so every user token will be refused.")
    }

    install(Authentication) {
        bearer(SKELETON_AUTH) {
            realm = SKELETON_AUTH
            authenticate { credential -> authenticator.authenticate(credential.token) }
        }
    }
}

fun ApplicationCall.caller(): Caller = principal<Caller>()
    ?: throw HostingException(HttpStatusCode.Unauthorized, "Send a valid bearer token in the Authorization header")

fun Route.adminOnly(build: Route.() -> Unit): Route = createChild(AdminRouteSelector).apply {
    install(RequireAdmin)
    build()
}

private val RequireAdmin = createRouteScopedPlugin("RequireAdmin") {
    on(AuthenticationChecked) { call ->
        if (call.principal<Caller>() !is Caller.Admin)
        {
            throw HostingException(HttpStatusCode.Forbidden, "This route needs the admin token")
        }
    }
}

private object AdminRouteSelector : RouteSelector()
{
    override suspend fun evaluate(context: RoutingResolveContext, segmentIndex: Int) = RouteSelectorEvaluation.Transparent

    override fun toString() = "(admin)"
}
