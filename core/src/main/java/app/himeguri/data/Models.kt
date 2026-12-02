package app.himeguri.data

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * 定期予定の中身。曜日指定（days）か、N日ごと（intervalDays）のどちらか。
 * days は曜日のビット集合（bit0=日, bit1=月, … bit6=土）。
 * どちらも 0 なら定期予定なし。
 */
data class Repeat(val days: Int = 0, val intervalDays: Int = 0) {
    val isNone: Boolean get() = days == 0 && intervalDays <= 0

    companion object {
        val NONE = Repeat()
        fun weekdays(days: Int) = Repeat(days = days and 0x7F)
        fun everyNDays(n: Int) = Repeat(intervalDays = n)
    }
}

/** 定期予定の設定。fromEpochDay の日から（次のルールの前日まで）有効。N日ごとは fromEpochDay が1回目。 */
data class RepeatRule(val fromEpochDay: Long, val repeat: Repeat)

/** 曜日 → days のビット位置（日曜=0） */
fun DayOfWeek.weekBit(): Int = 1 shl (value % 7)

/** タグ。visible=false のタグはカレンダーのマスにも選択パネルにも表示されない。 */
data class Tag(
    val id: Long,
    val name: String,
    val color: Int, // TagPalette のインデックス
    val visible: Boolean = true,
    /** 定期予定の履歴（fromEpochDay の昇順） */
    val repeats: List<RepeatRule> = emptyList(),
) {
    /** 今の定期予定 */
    val currentRepeat: Repeat get() = repeats.lastOrNull()?.repeat ?: Repeat.NONE

    /** その日が定期予定の対象か */
    fun isRepeatOn(date: LocalDate): Boolean {
        val day = date.toEpochDay()
        val rule = repeats.lastOrNull { it.fromEpochDay <= day } ?: return false
        val r = rule.repeat
        return when {
            r.intervalDays > 0 -> (day - rule.fromEpochDay) % r.intervalDays == 0L
            else -> r.days and date.dayOfWeek.weekBit() != 0
        }
    }

    /** 定期予定を today から repeat に変える（過去の設定は残す） */
    fun withRepeatFrom(today: Long, repeat: Repeat): Tag {
        val normalized = if (repeat.isNone) Repeat.NONE else repeat
        if (currentRepeat == normalized) return this
        // 今日以降に始まる設定は置き換える（同じ日に何度変えても1つになる）
        val kept = repeats.filter { it.fromEpochDay < today }
        val prev = kept.lastOrNull()?.repeat ?: Repeat.NONE
        val next = if (prev == normalized) kept else kept + RepeatRule(today, normalized)
        return copy(repeats = next)
    }
}

data class AppData(
    val tags: List<Tag> = emptyList(),
    /** epochDay -> その日だけ付けたタグIDの集合 */
    val assignments: Map<Long, Set<Long>> = emptyMap(),
    /** epochDay -> 定期予定だがその日だけ外したタグIDの集合 */
    val excluded: Map<Long, Set<Long>> = emptyMap(),
    val nextId: Long = 1L,
) {
    /** その日にタグが付いているか（その日だけの追加・定期予定・その日だけの除外を合成） */
    fun isTagOn(tag: Tag, date: LocalDate): Boolean {
        val day = date.toEpochDay()
        if (assignments[day]?.contains(tag.id) == true) return true
        return tag.isRepeatOn(date) && excluded[day]?.contains(tag.id) != true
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
        if (tag.isRepeatOn(date)) {
            if (on) removed = removed.with(day, tagId) // 定期予定の日：この日だけ外す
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
