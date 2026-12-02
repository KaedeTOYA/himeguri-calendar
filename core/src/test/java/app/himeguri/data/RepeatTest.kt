package app.himeguri.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class RepeatTest {
    private val monThu = Repeat.weekdays(DayOfWeek.MONDAY.weekBit() or DayOfWeek.THURSDAY.weekBit())
    private val tueFri = Repeat.weekdays(DayOfWeek.TUESDAY.weekBit() or DayOfWeek.FRIDAY.weekBit())
    private fun d(s: String) = LocalDate.parse(s)
    private fun e(s: String) = d(s).toEpochDay()

    // ---- 曜日 ----

    @Test
    fun 曜日はオンにした日から適用され過去には付かない() {
        val tag = Tag(1, "ゴミ", 0).withRepeatFrom(e("2026-11-27"), monThu)
        assertFalse(tag.isRepeatOn(d("2026-11-23"))) // 過去の月曜
        assertTrue(tag.isRepeatOn(d("2026-11-30")))  // 次の月曜
        assertFalse(tag.isRepeatOn(d("2026-12-01"))) // 火曜
    }

    @Test
    fun 曜日を変えると変えた日以降だけ切り替わる() {
        val tag = Tag(1, "ゴミ", 0)
            .withRepeatFrom(e("2026-11-01"), monThu)
            .withRepeatFrom(e("2026-12-15"), tueFri)
        assertTrue(tag.isRepeatOn(d("2026-12-14")))  // 変更前の月曜
        assertTrue(tag.isRepeatOn(d("2026-12-15")))  // 変更日の火曜
        assertTrue(tag.isRepeatOn(d("2026-12-18")))  // 変更後の金曜
        assertFalse(tag.isRepeatOn(d("2026-12-21"))) // 変更後の月曜
        assertEquals(2, tag.repeats.size)
    }

    @Test
    fun 同じ日に何度変えても設定は1つ() {
        val tag = Tag(1, "ゴミ", 0)
            .withRepeatFrom(e("2026-11-01"), monThu)
            .withRepeatFrom(e("2026-12-15"), tueFri)
            .withRepeatFrom(e("2026-12-15"), monThu) // 元に戻した
        assertEquals(listOf(RepeatRule(e("2026-11-01"), monThu)), tag.repeats)
    }

    @Test
    fun オフにするとその日以降は付かない() {
        val tag = Tag(1, "ゴミ", 0)
            .withRepeatFrom(e("2026-11-01"), monThu)
            .withRepeatFrom(e("2026-12-15"), Repeat.NONE)
        assertTrue(tag.isRepeatOn(d("2026-12-14")))
        assertFalse(tag.isRepeatOn(d("2026-12-17")))
    }

    // ---- ◯日ごと ----

    @Test
    fun N日ごとは今日が1回目でそこからN日ごと() {
        val tag = Tag(1, "水やり", 0).withRepeatFrom(e("2026-11-27"), Repeat.everyNDays(3))
        assertFalse(tag.isRepeatOn(d("2026-11-24"))) // 過去には付かない
        assertTrue(tag.isRepeatOn(d("2026-11-27")))  // 今日 = 1回目
        assertFalse(tag.isRepeatOn(d("2026-11-28")))
        assertTrue(tag.isRepeatOn(d("2026-11-30")))  // 3日後
        assertTrue(tag.isRepeatOn(d("2026-12-03")))  // 6日後（月をまたぐ）
    }

    @Test
    fun 曜日からN日ごとに変えると変えた日から切り替わる() {
        val tag = Tag(1, "水やり", 0)
            .withRepeatFrom(e("2026-11-01"), monThu)
            .withRepeatFrom(e("2026-11-27"), Repeat.everyNDays(4))
        assertTrue(tag.isRepeatOn(d("2026-11-26")))  // 変更前の木曜
        assertTrue(tag.isRepeatOn(d("2026-11-27")))  // 変更日（1回目）
        assertFalse(tag.isRepeatOn(d("2026-11-30"))) // 変更後の月曜は付かない
        assertTrue(tag.isRepeatOn(d("2026-12-01")))  // 4日後
    }

    @Test
    fun N日ごとの日数を変えると今日が新しい1回目になる() {
        val tag = Tag(1, "水やり", 0)
            .withRepeatFrom(e("2026-11-01"), Repeat.everyNDays(4))
            .withRepeatFrom(e("2026-11-27"), Repeat.everyNDays(2))
        assertTrue(tag.isRepeatOn(d("2026-11-25")))  // 旧ルール（11/1から4日ごと）
        assertTrue(tag.isRepeatOn(d("2026-11-27")))
        assertTrue(tag.isRepeatOn(d("2026-11-29")))
        assertFalse(tag.isRepeatOn(d("2026-11-28")))
    }

    @Test
    fun 定期予定の日はタップでその日だけ外れ普通の日は付く() {
        val tag = Tag(1, "水やり", 0).withRepeatFrom(e("2026-11-27"), Repeat.everyNDays(3))
        var data = AppData(tags = listOf(tag))
        val on = d("2026-11-30")
        val off = d("2026-12-01")
        data = data.toggle(on, 1)
        assertFalse(data.isTagOn(tag, on))
        assertTrue(data.isTagOn(tag, d("2026-12-03"))) // 次の回は残る
        data = data.toggle(on, 1)
        assertTrue(data.isTagOn(tag, on))
        assertTrue(data.excluded.isEmpty())
        data = data.toggle(off, 1)
        assertTrue(data.isTagOn(tag, off))
    }
}
