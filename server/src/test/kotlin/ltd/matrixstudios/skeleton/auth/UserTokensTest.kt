package ltd.matrixstudios.skeleton.auth

import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UserTokensTest
{
    private val settings = AuthSettings(
        adminToken = null,
        userTokenSecret = "s".repeat(40),
        userTokenIssuer = "issuer",
        userTokenAudience = "audience",
        allowedOrigins = emptyList()
    )

    @Test
    fun issuesTokensTheApiAccepts()
    {
        val token = UserTokens.issue(settings, "alice", Duration.ofMinutes(5))

        assertEquals(Caller.User("alice"), BearerAuthenticator(settings).authenticate(token))
    }

    @Test
    fun issuedTokensExpire()
    {
        val token = UserTokens.issue(settings, "alice", Duration.ofMinutes(5), Instant.now().minus(Duration.ofMinutes(10)))

        assertNull(BearerAuthenticator(settings).authenticate(token))
    }

    @Test
    fun needsASecret()
    {
        assertFailsWith<IllegalStateException> {
            UserTokens.issue(settings.copy(userTokenSecret = null), "alice", Duration.ofMinutes(5))
        }
    }

    @Test
    fun generatesLongRandomSecrets()
    {
        val first = UserTokens.secret(48)
        val second = UserTokens.secret(48)

        assertEquals(64, first.length)
        assertNotEquals(first, second)
        assertTrue(first.all { it.isLetterOrDigit() || it == '-' || it == '_' })
        AuthSettings(first, second, "issuer", "audience", emptyList())
    }
}
