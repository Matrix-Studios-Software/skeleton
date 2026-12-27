package ltd.matrixstudios.skeleton.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64

object UserTokens
{
    private val random = SecureRandom()

    fun issue(settings: AuthSettings, userId: String, lifetime: Duration, now: Instant = Instant.now()): String
    {
        val secret = checkNotNull(settings.userTokenSecret) { "user-token-secret is not set" }

        return JWT.create()
            .withIssuer(settings.userTokenIssuer)
            .withAudience(settings.userTokenAudience)
            .withSubject(userId)
            .withIssuedAt(now)
            .withExpiresAt(now.plus(lifetime))
            .sign(Algorithm.HMAC256(secret))
    }

    fun secret(bytes: Int): String = ByteArray(bytes)
        .also { random.nextBytes(it) }
        .let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }
}
