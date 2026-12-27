package ltd.matrixstudios.skeleton.database

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import ltd.matrixstudios.skeleton.config
import ltd.matrixstudios.skeleton.hosting.HostedServerTable
import ltd.matrixstudios.skeleton.log
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

object DatabaseManager
{
    private lateinit var dataSource: HikariDataSource

    fun connect()
    {
        dataSource = HikariDataSource(HikariConfig().apply {
            jdbcUrl = config().getDatabaseUrl()
            username = config().getDatabaseUser()
            password = config().getDatabasePassword()
            maximumPoolSize = 10
            poolName = "skeleton-database"
        })

        Database.connect(dataSource)

        transaction {
            SchemaUtils.create(HostedServerTable)
        }

        log("[Database] Connected to ${config().getDatabaseUrl()}")
    }

    fun isHealthy(): Boolean = dataSource.connection.use { it.isValid(HEALTH_CHECK_TIMEOUT_SECONDS) }

    private const val HEALTH_CHECK_TIMEOUT_SECONDS = 2
}
