package app.himeguri.data

import android.util.AtomicFile
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** 端末内の JSON ファイルにデータを保存する。 */
class AppDataStore(file: File) {
    private val atomicFile = AtomicFile(file)
    private val backupFile = File(file.parentFile, file.name + ".broken")

    fun load(): AppData {
        val text = try {
            String(atomicFile.readFully(), Charsets.UTF_8)
        } catch (e: FileNotFoundException) {
            return AppData()
        }
        return try {
            fromJson(JSONObject(text))
        } catch (e: Exception) {
            Log.e(TAG, "データの読み込みに失敗しました。退避して空で開始します", e)
            backupFile.writeText(text)
            AppData()
        }
    }

    @Synchronized
    fun save(data: AppData) {
        val out = atomicFile.startWrite()
        try {
            out.write(toJson(data).toString().toByteArray(Charsets.UTF_8))
            atomicFile.finishWrite(out)
        } catch (e: IOException) {
            atomicFile.failWrite(out)
            Log.e(TAG, "保存に失敗しました", e)
        }
    }

    /** バックアップ用の JSON 文字列にする */
    fun encode(data: AppData): String = toJson(data).toString(2)

    /** バックアップの JSON 文字列を読む。形式が違えば例外 */
    fun decode(text: String): AppData {
        val json = JSONObject(text)
        require(json.has("tags") && json.has("assignments")) { "ひめぐりカレンダーのデータではありません" }
        return fromJson(json)
    }

    private fun toJson(data: AppData): JSONObject {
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

    private fun dayMapToJson(map: Map<Long, Set<Long>>): JSONObject {
        val o = JSONObject()
        map.forEach { (day, ids) -> o.put(day.toString(), JSONArray(ids.toList())) }
        return o
    }

    private fun dayMapFromJson(o: JSONObject?, tagIds: Set<Long>): Map<Long, Set<Long>> {
        val result = mutableMapOf<Long, Set<Long>>()
        if (o == null) return result
        o.keys().forEach { key ->
            val arr = o.getJSONArray(key)
            val ids = (0 until arr.length()).map { arr.getLong(it) }.filter { it in tagIds }.toSet()
            if (ids.isNotEmpty()) result[key.toLong()] = ids
        }
        return result
    }

    private fun fromJson(json: JSONObject): AppData {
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

    private companion object {
        const val TAG = "AppDataStore"
    }
}
