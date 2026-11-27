package app.himeguri.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class WeeklyTest {
    private val monThu = DayOfWeek.MONDAY.weekBit() or DayOfWeek.THURSDAY.weekBit()
    private val tueFri = DayOfWeek.TUESDAY.weekBit() or DayOfWeek.FRIDAY.weekBit()
    private fun d(s: String) = LocalDate.parse(s)

    @Test
    fun 週次はオンにした日から適用され過去には付かない() {
        val tag = Tag(1, "ゴミ", 0).withWeeklyFrom(d("2026-11-27").toEpochDay(), monThu)
        assertFalse(tag.isWeeklyOn(d("2026-11-23"))) // 過去の月曜
        assertTrue(tag.isWeeklyOn(d("2026-11-30")))  // 次の月曜
        assertFalse(tag.isWeeklyOn(d("2026-12-01"))) // 火曜
    }

    @Test
    fun 曜日を変えると変えた日以降だけ切り替わる() {
        val tag = Tag(1, "ゴミ", 0)
            .withWeeklyFrom(d("2026-11-01").toEpochDay(), monThu)
            .withWeeklyFrom(d("2026-12-15").toEpochDay(), tueFri)
        assertTrue(tag.isWeeklyOn(d("2026-12-14")))  // 変更前の月曜
        assertTrue(tag.isWeeklyOn(d("2026-12-15")))  // 変更日の火曜
        assertTrue(tag.isWeeklyOn(d("2026-12-18")))  // 変更後の金曜
        assertFalse(tag.isWeeklyOn(d("2026-12-21"))) // 変更後の月曜
        assertEquals(2, tag.weekly.size)
    }

    @Test
    fun 同じ日に何度変えても設定は1つ() {
        val day = d("2026-12-15").toEpochDay()
        val tag = Tag(1, "ゴミ", 0)
            .withWeeklyFrom(d("2026-11-01").toEpochDay(), monThu)
            .withWeeklyFrom(day, tueFri)
            .withWeeklyFrom(day, monThu) // 元に戻した
        assertEquals(listOf(WeeklyRule(d("2026-11-01").toEpochDay(), monThu)), tag.weekly)
    }

    @Test
    fun オフにするとその日以降は付かない() {
        val tag = Tag(1, "ゴミ", 0)
            .withWeeklyFrom(d("2026-11-01").toEpochDay(), monThu)
            .withWeeklyFrom(d("2026-12-15").toEpochDay(), 0)
        assertTrue(tag.isWeeklyOn(d("2026-12-14")))
        assertFalse(tag.isWeeklyOn(d("2026-12-17")))
    }

    @Test
    fun 週次の日はタップでその日だけ外れ普通の日は付く() {
        val tag = Tag(1, "ゴミ", 0).withWeeklyFrom(d("2026-11-01").toEpochDay(), monThu)
        var data = AppData(tags = listOf(tag))
        val mon = d("2026-12-07")
        val tue = d("2026-12-08")
        assertTrue(data.isTagOn(tag, mon))
        data = data.toggle(mon, 1)
        assertFalse(data.isTagOn(tag, mon))
        assertTrue(data.isTagOn(tag, d("2026-12-14"))) // 他の月曜は残る
        data = data.toggle(mon, 1)
        assertTrue(data.isTagOn(tag, mon))
        assertTrue(data.excluded.isEmpty())
        data = data.toggle(tue, 1)
        assertTrue(data.isTagOn(tag, tue))
        data = data.toggle(tue, 1)
        assertFalse(data.isTagOn(tag, tue))
        assertTrue(data.assignments.isEmpty())
    }
}
