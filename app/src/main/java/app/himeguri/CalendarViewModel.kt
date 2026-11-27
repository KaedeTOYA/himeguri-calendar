package app.himeguri

import androidx.lifecycle.ViewModel
import app.himeguri.data.AppData
import app.himeguri.data.AppRepository
import app.himeguri.data.Repeat
import app.himeguri.data.Tag
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

class CalendarViewModel : ViewModel() {
    val data: StateFlow<AppData> = AppRepository.data

    private fun modify(transform: (AppData) -> AppData) = AppRepository.modify(transform)

    private fun today(): Long = LocalDate.now().toEpochDay()

    fun addTag(name: String, color: Int, repeat: Repeat) = modify { d ->
        val tag = Tag(id = d.nextId, name = name.trim(), color = color)
            .withRepeatFrom(today(), repeat)
        d.copy(tags = d.tags + tag, nextId = d.nextId + 1)
    }

    fun updateTag(id: Long, name: String, color: Int, repeat: Repeat) = modify { d ->
        d.copy(tags = d.tags.map {
            if (it.id == id) it.copy(name = name.trim(), color = color).withRepeatFrom(today(), repeat)
            else it
        })
    }

    fun setTagVisible(id: Long, visible: Boolean) = modify { d ->
        d.copy(tags = d.tags.map { if (it.id == id) it.copy(visible = visible) else it })
    }

    /** タグの並び順を ids の順にする（カレンダー・パネル・ウィジェットもこの順で表示） */
    fun reorderTags(ids: List<Long>) = modify { d ->
        val byId = d.tags.associateBy { it.id }
        val head = ids.mapNotNull { byId[it] }
        d.copy(tags = head + d.tags.filter { it.id !in ids.toSet() })
    }

    fun deleteTag(id: Long) = modify { d -> d.withoutTag(id) }

    fun toggleTag(epochDay: Long, tagId: Long) = modify { d ->
        d.toggle(LocalDate.ofEpochDay(epochDay), tagId)
    }
}
