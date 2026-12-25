package com.sosauce.lounge.features.terminal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.connectbot.terminal.VTermKey

const val NO_MODIFIERS = 0
const val SHIFT_MODIFIER = 1
const val ALT_MODIFIER = 2
const val CTRL_MODIFIER = 4

class TerminalKeyboard(
    private val dispatchKey: (modifiers: Int, key: Int) -> Unit,
    private val dispatchCharacter: (modifiers: Int, codePoint: Int) -> Unit
) {
    var isCtrlActive by mutableStateOf(false)

    private var composingText = ""

    fun press(key: Int, modifiers: Int = NO_MODIFIERS) {
        composingText = ""
        dispatchKey(modifiers or takeCtrl(), key)
    }

    fun type(codePoint: Int, modifiers: Int = NO_MODIFIERS) {
        composingText = ""
        dispatchCharacter(modifiers or takeCtrl(), codePoint)
    }

    fun compose(text: String) {
        val kept = composingText.commonPrefixWith(text)
        val removed = composingText.removePrefix(kept)
        repeat(removed.codePointCount(0, removed.length)) { press(VTermKey.BACKSPACE) }
        text.removePrefix(kept).codePoints().forEach { codePoint ->
            if (codePoint == '\n'.code) press(VTermKey.ENTER) else type(codePoint)
        }
        composingText = text
    }

    fun commit(text: String) {
        compose(text)
        finishComposing()
    }

    fun finishComposing() {
        composingText = ""
    }

    private fun takeCtrl(): Int {
        val modifier = if (isCtrlActive) CTRL_MODIFIER else NO_MODIFIERS
        isCtrlActive = false
        return modifier
    }
}
