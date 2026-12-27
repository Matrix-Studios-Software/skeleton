package ltd.matrixstudios.skeleton.console

import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formatting
{
    private val units = listOf("B", "KiB", "MiB", "GiB", "TiB")
    private val timestamps = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault())

    fun bytes(value: Long): String
    {
        var size = value.toDouble()
        var unit = 0

        while (size >= 1024 && unit < units.lastIndex)
        {
            size /= 1024
            unit++
        }

        return if (unit == 0) "$value B" else String.format(Locale.ROOT, "%.1f %s", size, units[unit])
    }

    fun duration(millis: Long): String
    {
        val totalSeconds = millis / 1000
        val days = totalSeconds / 86_400
        val hours = totalSeconds % 86_400 / 3_600
        val minutes = totalSeconds % 3_600 / 60
        val seconds = totalSeconds % 60

        return when
        {
            days > 0 -> "${days}d ${hours}h ${minutes}m"
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }

    fun timestamp(epochMillis: Long): String = timestamps.format(Instant.ofEpochMilli(epochMillis))

    fun percent(value: Double): String = String.format(Locale.ROOT, "%.1f%%", value)

    fun shortId(id: String): String = id.removePrefix("sha256:").take(12)

    fun directorySize(folder: File): Long = folder.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}
