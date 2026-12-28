package com.flashlightpro.app.torch

/** One stretch of the flash being lit or dark. */
data class FlashStep(val on: Boolean, val durationMillis: Long)

/**
 * SOS with standard Morse timing: dot = 1 unit, dash = 3, gap inside a letter = 1,
 * gap between letters = 3, gap before the message repeats = 7.
 */
object SosPattern {
    const val UNIT_MILLIS = 200L

    private val letters = listOf("...", "---", "...")

    val steps: List<FlashStep> = buildList {
        letters.forEachIndexed { letterIndex, letter ->
            letter.forEachIndexed { symbolIndex, symbol ->
                add(FlashStep(on = true, durationMillis = UNIT_MILLIS * if (symbol == '.') 1 else 3))
                val gapUnits = when {
                    symbolIndex < letter.lastIndex -> 1
                    letterIndex < letters.lastIndex -> 3
                    else -> 7
                }
                add(FlashStep(on = false, durationMillis = UNIT_MILLIS * gapUnits))
            }
        }
    }
}
