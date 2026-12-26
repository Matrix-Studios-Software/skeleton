package ltd.matrixstudios.skeleton.deployment

import com.github.dockerjava.api.DockerClient
import com.github.dockerjava.core.DefaultDockerClientConfig
import com.github.dockerjava.core.DockerClientImpl
import com.github.dockerjava.okhttp.OkDockerHttpClient
import ltd.matrixstudios.skeleton.config
import java.io.File
import java.util.concurrent.TimeUnit

object DeploymentService
{
    val dockerClient: DockerClient by lazy { createClient() }

    private fun createClient(): DockerClient
    {
        val host = config().getDockerHost()
        val certPath = config().getDockerCertPath()
        val useTls = host.startsWith("tcp://") && File(certPath).isDirectory

        val dockerConfig = DefaultDockerClientConfig.createDefaultConfigBuilder()
            .withDockerHost(host)
            .withDockerTlsVerify(useTls)
            .apply {
                if (useTls)
                {
                    withDockerCertPath(certPath)
                }
            }
            .build()

        val httpClient = OkDockerHttpClient.Builder()
            .dockerHost(dockerConfig.dockerHost)
            .sslConfig(dockerConfig.sslConfig)
            .connectTimeout(TimeUnit.SECONDS.toMillis(30).toInt())
            .build()

        return DockerClientImpl.getInstance(dockerConfig, httpClient)
    }
}
