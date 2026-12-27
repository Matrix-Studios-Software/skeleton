package ltd.matrixstudios.skeleton.console

import kotlin.test.Test
import kotlin.test.assertEquals

class FormattingTest
{
    @Test
    fun formatsBytes()
    {
        assertEquals("0 B", Formatting.bytes(0))
        assertEquals("1023 B", Formatting.bytes(1023))
        assertEquals("1.5 KiB", Formatting.bytes(1536))
        assertEquals("5.0 GiB", Formatting.bytes(5L * 1024 * 1024 * 1024))
    }

    @Test
    fun formatsDurations()
    {
        assertEquals("45s", Formatting.duration(45_000))
        assertEquals("2m 5s", Formatting.duration(125_000))
        assertEquals("3h 4m", Formatting.duration((3 * 3600 + 4 * 60 + 9) * 1000L))
        assertEquals("2d 1h 0m", Formatting.duration((2 * 86_400 + 3600) * 1000L))
    }

    @Test
    fun shortensIds()
    {
        assertEquals("0123456789ab", Formatting.shortId("sha256:0123456789abcdef"))
        assertEquals("0123456789ab", Formatting.shortId("0123456789abcdef"))
    }

    @Test
    fun alignsTableColumns()
    {
        assertEquals(
            listOf(
                "SLUG     OWNER  STATUS",
                "myworld  alice  running",
                "a        bob"
            ),
            Table.render(listOf("SLUG", "OWNER", "STATUS"), listOf(listOf("myworld", "alice", "running"), listOf("a", "bob", "")))
        )
    }
}
