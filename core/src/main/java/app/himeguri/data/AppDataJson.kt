package app.himeguri.data

import org.json.JSONArray
import org.json.JSONObject

/** AppData と JSON の相互変換（端末内の保存・書き出しファイル・ウォッチとの同期で共通） */
object AppDataJson {
    /** JSON 文字列にする */
    fun encode(data: AppData, pretty: Boolean = false): String =
        toJson(data).let { if (pretty) it.toString(2) else it.toString() }

    /** JSON 文字列を読む。形式が違えば例外 */
    fun decode(text: String): AppData {
        val json = JSONObject(text)
        require(json.has("tags") && json.has("assignments")) { "ひめぐりカレンダーのデータではありません" }
        return fromJson(json)
    }

    fun toJson(data: AppData): JSONObject {
        val tags = JSONArray()
        data.tags.forEach { t ->
            tags.put(
                JSONObject()
                    .put("id", t.id)
                    .put("name", t.name)
                    .put("color", t.color)
                    .put("visible", t.visible)
                    // キー名は互換のため "weekly" のまま
                    .put("weekly", JSONArray().apply {
                        t.repeats.forEach { r ->
                            put(
                                JSONObject()
                                    .put("from", r.fromEpochDay)
                                    .put("days", r.repeat.days)
                                    .put("interval", r.repeat.intervalDays)
                            )
                        }
                    })
            )
        }
        return JSONObject()
            .put("version", 3)
            .put("nextId", data.nextId)
            .put("tags", tags)
            .put("assignments", dayMapToJson(data.assignments))
            .put("excluded", dayMapToJson(data.excluded))
    }

    internal fun dayMapToJson(map: Map<Long, Set<Long>>): JSONObject {
        val o = JSONObject()
        map.forEach { (day, ids) -> o.put(day.toString(), JSONArray(ids.toList())) }
        return o
    }

    internal fun dayMapFromJson(o: JSONObject?, tagIds: Set<Long>): Map<Long, Set<Long>> {
        val result = mutableMapOf<Long, Set<Long>>()
        if (o == null) return result
        o.keys().forEach { key ->
            val arr = o.getJSONArray(key)
            val ids = (0 until arr.length()).map { arr.getLong(it) }.filter { it in tagIds }.toSet()
            if (ids.isNotEmpty()) result[key.toLong()] = ids
        }
        return result
    }

    fun fromJson(json: JSONObject): AppData {
        val tagsJson = json.optJSONArray("tags") ?: JSONArray()
        val tags = (0 until tagsJson.length()).map { i ->
            val o = tagsJson.getJSONObject(i)
            Tag(
                id = o.getLong("id"),
                name = o.getString("name"),
                color = o.optInt("color", 0),
                visible = o.optBoolean("visible", true),
                repeats = o.optJSONArray("weekly")?.let { arr ->
                    (0 until arr.length()).map { j ->
                        val r = arr.getJSONObject(j)
                        RepeatRule(
                            r.getLong("from"),
                            Repeat(
                                days = r.optInt("days", 0) and 0x7F,
                                intervalDays = r.optInt("interval", 0).coerceAtLeast(0),
                            ),
                        )
                    }.sortedBy { it.fromEpochDay }
                }.orEmpty(),
            )
        }
        val tagIds = tags.map { it.id }.toSet()
        val maxId = tags.maxOfOrNull { it.id } ?: 0L
        return AppData(
            tags = tags,
            assignments = dayMapFromJson(json.optJSONObject("assignments"), tagIds),
            excluded = dayMapFromJson(json.optJSONObject("excluded"), tagIds),
            nextId = maxOf(json.optLong("nextId", 1L), maxId + 1),
        )
    }
}

/** スマホ ⇔ ウォッチ同期の取り決め */
object WearSync {
    /** スマホ → ウォッチ：データ（DataItem のパス、中身は "json" に AppDataJson） */
    const val PATH_DATA = "/himeguri/data"
    const val KEY_JSON = "json"

    /** ウォッチ → スマホ：付け外し（メッセージのパス、中身は "epochDay,tagId"） */
    const val PATH_TOGGLE = "/himeguri/toggle"

    /** ウォッチへ送る範囲（今日の前後）。ウォッチは今日しか使わないので小さく保つ */
    private const val DAYS_BEFORE = 7L
    private const val DAYS_AFTER = 60L

    /** ウォッチに送る分だけに絞ったデータ */
    fun trimmedForWatch(data: AppData, todayEpochDay: Long): AppData {
        val range = (todayEpochDay - DAYS_BEFORE)..(todayEpochDay + DAYS_AFTER)
        return data.copy(
            assignments = data.assignments.filterKeys { it in range },
            excluded = data.excluded.filterKeys { it in range },
        )
    }

    fun encodeToggle(epochDay: Long, tagId: Long): ByteArray = "$epochDay,$tagId".toByteArray()

    fun decodeToggle(bytes: ByteArray): Pair<Long, Long>? {
        val parts = String(bytes).split(",")
        if (parts.size != 2) return null
        val day = parts[0].toLongOrNull() ?: return null
        val tag = parts[1].toLongOrNull() ?: return null
        return day to tag
    }
}
