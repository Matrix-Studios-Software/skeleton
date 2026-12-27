package ltd.matrixstudios.skeleton.configuration

import ltd.matrixstudios.amber.configurations.annotate.EntryName
import ltd.matrixstudios.amber.configurations.annotate.Intrinsic
import ltd.matrixstudios.amber.configurations.annotate.primitives.DefaultDouble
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

    @Intrinsic
    @EntryName("admin-token")
    @DefaultString("None")
    fun getAdminToken(): String

    @Intrinsic
    @EntryName("allowed-origins")
    @DefaultString("https://eaglercrafthub.com")
    fun getAllowedOrigins(): String

    @Intrinsic
    @EntryName("user-token-secret")
    @DefaultString("None")
    fun getUserTokenSecret(): String

    @Intrinsic
    @EntryName("user-token-issuer")
    @DefaultString("https://eaglercrafthub.com")
    fun getUserTokenIssuer(): String

    @Intrinsic
    @EntryName("user-token-audience")
    @DefaultString("https://api.freeagler.host")
    fun getUserTokenAudience(): String

    @Intrinsic
    @EntryName("database-url")
    @DefaultString("jdbc:postgresql://localhost:5432/skeleton")
    fun getDatabaseUrl(): String

    @Intrinsic
    @EntryName("database-user")
    @DefaultString("skeleton")
    fun getDatabaseUser(): String

    @Intrinsic
    @EntryName("database-password")
    @DefaultString("skeleton")
    fun getDatabasePassword(): String

    @Intrinsic
    @EntryName("server-data-path")
    @DefaultString("/srv/skeleton/servers")
    fun getServerDataPath(): String

    @Intrinsic
    @EntryName("server-network")
    @DefaultString("skeleton-mc")
    fun getServerNetwork(): String

    @Intrinsic
    @EntryName("server-domain")
    @DefaultString("freeagler.host")
    fun getServerDomain(): String

    @Intrinsic
    @EntryName("server-memory-overhead-mb")
    @DefaultInteger(512)
    fun getServerMemoryOverheadMb(): Int

    @Intrinsic
    @EntryName("server-max-memory-mb")
    @DefaultInteger(8192)
    fun getServerMaxMemoryMb(): Int

    @Intrinsic
    @EntryName("server-max-cpu-cores")
    @DefaultDouble(4.0)
    fun getServerMaxCpuCores(): Double
}
