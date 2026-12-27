package ltd.matrixstudios.skeleton.console.commands

import ltd.matrixstudios.skeleton.auth.AuthSettings
import ltd.matrixstudios.skeleton.auth.BearerAuthenticator
import ltd.matrixstudios.skeleton.auth.UserTokens
import ltd.matrixstudios.skeleton.console.Argument
import ltd.matrixstudios.skeleton.console.ArgumentKind
import ltd.matrixstudios.skeleton.console.Command
import ltd.matrixstudios.skeleton.console.CommandException
import ltd.matrixstudios.skeleton.console.Formatting
import ltd.matrixstudios.skeleton.console.fields
import java.time.Duration
import java.time.Instant

object AuthCommands
{
    private const val DEFAULT_TOKEN_MINUTES = 15
    private const val MAXIMUM_TOKEN_MINUTES = 1440
    private const val DEFAULT_SECRET_BYTES = 48
    private const val MAXIMUM_SECRET_BYTES = 256

    val commands: List<Command> = listOf(
        Command(listOf("auth", "status"), "Show how API requests are authenticated") {
            val settings = AuthSettings.fromConfig()

            out.fields(
                listOf(
                    "Admin token" to if (settings.adminToken != null) "set" else "not set, so admin routes are refused",
                    "User tokens" to if (settings.userTokenSecret != null) "accepted" else "refused, because user-token-secret is not set",
                    "Issuer" to settings.userTokenIssuer,
                    "Audience" to settings.userTokenAudience,
                    "Origins" to settings.allowedOrigins.joinToString().ifEmpty { "none, so every browser request is refused" }
                )
            )
        },
        Command(
            listOf("auth", "token"),
            "Create a user token for testing the API, valid for 15 minutes by default",
            listOf(Argument("userId"), Argument("minutes", ArgumentKind.NUMBER, optional = true))
        ) {
            val settings = AuthSettings.fromConfig()
            val userId = text("userId")
            val minutes = intOrNull("minutes") ?: DEFAULT_TOKEN_MINUTES

            if (settings.userTokenSecret == null)
            {
                throw CommandException("Set user-token-secret in the configuration first")
            }

            if (userId.length > BearerAuthenticator.MAXIMUM_USER_ID_LENGTH)
            {
                throw CommandException("userId can be at most ${BearerAuthenticator.MAXIMUM_USER_ID_LENGTH} characters")
            }

            if (minutes !in 1..MAXIMUM_TOKEN_MINUTES)
            {
                throw CommandException("minutes must be between 1 and $MAXIMUM_TOKEN_MINUTES")
            }

            val now = Instant.now()

            out.line(UserTokens.issue(settings, userId, Duration.ofMinutes(minutes.toLong()), now))
            out.line("Signed in as $userId until ${Formatting.timestamp(now.plusSeconds(minutes * 60L).toEpochMilli())}.")
        },
        Command(
            listOf("auth", "secret"),
            "Generate a random value for admin-token or user-token-secret",
            listOf(Argument("bytes", ArgumentKind.NUMBER, optional = true))
        ) {
            val bytes = intOrNull("bytes") ?: DEFAULT_SECRET_BYTES

            if (bytes !in AuthSettings.MINIMUM_SECRET_LENGTH..MAXIMUM_SECRET_BYTES)
            {
                throw CommandException("bytes must be between ${AuthSettings.MINIMUM_SECRET_LENGTH} and $MAXIMUM_SECRET_BYTES")
            }

            out.line(UserTokens.secret(bytes))
        }
    )
}
