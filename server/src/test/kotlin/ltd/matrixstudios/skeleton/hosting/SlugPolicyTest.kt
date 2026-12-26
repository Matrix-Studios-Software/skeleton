package ltd.matrixstudios.skeleton.hosting

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SlugPolicyTest
{
    @Test
    fun acceptsValidAddresses()
    {
        listOf("myworld", "abc", "my-world", "world2", "a".repeat(32)).forEach {
            assertNull(SlugPolicy.problemWith(it), it)
        }
    }

    @Test
    fun rejectsMalformedAddresses()
    {
        listOf("ab", "-abc", "abc-", "my_world", "my.world", "My-World", "my--world", "a".repeat(33), "").forEach {
            assertNotNull(SlugPolicy.problemWith(it), it)
        }
    }

    @Test
    fun rejectsReservedAddresses()
    {
        listOf("api", "www", "panel", "skeleton").forEach {
            assertNotNull(SlugPolicy.problemWith(it), it)
        }
    }

    @Test
    fun normalizesInput()
    {
        assertEquals("myworld", SlugPolicy.normalize("  MyWorld "))
    }
}
