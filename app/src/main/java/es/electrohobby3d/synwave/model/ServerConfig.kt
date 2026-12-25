// =============================================================================
// SYNWAVE - ServerConfig.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The configuration of the server (GET and PUT /api/admin/settings), drawn from what the server answers: a setting this
// application does not know is offered under its own name. No secret is ever among them.
package es.electrohobby3d.synwave.model

import org.json.JSONObject

/** [value] and [factory] as text; booleans are "true" or "false". */
data class ServerSetting(
    val key: String,
    val type: String,
    val value: String,
    val factory: String,
    val editable: Boolean,
    val atRestart: Boolean,
    val source: String,
    val min: Long?,
    val max: Long?,
    val choices: List<String>,
    val unit: String,
)

data class SettingGroup(val id: String, val items: List<ServerSetting>)

data class ServerConfig(val groups: List<SettingGroup>, val restartPending: Boolean) {
    val items: List<ServerSetting> get() = groups.flatMap { it.items }
}

private fun JSONObject.asText(name: String): String = if (isNull(name)) "" else opt(name).toString()

fun serverConfigOf(data: JSONObject): ServerConfig? {
    if (data.optJSONArray("groups") == null) return null
    val groups = data.optJSONArray("groups").map { group ->
        SettingGroup(
            group.optString("id"),
            group.optJSONArray("items").map { item ->
                val choices = item.optJSONArray("choices")
                ServerSetting(
                    item.optString("key"), item.optString("type"), item.asText("value"), item.asText("default"), item.optBoolean("editable"),
                    item.optString("applies") == "restart", item.optString("source"), item.longOrNull("min"), item.longOrNull("max"),
                    (0 until (choices?.length() ?: 0)).map { choices!!.optString(it) }, item.textOrNull("unit").orEmpty(),
                )
            },
        )
    }
    return ServerConfig(groups, data.optBoolean("restart_pending"))
}

/** What a person changed: a key and what was typed; null asks for the factory value. */
typealias SettingDraft = Map<String, String?>

/** False when what was typed is not a value the setting takes. */
fun settingFits(item: ServerSetting, typed: String): Boolean = when (item.type) {
    "integer" -> typed.trim().toLongOrNull()?.let { (item.min == null || it >= item.min) && (item.max == null || it <= item.max) } == true
    "boolean" -> typed == "true" || typed == "false"
    "choice" -> typed in item.choices
    else -> typed.isNotEmpty() && typed.length <= 256
}

/** The body of the PUT, or null while something typed does not fit or nothing was changed. */
fun settingsChangeBody(config: ServerConfig, draft: SettingDraft): String? {
    if (draft.isEmpty()) return null
    val items = config.items.associateBy { it.key }
    val changes = JSONObject()
    for ((key, typed) in draft) {
        val item = items[key]?.takeIf { it.editable } ?: return null
        if (typed == null) {
            changes.put(key, JSONObject.NULL)
        } else {
            if (!settingFits(item, typed)) return null
            changes.put(
                key,
                when (item.type) {
                    "integer" -> typed.trim().toLong()
                    "boolean" -> typed.toBoolean()
                    else -> typed
                },
            )
        }
    }
    return JSONObject().put("changes", changes).toString()
}

/** The draft with [typed] for [item]; typing what is already there is no change. */
fun SettingDraft.typing(item: ServerSetting, typed: String?): SettingDraft =
    if (typed != null && typed == item.value) this - item.key else this + (item.key to typed)

/** The name of a key nobody here knows: "stations.url" reads "url". */
fun plainName(key: String): String = key.substringAfter('.').replace('_', ' ').replace('.', ' ')

/** Seconds as days, hours, minutes and seconds. */
fun spanText(seconds: Long): String {
    var left = seconds
    val parts = listOf(86_400L to "d", 3_600L to "h", 60L to "min", 1L to "s").mapNotNull { (size, unit) ->
        val count = left / size
        left -= count * size
        if (count > 0) "$count $unit" else null
    }
    return parts.joinToString(" ").ifEmpty { "0 s" }
}
