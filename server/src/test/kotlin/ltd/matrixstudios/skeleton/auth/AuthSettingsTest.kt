package ltd.matrixstudios.skeleton.auth

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AuthSettingsTest
{
    private fun settings(adminToken: String? = null, userTokenSecret: String? = null) = AuthSettings(
        adminToken = adminToken,
        userTokenSecret = userTokenSecret,
        userTokenIssuer = "issuer",
        userTokenAudience = "audience",
        allowedOrigins = emptyList()
    )

    @Test
    fun refusesShortSecrets()
    {
        assertFailsWith<IllegalArgumentException> { settings(adminToken = "short") }
        assertFailsWith<IllegalArgumentException> { settings(userTokenSecret = "short") }
    }

    @Test
    fun acceptsLongSecretsOrNone()
    {
        settings()
        settings(adminToken = "a".repeat(32), userTokenSecret = "s".repeat(32))
    }

    @Test
    fun parsesOrigins()
    {
        assertEquals(
            listOf(
                AllowedOrigin("https", "eaglercrafthub.com"),
                AllowedOrigin("http", "localhost:3000"),
                AllowedOrigin("https", "panel.example.com")
            ),
            AllowedOrigin.parseList(" https://EaglercraftHub.com , http://localhost:3000,https://panel.example.com/ ")
        )
    }

    @Test
    fun treatsNoneAsNoOrigins()
    {
        assertEquals(emptyList(), AllowedOrigin.parseList("None"))
        assertEquals(emptyList(), AllowedOrigin.parseList(""))
    }

    @Test
    fun refusesMalformedOrigins()
    {
        listOf(
            "eaglercrafthub.com",
            "ftp://eaglercrafthub.com",
            "https://eaglercrafthub.com/panel",
            "https://eaglercrafthub.com?x=1",
            "https://user@eaglercrafthub.com",
            "*"
        ).forEach {
            assertFailsWith<IllegalArgumentException>(it) { AllowedOrigin.parse(it) }
        }
    }
}
