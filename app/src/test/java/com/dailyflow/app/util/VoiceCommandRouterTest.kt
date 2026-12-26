package com.dailyflow.app.util

import com.dailyflow.app.data.model.Priority
import com.dailyflow.app.data.model.Task
import com.dailyflow.app.data.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class VoiceCommandRouterTest {

    private val refNow = LocalDateTime.of(2026, 12, 26, 12, 0)

    private fun task(id: String, title: String, status: TaskStatus = TaskStatus.PENDING): Task =
        Task(id = id, title = title, status = status)

    @Test
    fun parseCommand_completeTaskRussianAndFuzzyCaseMatching() {
        val cmd = VoiceCommandRouter.parseCommand("Выполни задачу пробежку", refNow)
        assertTrue(cmd is VoiceCommand.CompleteTask)
        val query = (cmd as VoiceCommand.CompleteTask).query

        val tasks = listOf(
            task("1", "Утренняя пробежка"),
            task("2", "Созвон по релизу")
        )
        val matches = VoiceCommandRouter.findMatchingTasks(query, tasks)

        assertEquals(1, matches.size)
        assertEquals("1", matches.first().id)
    }

    @Test
    fun parseCommand_startFocusRussian() {
        val cmd = VoiceCommandRouter.parseCommand("Запусти фокус на дизайн", refNow)
        assertTrue(cmd is VoiceCommand.StartFocus)
        val query = (cmd as VoiceCommand.StartFocus).query

        val tasks = listOf(
            task("1", "Дизайн-система DailyFlow"),
            task("2", "Обед")
        )
        val matches = VoiceCommandRouter.findMatchingTasks(query, tasks)

        assertEquals(1, matches.size)
        assertEquals("1", matches.first().id)
    }

    @Test
    fun parseCommand_shiftSchedule() {
        val cmd = VoiceCommandRouter.parseCommand("Сдвинь расписание на 30 минут", refNow)
        assertTrue(cmd is VoiceCommand.ShiftSchedule)
        assertEquals(30, (cmd as VoiceCommand.ShiftSchedule).shiftMinutes)
    }

    @Test
    fun parseCommand_rescheduleToTomorrow() {
        val cmd = VoiceCommandRouter.parseCommand("Перенеси созвон на завтра", refNow)
        assertTrue(cmd is VoiceCommand.RescheduleTomorrow)
        assertEquals("созвон", (cmd as VoiceCommand.RescheduleTomorrow).query)
    }

    @Test
    fun parseCommand_createNoteChecklist() {
        val cmd = VoiceCommandRouter.parseCommand("Чек-лист покупки молоко хлеб", refNow)
        assertTrue(cmd is VoiceCommand.CreateNote)
        val noteCmd = cmd as VoiceCommand.CreateNote
        assertTrue(noteCmd.isChecklist)
        assertEquals("покупки молоко хлеб", noteCmd.parsedNote.title)
    }

    @Test
    fun parseCommand_createTaskWithSpokenTimeAndPriority() {
        val cmd = VoiceCommandRouter.parseCommand(
            "Создай задачу срочно позвонить врачу завтра в 7 вечера",
            refNow
        )
        assertTrue(cmd is VoiceCommand.CreateTask)
        val parsed = (cmd as VoiceCommand.CreateTask).parsedTask
        assertEquals("позвонить врачу", parsed.title)
        assertEquals(Priority.HIGH, parsed.priority)
        assertEquals(LocalDateTime.of(2026, 12, 27, 19, 0), parsed.dateTime)
    }

    @Test
    fun findMatchingTasks_returnsMultipleWhenAmbiguous() {
        val tasks = listOf(
            task("1", "Созвон с командой"),
            task("2", "Созвон с клиентом"),
            task("3", "Купить кофе")
        )
        val matches = VoiceCommandRouter.findMatchingTasks("созвон", tasks)

        assertEquals(2, matches.size)
    }

    @Test
    fun parseTaskFromVoice_separatesSpokenTitleAndDescriptionInRussian() {
        val parsed1 = VoiceParser.parseTaskFromVoice(
            "Создай задачу в названии укажи Встреча с Анной а в описании отметь обсудить дизайн и сроки завтра в 15:00",
            refNow
        )
        assertEquals("Встреча с Анной", parsed1.title)
        assertEquals("обсудить дизайн и сроки", parsed1.description)
        assertEquals(LocalDateTime.of(2026, 12, 27, 15, 0), parsed1.dateTime)

        val parsed2 = VoiceParser.parseTaskFromVoice(
            "Купить продукты описание молоко хлеб и сыр",
            refNow
        )
        assertEquals("Купить продукты", parsed2.title)
        assertEquals("молоко хлеб и сыр", parsed2.description)
    }

    @Test
    fun parseTaskFromVoice_separatesSpokenTitleAndDescriptionInEnglish() {
        val parsed = VoiceParser.parseTaskFromVoice(
            "Add task title Team sync description prepare release slides tomorrow at 10 am",
            refNow
        )
        assertEquals("Team sync", parsed.title)
        assertEquals("prepare release slides", parsed.description)
        assertEquals(LocalDateTime.of(2026, 12, 27, 10, 0), parsed.dateTime)
    }
}
