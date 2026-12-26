package ltd.matrixstudios.skeleton.configuration

import ltd.matrixstudios.amber.configurations.annotate.EntryName
import ltd.matrixstudios.amber.configurations.annotate.Intrinsic
import ltd.matrixstudios.amber.configurations.annotate.primitives.DefaultInteger
import ltd.matrixstudios.amber.configurations.annotate.primitives.DefaultString

interface SkeletonConfiguration
{
    @Intrinsic
    @EntryName("template-path")
    @DefaultString("JAR_PATH")
    fun getTemplatePath(): String

    @Intrinsic
    @EntryName("docker-host")
    @DefaultString("unix:///var/run/docker.sock")
    fun getDockerHost(): String

    @Intrinsic
    @EntryName("docker-cert")
    @DefaultString("DockerCertPath")
    fun getDockerCertPath(): String

    @Intrinsic
    @EntryName("network-configuration-path")
    @DefaultString("None")
    fun getNetworkConfigurationPath(): String

    @Intrinsic
    @EntryName("network-configuration-property")
    @DefaultString("None")
    fun getNetworkConfigurationProperty(): String

    @Intrinsic
    @EntryName("redis-host")
    @DefaultString("localhost")
    fun getRedisHost(): String

    @Intrinsic
    @EntryName("redis-port")
    @DefaultInteger(6379)
    fun getRedisPort(): Int

    @Intrinsic
    @EntryName("redis-password")
    @DefaultString("None")
    fun getRedisPassword(): String
}
