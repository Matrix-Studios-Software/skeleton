package ltd.matrixstudios.skeleton.hosting

object SlugPolicy
{
    private val pattern = Regex("^[a-z0-9][a-z0-9-]{1,30}[a-z0-9]$")

    private val reserved = setOf(
        "admin", "api", "app", "assets", "auth", "blog", "cdn", "dashboard", "dns", "docs",
        "ftp", "help", "imap", "login", "mail", "ns1", "ns2", "panel", "play", "pop",
        "sftp", "skeleton", "smtp", "static", "status", "support", "www"
    )

    fun normalize(input: String): String = input.trim().lowercase()

    fun problemWith(slug: String): String? = when
    {
        !pattern.matches(slug) ->
            "Addresses must be 3 to 32 lowercase letters, numbers or hyphens, and cannot start or end with a hyphen"

        "--" in slug -> "Addresses cannot contain two hyphens in a row"
        slug in reserved -> "The address $slug is reserved"
        else -> null
    }
}
