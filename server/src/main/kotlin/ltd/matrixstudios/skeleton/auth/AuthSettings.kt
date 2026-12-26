package ltd.matrixstudios.skeleton.auth

import ltd.matrixstudios.skeleton.config
import java.net.URI

data class AuthSettings(
    val adminToken: String?,
    val userTokenSecret: String?,
    val userTokenIssuer: String,
    val userTokenAudience: String,
    val allowedOrigins: List<AllowedOrigin>
)
{
    init
    {
        require(adminToken == null || adminToken.length >= MINIMUM_SECRET_LENGTH) {
            "admin-token must be at least $MINIMUM_SECRET_LENGTH characters"
        }

        require(userTokenSecret == null || userTokenSecret.toByteArray().size >= MINIMUM_SECRET_LENGTH) {
            "user-token-secret must be at least $MINIMUM_SECRET_LENGTH bytes"
        }
    }

    companion object
    {
        const val MINIMUM_SECRET_LENGTH = 32

        fun fromConfig(): AuthSettings = AuthSettings(
            adminToken = config().getAdminToken().configured(),
            userTokenSecret = config().getUserTokenSecret().configured(),
            userTokenIssuer = config().getUserTokenIssuer().trim(),
            userTokenAudience = config().getUserTokenAudience().trim(),
            allowedOrigins = AllowedOrigin.parseList(config().getAllowedOrigins())
        )

        private fun String.configured(): String? = trim().takeUnless { it.isEmpty() || it == "None" }
    }
}

data class AllowedOrigin(val scheme: String, val host: String)
{
    override fun toString() = "$scheme://$host"

    companion object
    {
        private val schemes = setOf("http", "https")

        fun parseList(value: String): List<AllowedOrigin> = value.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "None" }
            .map { parse(it) }

        fun parse(value: String): AllowedOrigin
        {
            val uri = runCatching { URI(value) }.getOrNull()

            require(
                uri != null &&
                    uri.scheme?.lowercase() in schemes &&
                    !uri.host.isNullOrEmpty() &&
                    uri.rawUserInfo == null &&
                    (uri.rawPath.isNullOrEmpty() || uri.rawPath == "/") &&
                    uri.rawQuery == null &&
                    uri.rawFragment == null
            ) {
                "The allowed origin $value must look like https://eaglercrafthub.com"
            }

            val host = if (uri.port == -1) uri.host else "${uri.host}:${uri.port}"

            return AllowedOrigin(uri.scheme.lowercase(), host.lowercase())
        }
    }
}
