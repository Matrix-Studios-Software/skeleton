package ltd.matrixstudios.skeleton.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import ltd.matrixstudios.skeleton.core.HttpPassthroughManagement.configureHTTP
import ltd.matrixstudios.skeleton.plugins.SKELETON_AUTH
import ltd.matrixstudios.skeleton.plugins.adminOnly
import ltd.matrixstudios.skeleton.plugins.caller
import ltd.matrixstudios.skeleton.plugins.configureErrorHandling
import ltd.matrixstudios.skeleton.plugins.configureSecurity
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SecurityTest
{
    private val adminToken = "admin-".repeat(8)
    private val secret = "user-token-secret-".repeat(3)
    private val issuer = "https://eaglercrafthub.com"
    private val audience = "https://api.freeagler.host"

    private val settings = AuthSettings(
        adminToken = adminToken,
        userTokenSecret = secret,
        userTokenIssuer = issuer,
        userTokenAudience = audience,
        allowedOrigins = AllowedOrigin.parseList("https://eaglercrafthub.com, http://localhost:3000")
    )

    private fun userToken(
        subject: String? = "user-1",
        tokenIssuer: String = issuer,
        tokenAudience: String = audience,
        expiresAt: Instant? = Instant.now().plusSeconds(300),
        algorithm: Algorithm = Algorithm.HMAC256(secret)
    ): String = JWT.create()
        .withIssuer(tokenIssuer)
        .withAudience(tokenAudience)
        .apply { subject?.let { withSubject(it) } }
        .apply { expiresAt?.let { withExpiresAt(it) } }
        .sign(algorithm)

    private fun skeleton(authSettings: AuthSettings = settings, test: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        application {
            install(ContentNegotiation) { json() }
            configureErrorHandling()
            configureHTTP(authSettings.allowedOrigins)
            configureSecurity(BearerAuthenticator(authSettings))

            routing {
                route("/v1") {
                    authenticate(SKELETON_AUTH) {
                        adminOnly {
                            get("/admin") { call.respondText("admin") }
                        }

                        get("/caller") { call.respondText(call.caller().toString()) }
                    }
                }
            }
        }

        test()
    }

    private suspend fun ApplicationTestBuilder.callerWith(token: String?, path: String = "/v1/caller") = client.get(path) {
        token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
    }

    @Test
    fun refusesRequestsWithoutToken() = skeleton {
        val response = callerWith(null)

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertTrue(response.bodyAsText().contains("bearer token"))
        assertEquals(listOf("Bearer realm=skeleton"), response.headers.getAll(HttpHeaders.WWWAuthenticate))
    }

    @Test
    fun acceptsAdminToken() = skeleton {
        assertEquals("Admin", callerWith(adminToken).bodyAsText())
        assertEquals("admin", callerWith(adminToken, "/v1/admin").bodyAsText())
    }

    @Test
    fun refusesWrongAdminToken() = skeleton {
        assertEquals(HttpStatusCode.Unauthorized, callerWith(adminToken.dropLast(1) + "x").status)
        assertEquals(HttpStatusCode.Unauthorized, callerWith(adminToken + "x", "/v1/admin").status)
    }

    @Test
    fun acceptsUserTokenAndUsesSubjectAsUserId() = skeleton {
        val response = callerWith(userToken(subject = "discord:1234"))

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("User(id=discord:1234)", response.bodyAsText())
    }

    @Test
    fun keepsUsersOutOfAdminRoutes() = skeleton {
        val response = callerWith(userToken(), "/v1/admin")

        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertTrue(response.bodyAsText().contains("admin token"))
    }

    @Test
    fun refusesInvalidUserTokens()
    {
        val invalid = mapOf(
            "expired" to userToken(expiresAt = Instant.now().minusSeconds(60)),
            "without expiry" to userToken(expiresAt = null),
            "without subject" to userToken(subject = null),
            "blank subject" to userToken(subject = " "),
            "long subject" to userToken(subject = "u".repeat(BearerAuthenticator.MAXIMUM_USER_ID_LENGTH + 1)),
            "wrong issuer" to userToken(tokenIssuer = "https://example.com"),
            "wrong audience" to userToken(tokenAudience = "https://example.com"),
            "wrong secret" to userToken(algorithm = Algorithm.HMAC256("another-secret-".repeat(4))),
            "unsigned" to userToken(algorithm = Algorithm.none()),
            "garbage" to "not-a-token"
        )

        skeleton {
            invalid.forEach { (name, token) ->
                assertEquals(HttpStatusCode.Unauthorized, callerWith(token).status, name)
            }
        }
    }

    @Test
    fun refusesEverythingWhenNothingIsConfigured() = skeleton(settings.copy(adminToken = null, userTokenSecret = null)) {
        assertEquals(HttpStatusCode.Unauthorized, callerWith(adminToken).status)
        assertEquals(HttpStatusCode.Unauthorized, callerWith(userToken()).status)
    }

    @Test
    fun allowsConfiguredOrigins() = skeleton {
        listOf("https://eaglercrafthub.com", "http://localhost:3000").forEach { origin ->
            val response = client.get("/v1/caller") {
                header(HttpHeaders.Origin, origin)
                header(HttpHeaders.Authorization, "Bearer ${userToken()}")
            }

            assertEquals(HttpStatusCode.OK, response.status, origin)
            assertEquals(origin, response.headers[HttpHeaders.AccessControlAllowOrigin], origin)
        }
    }

    @Test
    fun refusesOtherOrigins() = skeleton {
        listOf("https://evil.example", "http://eaglercrafthub.com", "https://eaglercrafthub.com.evil.example").forEach { origin ->
            val response = client.get("/v1/caller") {
                header(HttpHeaders.Origin, origin)
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }

            assertEquals(HttpStatusCode.Forbidden, response.status, origin)
            assertNull(response.headers[HttpHeaders.AccessControlAllowOrigin], origin)
        }
    }

    @Test
    fun answersPreflightFromConfiguredOrigin() = skeleton {
        val response = client.options("/v1/caller") {
            header(HttpHeaders.Origin, "https://eaglercrafthub.com")
            header(HttpHeaders.AccessControlRequestMethod, "DELETE")
            header(HttpHeaders.AccessControlRequestHeaders, "authorization, content-type")
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("https://eaglercrafthub.com", response.headers[HttpHeaders.AccessControlAllowOrigin])

        val allowedHeaders = response.headers[HttpHeaders.AccessControlAllowHeaders].orEmpty().lowercase()

        assertTrue("authorization" in allowedHeaders && "content-type" in allowedHeaders, allowedHeaders)
        assertTrue("DELETE" in response.headers[HttpHeaders.AccessControlAllowMethods].orEmpty())
    }
}
