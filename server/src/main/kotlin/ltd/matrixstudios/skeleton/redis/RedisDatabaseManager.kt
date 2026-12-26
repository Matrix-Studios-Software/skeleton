package ltd.matrixstudios.skeleton.redis

import redis.clients.jedis.DefaultJedisClientConfig
import redis.clients.jedis.RedisClient
import redis.clients.jedis.UnifiedJedis

object RedisDatabaseManager
{
    private lateinit var client: RedisClient

    fun load(host: String, port: Int, password: String?)
    {
        client = RedisClient.builder()
            .hostAndPort(host, port)
            .clientConfig(
                DefaultJedisClientConfig.builder()
                    .timeoutMillis(2000)
                    .password(password)
                    .build()
            )
            .build()
    }

    fun <T> useThenClose(action: (UnifiedJedis) -> T): T = action(client)
}
