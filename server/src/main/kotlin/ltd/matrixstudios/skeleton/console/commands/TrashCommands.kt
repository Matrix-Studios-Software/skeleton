package ltd.matrixstudios.skeleton.console.commands

import ltd.matrixstudios.skeleton.console.Argument
import ltd.matrixstudios.skeleton.console.ArgumentKind
import ltd.matrixstudios.skeleton.console.Command
import ltd.matrixstudios.skeleton.console.CommandException
import ltd.matrixstudios.skeleton.console.Formatting
import ltd.matrixstudios.skeleton.console.table
import ltd.matrixstudios.skeleton.hosting.HostedServerContainers
import java.util.concurrent.TimeUnit

object TrashCommands
{
    private const val DEFAULT_PURGE_DAYS = 7

    val commands: List<Command> = listOf(
        Command(listOf("trash", "list"), "List the worlds of deleted servers that are still in the trash") {
            out.table(
                listOf("SERVER", "DELETED", "SIZE", "FOLDER"),
                HostedServerContainers.trashEntries().map {
                    listOf(it.serverId, Formatting.timestamp(it.deletedAt), Formatting.bytes(Formatting.directorySize(it.folder)), it.folder.path)
                },
                "The trash is empty."
            )
        },
        Command(
            listOf("trash", "purge"),
            "Permanently delete trashed worlds older than a number of days, 7 by default. Use 0 for all",
            listOf(Argument("days", ArgumentKind.NUMBER, optional = true))
        ) {
            val days = intOrNull("days") ?: DEFAULT_PURGE_DAYS

            if (days < 0)
            {
                throw CommandException("days cannot be negative")
            }

            val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days.toLong())
            val expired = HostedServerContainers.trashEntries().filter { it.deletedAt <= cutoff }

            if (expired.isEmpty())
            {
                out.line("Nothing in the trash is older than $days days.")
            } else
            {
                val size = expired.sumOf { Formatting.directorySize(it.folder) }

                if (out.confirm("Permanently delete ${expired.size} worlds (${Formatting.bytes(size)})? This cannot be undone."))
                {
                    val failed = expired.filterNot { it.folder.deleteRecursively() }

                    out.line("Deleted ${expired.size - failed.size} worlds and freed up to ${Formatting.bytes(size)}.")
                    failed.forEach { out.error("Could not fully delete ${it.folder.path}") }
                } else
                {
                    out.line("Cancelled.")
                }
            }
        }
    )
}
