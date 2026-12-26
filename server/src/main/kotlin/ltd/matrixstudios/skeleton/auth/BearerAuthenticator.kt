package ltd.matrixstudios.skeleton.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.exceptions.JWTVerificationException
import java.security.MessageDigest

class BearerAuthenticator(settings: AuthSettings)
{
    private val adminToken = settings.adminToken?.toByteArray()

    private val userTokenVerifier: JWTVerifier? = settings.userTokenSecret?.let {
        JWT.require(Algorithm.HMAC256(it))
            .withIssuer(settings.userTokenIssuer)
            .withAudience(settings.userTokenAudience)
            .withClaimPresence("exp")
            .acceptLeeway(CLOCK_LEEWAY_SECONDS)
            .build()
    }

    val adminEnabled: Boolean
        get() = adminToken != null

    val userTokensEnabled: Boolean
        get() = userTokenVerifier != null

    fun authenticate(token: String): Caller?
    {
        if (adminToken != null && MessageDigest.isEqual(adminToken, token.toByteArray()))
        {
            return Caller.Admin
        }

        val verifier = userTokenVerifier ?: return null

        val subject = try
        {
            verifier.verify(token).subject
        } catch (exception: JWTVerificationException)
        {
            return null
        }

        if (subject.isNullOrBlank() || subject.length > MAXIMUM_USER_ID_LENGTH)
        {
            return null
        }

        return Caller.User(subject)
    }

    companion object
    {
        const val MAXIMUM_USER_ID_LENGTH = 128

        private const val CLOCK_LEEWAY_SECONDS = 5L
    }
}
