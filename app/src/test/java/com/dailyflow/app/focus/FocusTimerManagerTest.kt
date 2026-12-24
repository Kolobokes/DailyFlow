package com.dailyflow.app.focus

import com.dailyflow.app.data.model.Category
import com.dailyflow.app.data.model.Task
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class FocusTimerManagerTest {

    private class FakeServiceController : FocusServiceController {
        var syncCount = 0
        var completedCount = 0
        var stopCount = 0

        override fun syncOngoingService(state: FocusSessionState) {
            syncCount++
        }

        override fun notifyCompleted(state: FocusSessionState) {
            completedCount++
        }

        override fun stopService() {
            stopCount++
        }
    }

    private fun sampleTask(durationMinutes: Long = 45L): Task = Task(
        id = "task-1",
        title = "Deep Work",
        startDateTime = LocalDateTime.of(2026, 12, 24, 10, 0),
        endDateTime = LocalDateTime.of(2026, 12, 24, 10, 0).plusMinutes(durationMinutes)
    )

    @Test
    fun prepareTask_usesPlannedDurationWhenInValidRange() {
        val controller = FakeServiceController()
        var now = 1_000L
        val manager = FocusTimerManager(
            controller = controller,
            clockMillis = { now },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            autoTick = false
        )

        manager.prepareTask(
            task = sampleTask(durationMinutes = 45L),
            category = Category(id = "c1", name = "Work", color = "#4F6AF5", icon = "work")
        )

        val state = manager.state.value
        assertEquals("task-1", state.taskId)
        assertEquals(45 * 60, state.totalSeconds)
        assertEquals(45 * 60, state.remainingSeconds)
        assertEquals("45:00", state.formattedRemainingTime)
        assertEquals(FocusStatus.IDLE, state.status)
    }

    @Test
    fun startTickPauseAddMinutesAndComplete_transitionsCleanly() {
        val controller = FakeServiceController()
        var now = 10_000L
        val manager = FocusTimerManager(
            controller = controller,
            clockMillis = { now },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            autoTick = false
        )

        manager.prepareTask(sampleTask(durationMinutes = 10L), null)
        manager.startOrResume()
        assertEquals(FocusStatus.RUNNING, manager.state.value.status)
        assertTrue(manager.state.value.isActiveSession)

        // Advance 2 minutes
        now += 120_000L
        manager.tickOnce()
        assertEquals(8 * 60, manager.state.value.remainingSeconds)
        assertEquals("08:00", manager.state.value.formattedRemainingTime)

        // Pause
        manager.pause()
        assertEquals(FocusStatus.PAUSED, manager.state.value.status)
        assertTrue(manager.state.value.isActiveSession)

        // Add 5 minutes while paused
        manager.addMinutes(5)
        assertEquals(15 * 60, manager.state.value.totalSeconds)
        assertEquals(13 * 60, manager.state.value.remainingSeconds)

        // Resume and run past end
        manager.startOrResume()
        now += 13 * 60_000L + 500L
        manager.tickOnce()

        assertEquals(FocusStatus.COMPLETED, manager.state.value.status)
        assertEquals(0, manager.state.value.remainingSeconds)
        assertEquals(1f, manager.state.value.progressFraction, 0.001f)
        assertEquals(1, controller.completedCount)
        assertFalse(manager.state.value.isActiveSession)
    }

    @Test
    fun selectPresetAndStop_resetsSessionAndStopsService() {
        val controller = FakeServiceController()
        val manager = FocusTimerManager(
            controller = controller,
            clockMillis = { 0L },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            autoTick = false
        )

        manager.prepareTask(sampleTask(60L), null)
        manager.startOrResume()
        manager.selectPresetMinutes(25)

        assertEquals(FocusStatus.IDLE, manager.state.value.status)
        assertEquals(25 * 60, manager.state.value.totalSeconds)
        assertEquals(1, controller.stopCount)

        manager.stop()
        assertEquals(null, manager.state.value.taskId)
        assertEquals(2, controller.stopCount)
    }
}
