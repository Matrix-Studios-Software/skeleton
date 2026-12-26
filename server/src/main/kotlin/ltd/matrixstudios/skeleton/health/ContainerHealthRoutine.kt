package ltd.matrixstudios.skeleton.health

import com.github.dockerjava.api.exception.NotFoundException
import ltd.matrixstudios.skeleton.deployment.container.DockerContainerManager
import ltd.matrixstudios.skeleton.log
import ltd.matrixstudios.skeleton.sync.ContainerBindingService
import java.lang.Thread.sleep
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

object ContainerHealthRoutine
{
    private const val HOSTED_SERVER_LABEL = "skeleton.server"

    private lateinit var healthThread: Thread

    fun start()
    {
        healthThread = thread(name = "Skeleton - Health Thread") {
            while (true)
            {
                try
                {
                    pruneStoppedReplicas()
                } catch (exception: Exception)
                {
                    log("[Health] Health check failed, retrying next cycle: ${exception.message}")
                }

                try
                {
                    sleep(TimeUnit.SECONDS.toMillis(30L))
                } catch (e: InterruptedException)
                {
                    return@thread
                }
            }
        }
    }

    private fun pruneStoppedReplicas()
    {
        log("[Health] Checking all containers for a health report.")

        for ((templateId, containerIds) in ContainerBindingService.getBoundContainerIds())
        {
            for (containerId in containerIds)
            {
                val inspection = try
                {
                    DockerContainerManager.getContainerInspection(containerId)
                } catch (exception: NotFoundException)
                {
                    ContainerBindingService.removeContainerId(templateId, containerId)
                    log("[Health] Removed container $containerId from Redis because it was not a Docker container.")
                    continue
                }

                if (inspection.config?.labels?.containsKey(HOSTED_SERVER_LABEL) == true)
                {
                    ContainerBindingService.removeContainerId(templateId, containerId)
                    continue
                }

                if (inspection.state?.running != true)
                {
                    ContainerBindingService.removeContainerId(templateId, containerId)
                    DockerContainerManager.deleteContainer(containerId)

                    log("[Health] Removed container $containerId from Redis and the active Docker container pool.")
                }
            }
        }
    }
}
