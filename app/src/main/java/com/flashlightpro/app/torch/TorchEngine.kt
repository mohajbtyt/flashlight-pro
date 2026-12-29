package com.flashlightpro.app.torch

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LightMode { TORCH, SOS, STROBE, SCREEN }

data class TorchState(
    val mode: LightMode,
    val isOn: Boolean,
    val hasFlash: Boolean,
    val maxStrength: Int,
    val defaultStrength: Int,
    val error: TorchError? = null,
)

/**
 * Owns every flash operation.
 *
 * Callers only publish the command they want. A single collector executes commands with
 * `collectLatest`, so the previous operation (including a running SOS or strobe loop) is
 * fully cancelled before the next one starts and two operations can never overlap.
 *
 * [scope] must run on a single-threaded dispatcher.
 */
class TorchEngine(
    private val hardware: TorchHardware,
    scope: CoroutineScope,
    private val clock: () -> Long,
    initialMode: LightMode = LightMode.TORCH,
    initialStrength: Int = 0,
    initialStrobeHz: Int = DEFAULT_STROBE_HZ,
) {
    private sealed interface Command {
        data object Off : Command
        data class Steady(val strength: Int) : Command
        data object Sos : Command
        data object Strobe : Command
    }

    // null until the user first acts, so that starting the app never switches off
    // a torch that was already on (for example from Quick Settings).
    private val command = MutableStateFlow<Command?>(null)
    private val hardwareOn = MutableStateFlow(false)

    @Volatile private var strength = initialStrength
    @Volatile private var strobeHz = initialStrobeHz.coerceIn(MIN_STROBE_HZ, MAX_STROBE_HZ)

    private val _state = MutableStateFlow(
        TorchState(
            // Without a flash, open on the one mode that still works.
            mode = if (hardware.hasFlash) initialMode else LightMode.SCREEN,
            isOn = false,
            hasFlash = hardware.hasFlash,
            maxStrength = hardware.maxStrength,
            defaultStrength = hardware.defaultStrength,
        ),
    )
    val state: StateFlow<TorchState> = _state.asStateFlow()

    init {
        if (hardware.hasFlash) {
            scope.launch { command.filterNotNull().collectLatest(::execute) }
            // A new command restarts the settle period, so that a late callback for an
            // earlier command can never override a newer one.
            scope.launch {
                combine(hardwareOn, command) { enabled, active -> enabled to active }
                    .drop(1)
                    .collectLatest { (enabled, active) -> syncWithHardware(enabled, active) }
            }
            hardware.observe(
                object : TorchHardware.Listener {
                    override fun onTorchChanged(enabled: Boolean) {
                        hardwareOn.value = enabled
                        _state.update {
                            if (it.error == TorchError.CAMERA_IN_USE) it.copy(error = null) else it
                        }
                    }

                    override fun onTorchUnavailable() = handleUnavailable()
                },
            )
        }
    }

    fun toggle() = if (_state.value.isOn) turnOff() else turnOn()

    fun turnOn() {
        val current = _state.value
        if (current.mode != LightMode.SCREEN && !current.hasFlash) return
        _state.update { it.copy(isOn = true, error = null) }
        commandFor(current.mode)?.let { command.value = it }
    }

    fun turnOff() {
        val mode = _state.value.mode
        _state.update { it.copy(isOn = false) }
        if (mode != LightMode.SCREEN && command.value != null) command.value = Command.Off
    }

    /** Changing mode always switches the light off first, so a strobe never starts by surprise. */
    fun selectMode(mode: LightMode) {
        if (mode == _state.value.mode) return
        if (_state.value.isOn) turnOff()
        _state.update { it.copy(mode = mode, error = null) }
    }

    fun setStrength(value: Int) {
        strength = value
        val current = _state.value
        if (current.isOn && current.mode == LightMode.TORCH) command.value = Command.Steady(value)
    }

    /** Picked up by a running strobe on its next flash. */
    fun setStrobeHz(value: Int) {
        strobeHz = value.coerceIn(MIN_STROBE_HZ, MAX_STROBE_HZ)
    }

    /** The app is no longer visible. Flashing patterns always stop. */
    fun onAppBackgrounded(keepSteadyLight: Boolean) {
        val current = _state.value
        if (!current.isOn) return
        val steady = current.mode == LightMode.TORCH || current.mode == LightMode.SCREEN
        if (!steady || !keepSteadyLight) turnOff()
    }

    private fun commandFor(mode: LightMode): Command? = when (mode) {
        LightMode.TORCH -> Command.Steady(strength)
        LightMode.SOS -> Command.Sos
        LightMode.STROBE -> Command.Strobe
        LightMode.SCREEN -> null
    }

    private suspend fun execute(next: Command) {
        try {
            when (next) {
                Command.Off -> switchOffQuietly()
                is Command.Steady -> hardware.setTorch(true, next.strength)
                Command.Sos -> runSos()
                Command.Strobe -> runStrobe()
            }
        } catch (e: TorchException) {
            // Ignore the failure if the user has already asked for something else.
            if (command.compareAndSet(next, Command.Off)) {
                _state.update { it.copy(isOn = false, error = e.error) }
            }
        }
    }

    private suspend fun runSos() {
        val timer = Timer()
        try {
            while (true) {
                for (step in SosPattern.steps) {
                    hardware.setTorch(step.on, strength)
                    timer.pause(step.durationMillis)
                }
            }
        } finally {
            switchOffQuietly()
        }
    }

    private suspend fun runStrobe() {
        val timer = Timer()
        var lit = false
        try {
            while (true) {
                lit = !lit
                hardware.setTorch(lit, strength)
                timer.pause(500L / strobeHz)
            }
        } finally {
            switchOffQuietly()
        }
    }

    private fun switchOffQuietly() {
        try {
            hardware.setTorch(false)
        } catch (_: TorchException) {
            // Nothing to recover: the camera is gone or owned by another app.
        }
    }

    /** Schedules against absolute deadlines so slow camera calls do not accumulate drift. */
    private inner class Timer {
        private var deadline = clock()

        suspend fun pause(millis: Long) {
            deadline += millis
            var wait = deadline - clock()
            if (wait < MIN_PAUSE_MILLIS) {
                // The hardware cannot keep up. Always suspend so the loop stays cancellable.
                wait = MIN_PAUSE_MILLIS
                deadline = clock() + wait
            }
            delay(wait)
        }
    }

    private suspend fun syncWithHardware(enabled: Boolean, observed: Command?) {
        // Callbacks trail our own calls; act only on a state that has settled.
        delay(SETTLE_MILLIS)
        // The user may have acted during the wait, before the restart reached us.
        if (command.value != observed) return
        if (!enabled && observed is Command.Steady) {
            // Switched off elsewhere, for example from Quick Settings.
            if (command.compareAndSet(observed, Command.Off)) _state.update { it.copy(isOn = false) }
        } else if (enabled && (observed == null || observed == Command.Off)) {
            // Switched on elsewhere: reflect it so the button can turn it off.
            val current = _state.value
            if (!current.isOn && current.mode == LightMode.TORCH &&
                command.compareAndSet(observed, Command.Steady(strength))
            ) {
                _state.update { it.copy(isOn = true, error = null) }
            }
        }
    }

    private fun handleUnavailable() {
        // An unavailable torch is dark. Recording that also cancels any pending "it is on" sync.
        hardwareOn.value = false
        val current = _state.value
        if (current.isOn && current.mode != LightMode.SCREEN) {
            _state.update { it.copy(isOn = false, error = TorchError.CAMERA_IN_USE) }
            command.value = Command.Off
        }
    }

    companion object {
        const val MIN_STROBE_HZ = 1
        const val MAX_STROBE_HZ = 15
        const val DEFAULT_STROBE_HZ = 5
        const val SETTLE_MILLIS = 1_000L
        private const val MIN_PAUSE_MILLIS = 10L
    }
}
