package com.flashlightpro.app

import com.flashlightpro.app.torch.LightMode
import com.flashlightpro.app.torch.TorchEngine
import com.flashlightpro.app.torch.TorchError
import com.flashlightpro.app.torch.TorchException
import com.flashlightpro.app.torch.TorchHardware
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TorchEngineTest {

    private data class Call(val time: Long, val on: Boolean, val strength: Int)

    private class FakeTorch(
        private val now: () -> Long,
        override val hasFlash: Boolean = true,
        override val maxStrength: Int = 5,
    ) : TorchHardware {
        override val defaultStrength = 3
        val calls = mutableListOf<Call>()
        var failure: TorchError? = null
        var lit = false
            private set
        lateinit var listener: TorchHardware.Listener

        override fun setTorch(on: Boolean, strength: Int) {
            failure?.let { throw TorchException(it) }
            calls += Call(now(), on, strength)
            change(on)
        }

        override fun observe(listener: TorchHardware.Listener) {
            this.listener = listener
        }

        /** Mimics the system callback, including changes made by other apps. */
        fun change(on: Boolean) {
            if (on == lit) return
            lit = on
            val delayed = held
            if (delayed != null) delayed += on else if (::listener.isInitialized) listener.onTorchChanged(on)
        }

        private var held: MutableList<Boolean>? = null

        /** Simulates a busy main thread delivering callbacks late. */
        fun holdCallbacks() {
            held = mutableListOf()
        }

        fun releaseCallbacks() {
            val delayed = held.orEmpty()
            held = null
            delayed.forEach(listener::onTorchChanged)
        }
    }

    private fun TestScope.engine(
        hasFlash: Boolean = true,
        mode: LightMode = LightMode.TORCH,
    ): Pair<TorchEngine, FakeTorch> {
        val torch = FakeTorch({ currentTime }, hasFlash)
        val engine = TorchEngine(
            hardware = torch,
            scope = backgroundScope,
            clock = { currentTime },
            initialMode = mode,
        )
        runCurrent()
        return engine to torch
    }

    @Test
    fun startingTheAppDoesNotTouchTheFlash() = runTest {
        val (_, torch) = engine()
        advanceTimeBy(5_000)
        assertTrue(torch.calls.isEmpty())
    }

    @Test
    fun toggleTurnsTheFlashOnAndOff() = runTest {
        val (engine, torch) = engine()
        engine.toggle()
        runCurrent()
        assertTrue(torch.lit)
        assertTrue(engine.state.value.isOn)

        engine.toggle()
        runCurrent()
        assertFalse(torch.lit)
        assertFalse(engine.state.value.isOn)
    }

    @Test
    fun rapidTogglingSettlesOnTheLastRequest() = runTest {
        val (engine, torch) = engine()
        repeat(101) { engine.toggle() }
        advanceTimeBy(1_000)
        assertTrue(engine.state.value.isOn)
        assertTrue(torch.lit)

        repeat(100) {
            engine.toggle()
            runCurrent()
        }
        advanceTimeBy(1_000)
        assertTrue(engine.state.value.isOn)
        assertTrue(torch.lit)
    }

    @Test
    fun sosFollowsMorseTimingAndRepeats() = runTest {
        val (engine, torch) = engine(mode = LightMode.SOS)
        engine.turnOn()
        // One full message is 34 units of 200 ms.
        advanceTimeBy(6_800 + 1)

        val start = torch.calls.first().time
        val observed = torch.calls.take(19).map { (it.time - start) to it.on }
        val units = listOf(1, 1, 1, 1, 1, 3, 3, 1, 3, 1, 3, 3, 1, 1, 1, 1, 1, 7)
        var time = 0L
        val expected = units.mapIndexed { index, length ->
            (time to (index % 2 == 0)).also { time += length * 200L }
        } + (time to true)
        assertEquals(expected, observed)
    }

    @Test
    fun strobeRunsAtTheChosenFrequency() = runTest {
        val (engine, torch) = engine(mode = LightMode.STROBE)
        engine.setStrobeHz(10)
        engine.turnOn()
        advanceTimeBy(1_000)
        assertEquals(10, torch.calls.count { it.on })
    }

    @Test
    fun strobeFrequencyIsClamped() = runTest {
        val (engine, torch) = engine(mode = LightMode.STROBE)
        engine.setStrobeHz(1_000)
        engine.turnOn()
        advanceTimeBy(1_000)
        assertTrue(torch.calls.count { it.on } <= TorchEngine.MAX_STROBE_HZ + 1)
    }

    @Test
    fun changingModeStopsTheStrobe() = runTest {
        val (engine, torch) = engine(mode = LightMode.STROBE)
        engine.turnOn()
        advanceTimeBy(750)
        engine.selectMode(LightMode.TORCH)
        runCurrent()
        val callsAfterStop = torch.calls.size
        advanceTimeBy(5_000)

        assertFalse(torch.lit)
        assertFalse(engine.state.value.isOn)
        assertEquals(callsAfterStop, torch.calls.size)
    }

    @Test
    fun leavingTheAppStopsSos() = runTest {
        val (engine, torch) = engine(mode = LightMode.SOS)
        engine.turnOn()
        advanceTimeBy(900)
        engine.onAppBackgrounded(keepSteadyLight = true)
        runCurrent()
        val calls = torch.calls.size
        advanceTimeBy(10_000)

        assertFalse(torch.lit)
        assertEquals(calls, torch.calls.size)
    }

    @Test
    fun steadyLightFollowsTheBackgroundPreference() = runTest {
        val (engine, torch) = engine()
        engine.turnOn()
        runCurrent()
        engine.onAppBackgrounded(keepSteadyLight = true)
        advanceTimeBy(1_000)
        assertTrue(torch.lit)

        engine.onAppBackgrounded(keepSteadyLight = false)
        runCurrent()
        assertFalse(torch.lit)
    }

    @Test
    fun cameraInUseIsReportedAndLeavesTheLightOff() = runTest {
        val (engine, torch) = engine()
        torch.failure = TorchError.CAMERA_IN_USE
        engine.turnOn()
        advanceTimeBy(1_000)

        assertFalse(engine.state.value.isOn)
        assertEquals(TorchError.CAMERA_IN_USE, engine.state.value.error)

        torch.failure = null
        engine.turnOn()
        runCurrent()
        assertTrue(torch.lit)
        assertNull(engine.state.value.error)
    }

    @Test
    fun failureDuringStrobeStopsIt() = runTest {
        val (engine, torch) = engine(mode = LightMode.STROBE)
        engine.turnOn()
        advanceTimeBy(500)
        torch.failure = TorchError.HARDWARE
        advanceTimeBy(1_000)

        assertFalse(engine.state.value.isOn)
        assertEquals(TorchError.HARDWARE, engine.state.value.error)
    }

    @Test
    fun cameraTakenByAnotherAppTurnsTheLightOff() = runTest {
        val (engine, torch) = engine()
        engine.turnOn()
        runCurrent()
        // While another app holds the camera, every torch call fails.
        torch.failure = TorchError.CAMERA_IN_USE
        torch.listener.onTorchUnavailable()
        advanceTimeBy(1_000)

        assertFalse(engine.state.value.isOn)
        assertEquals(TorchError.CAMERA_IN_USE, engine.state.value.error)

        // The error clears once the system reports the torch as usable again.
        torch.failure = null
        torch.listener.onTorchChanged(false)
        assertNull(engine.state.value.error)
    }

    @Test
    fun switchingOffElsewhereIsReflected() = runTest {
        val (engine, torch) = engine()
        engine.turnOn()
        advanceTimeBy(1_000)
        torch.change(false)
        advanceTimeBy(TorchEngine.SETTLE_MILLIS + 1)
        assertFalse(engine.state.value.isOn)

        engine.turnOn()
        runCurrent()
        assertTrue(torch.lit)
    }

    @Test
    fun switchingOnElsewhereIsReflected() = runTest {
        val (engine, torch) = engine()
        torch.change(true)
        advanceTimeBy(TorchEngine.SETTLE_MILLIS + 1)
        assertTrue(engine.state.value.isOn)

        engine.toggle()
        runCurrent()
        assertFalse(torch.lit)
    }

    @Test
    fun aLateCallbackDoesNotOverrideANewerTap() = runTest {
        val (engine, torch) = engine()
        engine.turnOn()
        advanceTimeBy(2_000)
        engine.turnOff()
        // Turn on again just before the "off" report would be treated as settled.
        advanceTimeBy(TorchEngine.SETTLE_MILLIS - 1)
        torch.holdCallbacks()
        engine.turnOn()
        advanceTimeBy(500)
        torch.releaseCallbacks()
        advanceTimeBy(3_000)

        assertTrue(engine.state.value.isOn)
        assertTrue(torch.lit)
    }

    @Test
    fun aSlowColdStartKeepsTheLightOn() = runTest {
        val (engine, torch) = engine()
        // The first confirmation can arrive seconds later while the first frame is drawn.
        torch.holdCallbacks()
        engine.turnOn()
        advanceTimeBy(5_000)
        assertTrue(engine.state.value.isOn)
        assertTrue(torch.lit)

        torch.releaseCallbacks()
        advanceTimeBy(5_000)
        assertTrue(engine.state.value.isOn)
        assertTrue(torch.lit)
    }

    @Test
    fun brightnessChangeAppliesWhileLit() = runTest {
        val (engine, torch) = engine()
        engine.turnOn()
        runCurrent()
        engine.setStrength(5)
        runCurrent()

        assertEquals(5, torch.calls.last().strength)
        assertTrue(torch.calls.all { it.on })
    }

    @Test
    fun withoutAFlashOnlyScreenLightWorks() = runTest {
        val (engine, torch) = engine(hasFlash = false)
        assertEquals(LightMode.SCREEN, engine.state.value.mode)
        engine.selectMode(LightMode.TORCH)
        engine.turnOn()
        assertFalse(engine.state.value.isOn)

        engine.selectMode(LightMode.SCREEN)
        engine.turnOn()
        assertTrue(engine.state.value.isOn)
        engine.turnOff()
        runCurrent()
        assertTrue(torch.calls.isEmpty())
    }
}
