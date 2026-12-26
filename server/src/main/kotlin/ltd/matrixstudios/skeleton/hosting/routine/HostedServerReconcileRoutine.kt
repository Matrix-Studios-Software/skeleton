package ltd.matrixstudios.skeleton.hosting.routine

import ltd.matrixstudios.skeleton.hosting.HostedServerService
import ltd.matrixstudios.skeleton.log
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

object HostedServerReconcileRoutine
{
    private lateinit var reconcileThread: Thread

    fun start()
    {
        reconcileThread = thread(name = "Skeleton - Server Reconcile Thread") {
            while (true)
            {
                try
                {
                    HostedServerService.reconcileAll()
                } catch (exception: Exception)
                {
                    log("[Servers] Reconcile failed, retrying next cycle: ${exception.message}")
                }

                try
                {
                    Thread.sleep(TimeUnit.SECONDS.toMillis(30L))
                } catch (e: InterruptedException)
                {
                    return@thread
                }
            }
        }
    }
}
