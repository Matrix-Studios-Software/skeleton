package ltd.matrixstudios.skeleton.sync

import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import ltd.matrixstudios.skeleton.GSON
import ltd.matrixstudios.skeleton.deployment.container.wrapper.ContainerData
import ltd.matrixstudios.skeleton.redis.RedisDatabaseManager
import java.lang.reflect.Type

object ContainerBindingService
{
    private const val BINDINGS_KEY = "skeleton:container-bindings:"

    private val type: Type =
        object : TypeToken<MutableMap<String, ContainerData>>()
        {}.type

    fun getBoundContainerIds(): Map<String, Set<String>> = RedisDatabaseManager.useThenClose { jedis ->
        jedis.hgetAll(BINDINGS_KEY).mapValues { (_, value) ->
            JsonParser.parseString(value).takeIf { it.isJsonObject }?.asJsonObject?.keySet()?.toSet() ?: emptySet()
        }
    }

    private fun getContainerIdsFromTemplate(templateId: String): MutableMap<String, ContainerData> =
        RedisDatabaseManager.useThenClose { jedis ->
            val result = mutableMapOf<String, ContainerData>()

            val list = GSON.fromJson<MutableMap<String, ContainerData>>(
                jedis.hget(
                    BINDINGS_KEY,
                    templateId.lowercase()
                ),
                type
            )

            list?.entries?.forEach {
                result[it.key] = it.value
            }

            return@useThenClose result
        }

    fun clearAll(): Long = RedisDatabaseManager.useThenClose { jedis ->
        val templates = jedis.hlen(BINDINGS_KEY)

        jedis.del(BINDINGS_KEY)
        templates
    }

    fun deleteContainerId(templateId: String): Long = RedisDatabaseManager.useThenClose { jedis ->
        jedis.hdel(BINDINGS_KEY, templateId.lowercase())
    }

    fun removeContainerId(templateId: String, containerId: String) = RedisDatabaseManager.useThenClose { jedis ->
        val field = templateId.lowercase()
        val bindings = jedis.hget(BINDINGS_KEY, field)
            ?.let { JsonParser.parseString(it) }
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?: return@useThenClose

        bindings.remove(containerId)

        if (bindings.size() == 0)
        {
            jedis.hdel(BINDINGS_KEY, field)
        } else
        {
            jedis.hset(BINDINGS_KEY, field, GSON.toJson(bindings))
        }
    }

    fun addContainerId(templateId: String, data: ContainerData): Long = RedisDatabaseManager.useThenClose { jedis ->
        jedis.hset(
            BINDINGS_KEY,
            templateId.lowercase(),
            GSON.toJson(
                getContainerIdsFromTemplate(templateId).also {
                    it[data.id] = data
                },
                type
            )
        )
    }
}
