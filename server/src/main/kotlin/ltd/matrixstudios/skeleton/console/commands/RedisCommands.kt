package ltd.matrixstudios.skeleton.console.commands

import ltd.matrixstudios.skeleton.console.Command
import ltd.matrixstudios.skeleton.console.table
import ltd.matrixstudios.skeleton.redis.RedisDatabaseManager
import ltd.matrixstudios.skeleton.sync.ContainerBindingService
import java.util.concurrent.TimeUnit

object RedisCommands
{
    val commands: List<Command> = listOf(
        Command(listOf("redis", "ping"), "Check the Redis connection and its round trip time") {
            val started = System.nanoTime()
            val reply = RedisDatabaseManager.useThenClose { it.ping() }
            val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)

            out.line("Redis answered $reply in $elapsed ms.")
        },
        Command(listOf("redis", "bindings"), "Show the legacy replica bindings stored in Redis") {
            out.table(
                listOf("TEMPLATE", "REPLICAS", "CONTAINERS"),
                ContainerBindingService.getBoundContainerIds().entries.sortedBy { it.key }.map { (template, ids) ->
                    listOf(template, ids.size.toString(), ids.joinToString { it.take(12) })
                },
                "There are no legacy replica bindings in Redis."
            )
        },
        Command(listOf("redis", "clear-bindings"), "Delete every legacy replica binding from Redis. Containers keep running") {
            if (out.confirm("Delete every legacy replica binding from Redis?"))
            {
                out.line("Removed the bindings for ${ContainerBindingService.clearAll()} templates.")
            } else
            {
                out.line("Cancelled.")
            }
        }
    )
}
