package ltd.matrixstudios.skeleton.deployment.container

import com.github.dockerjava.api.async.ResultCallback
import com.github.dockerjava.api.command.InspectContainerResponse
import com.github.dockerjava.api.model.Container
import com.github.dockerjava.api.model.Frame
import com.github.dockerjava.api.model.Statistics
import ltd.matrixstudios.skeleton.deployment.DeploymentService
import java.io.Closeable
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

object ContainerTools
{
    private const val STOP_TIMEOUT_SECONDS = 60
    private const val LOG_TIMEOUT_SECONDS = 30L
    private const val STATS_TIMEOUT_SECONDS = 15L
    private const val MINIMUM_ID_PREFIX = 4

    private val docker get() = DeploymentService.dockerClient

    fun list(includeStopped: Boolean): List<Container> = docker.listContainersCmd().withShowAll(includeStopped).exec()

    fun displayName(container: Container): String =
        container.names?.firstOrNull()?.removePrefix("/") ?: container.id.take(12)

    fun resolve(reference: String): Container?
    {
        val wanted = reference.removePrefix("/").lowercase()
        val containers = list(includeStopped = true)

        return containers.firstOrNull { it.id == wanted }
            ?: containers.firstOrNull { container -> container.names.orEmpty().any { it.removePrefix("/").lowercase() == wanted } }
            ?: containers.filter { wanted.length >= MINIMUM_ID_PREFIX && it.id.startsWith(wanted) }.singleOrNull()
    }

    fun inspect(id: String): InspectContainerResponse = docker.inspectContainerCmd(id).exec()

    fun logs(id: String, tail: Int): List<String>
    {
        val lines = mutableListOf<String>()
        val callback = FrameLines { synchronized(lines) { lines.add(it) } }

        docker.logContainerCmd(id)
            .withStdOut(true)
            .withStdErr(true)
            .withTail(tail)
            .exec(callback)
            .awaitCompletion(LOG_TIMEOUT_SECONDS, TimeUnit.SECONDS)

        callback.flush()

        return synchronized(lines) { lines.toList() }
    }

    fun follow(id: String, tail: Int, onLine: (String) -> Unit): Closeable = docker.logContainerCmd(id)
        .withStdOut(true)
        .withStdErr(true)
        .withFollowStream(true)
        .withTail(tail)
        .exec(FrameLines(onLine))

    fun exec(id: String, command: List<String>, timeoutSeconds: Long): ExecResult
    {
        val execution = docker.execCreateCmd(id)
            .withCmd(*command.toTypedArray())
            .withAttachStdout(true)
            .withAttachStderr(true)
            .exec()

        val lines = mutableListOf<String>()
        val callback = FrameLines { synchronized(lines) { lines.add(it) } }
        val finished = docker.execStartCmd(execution.id).exec(callback).awaitCompletion(timeoutSeconds, TimeUnit.SECONDS)

        callback.flush()

        val exitCode = if (finished) docker.inspectExecCmd(execution.id).exec().exitCodeLong else null

        return ExecResult(exitCode, synchronized(lines) { lines.toList() })
    }

    fun stats(id: String): ContainerStats?
    {
        if (inspect(id).state?.running != true)
        {
            return null
        }

        val result = AtomicReference<Statistics?>()
        val callback = object : ResultCallback.Adapter<Statistics>()
        {
            override fun onNext(item: Statistics)
            {
                result.compareAndSet(null, item)
            }
        }

        docker.statsCmd(id).withNoStream(true).exec(callback).awaitCompletion(STATS_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        callback.close()

        return result.get()?.let { ContainerStats.from(it) }
    }

    fun start(id: String)
    {
        docker.startContainerCmd(id).exec()
    }

    fun stop(id: String)
    {
        docker.stopContainerCmd(id).withTimeout(STOP_TIMEOUT_SECONDS).exec()
    }

    fun restart(id: String)
    {
        docker.restartContainerCmd(id).withTimeout(STOP_TIMEOUT_SECONDS).exec()
    }

    fun kill(id: String)
    {
        docker.killContainerCmd(id).exec()
    }

    fun remove(id: String)
    {
        docker.removeContainerCmd(id).withForce(true).exec()
    }

    private class FrameLines(private val onLine: (String) -> Unit) : ResultCallback.Adapter<Frame>()
    {
        private val pending = StringBuilder()

        override fun onNext(frame: Frame)
        {
            synchronized(pending) {
                pending.append(String(frame.payload, Charsets.UTF_8))

                var newline = pending.indexOf("\n")

                while (newline >= 0)
                {
                    onLine(pending.substring(0, newline).trimEnd('\r'))
                    pending.delete(0, newline + 1)
                    newline = pending.indexOf("\n")
                }
            }
        }

        fun flush()
        {
            synchronized(pending) {
                if (pending.isNotEmpty())
                {
                    onLine(pending.toString())
                    pending.setLength(0)
                }
            }
        }
    }
}

data class ExecResult(val exitCode: Long?, val output: List<String>)

data class ContainerStats(
    val cpuPercent: Double,
    val memoryUsage: Long,
    val memoryLimit: Long,
    val networkReceived: Long,
    val networkSent: Long,
    val processes: Long
)
{
    companion object
    {
        fun from(statistics: Statistics): ContainerStats
        {
            val cpu = statistics.cpuStats
            val previous = statistics.preCpuStats
            val cpuDelta = (cpu?.cpuUsage?.totalUsage ?: 0L) - (previous?.cpuUsage?.totalUsage ?: 0L)
            val systemDelta = (cpu?.systemCpuUsage ?: 0L) - (previous?.systemCpuUsage ?: 0L)
            val cores = cpu?.onlineCpus ?: cpu?.cpuUsage?.percpuUsage?.size?.toLong() ?: 1L
            val networks = statistics.networks?.values.orEmpty()

            return ContainerStats(
                cpuPercent = if (systemDelta > 0 && cpuDelta > 0) cpuDelta.toDouble() / systemDelta * cores * 100 else 0.0,
                memoryUsage = statistics.memoryStats?.usage ?: 0L,
                memoryLimit = statistics.memoryStats?.limit ?: 0L,
                networkReceived = networks.sumOf { it.rxBytes ?: 0L },
                networkSent = networks.sumOf { it.txBytes ?: 0L },
                processes = statistics.pidsStats?.current ?: 0L
            )
        }
    }
}
