package app.himeguri.data

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * 週次予定の設定。fromEpochDay の日から（次のルールの前日まで）有効。
 * days は曜日のビット集合（bit0=日, bit1=月, … bit6=土）。0 なら週次なし。
 */
data class WeeklyRule(val fromEpochDay: Long, val days: Int)

/** 曜日 → days のビット位置（日曜=0） */
fun DayOfWeek.weekBit(): Int = 1 shl (value % 7)

/** タグ。visible=false のタグはカレンダーのマスにも選択パネルにも表示されない。 */
data class Tag(
    val id: Long,
    val name: String,
    val color: Int, // TagPalette のインデックス
    val visible: Boolean = true,
    /** 週次予定の履歴（fromEpochDay の昇順） */
    val weekly: List<WeeklyRule> = emptyList(),
) {
    /** 今の週次設定（曜日ビット集合、なければ 0） */
    val currentWeeklyDays: Int get() = weekly.lastOrNull()?.days ?: 0

    /** その日が週次予定の対象か */
    fun isWeeklyOn(date: LocalDate): Boolean {
        val day = date.toEpochDay()
        val rule = weekly.lastOrNull { it.fromEpochDay <= day } ?: return false
        return rule.days and date.dayOfWeek.weekBit() != 0
    }

    /** 週次設定を today から days に変える（過去の設定は残す） */
    fun withWeeklyFrom(today: Long, days: Int): Tag {
        if (currentWeeklyDays == days) return this
        // 今日以降に始まる設定は置き換える（同じ日に何度変えても1つになる）
        val kept = weekly.filter { it.fromEpochDay < today }
        val prevDays = kept.lastOrNull()?.days ?: 0
        val next = if (prevDays == days) kept else kept + WeeklyRule(today, days)
        return copy(weekly = next)
    }
}

data class AppData(
    val tags: List<Tag> = emptyList(),
    /** epochDay -> その日だけ付けたタグIDの集合 */
    val assignments: Map<Long, Set<Long>> = emptyMap(),
    /** epochDay -> 週次予定だがその日だけ外したタグIDの集合 */
    val excluded: Map<Long, Set<Long>> = emptyMap(),
    val nextId: Long = 1L,
) {
    /** その日にタグが付いているか（その日だけの追加・週次・その日だけの除外を合成） */
    fun isTagOn(tag: Tag, date: LocalDate): Boolean {
        val day = date.toEpochDay()
        if (assignments[day]?.contains(tag.id) == true) return true
        return tag.isWeeklyOn(date) && excluded[day]?.contains(tag.id) != true
    }

    /** その日に付いているタグ（tags の並び順） */
    fun tagsOn(date: LocalDate, tags: List<Tag>): List<Tag> = tags.filter { isTagOn(it, date) }

    /** その日のタグを付け外しする */
    fun toggle(date: LocalDate, tagId: Long): AppData {
        val tag = tags.firstOrNull { it.id == tagId } ?: return this
        val day = date.toEpochDay()
        val on = isTagOn(tag, date)
        var added = assignments.without(day, tagId)
        var removed = excluded.without(day, tagId)
        if (tag.isWeeklyOn(date)) {
            if (on) removed = removed.with(day, tagId) // 週次の日：この日だけ外す
        } else {
            if (!on) added = added.with(day, tagId) // 普通の日：この日だけ付ける
        }
        return copy(assignments = added, excluded = removed)
    }

    fun withoutTag(tagId: Long): AppData = copy(
        tags = tags.filterNot { it.id == tagId },
        assignments = assignments.withoutTag(tagId),
        excluded = excluded.withoutTag(tagId),
    )
}

private fun Map<Long, Set<Long>>.with(day: Long, id: Long): Map<Long, Set<Long>> =
    this + (day to (this[day].orEmpty() + id))

private fun Map<Long, Set<Long>>.without(day: Long, id: Long): Map<Long, Set<Long>> {
    val cur = this[day] ?: return this
    val next = cur - id
    return if (next.isEmpty()) this - day else this + (day to next)
}

private fun Map<Long, Set<Long>>.withoutTag(id: Long): Map<Long, Set<Long>> =
    mapValues { (_, ids) -> ids - id }.filterValues { it.isNotEmpty() }
