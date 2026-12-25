package com.sosauce.lounge

import com.sosauce.lounge.features.terminal.CTRL_MODIFIER
import com.sosauce.lounge.features.terminal.TerminalKeyboard
import org.connectbot.terminal.VTermKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TerminalKeyboardTest {
    private val sent = StringBuilder()
    private val keyboard = TerminalKeyboard(
        dispatchKey = { _, key ->
            sent.append(if (key == VTermKey.BACKSPACE) "<" else if (key == VTermKey.ENTER) "\n" else "?")
        },
        dispatchCharacter = { modifiers, codePoint ->
            if (modifiers == CTRL_MODIFIER) sent.append("^")
            sent.appendCodePoint(codePoint)
        }
    )

    @Test
    fun composingTextIsSentLetterByLetter() {
        keyboard.compose("c")
        keyboard.compose("cl")
        assertEquals("cl", sent.toString())
        keyboard.commit("cl")
        keyboard.commit("8")
        assertEquals("cl8", sent.toString())
    }

    @Test
    fun correctedTextOnlyReplacesWhatChanged() {
        keyboard.compose("cl😀")
        keyboard.commit("cat")
        assertEquals("cl😀<<at", sent.toString())
    }

    @Test
    fun enterStartsFreshText() {
        keyboard.compose("ls")
        keyboard.press(VTermKey.ENTER)
        keyboard.commit("ls\n")
        assertEquals("ls\nls\n", sent.toString())
    }

    @Test
    fun ctrlAppliesToOneCharacter() {
        keyboard.isCtrlActive = true
        keyboard.commit("cd")
        assertEquals("^cd", sent.toString())
        assertFalse(keyboard.isCtrlActive)
    }
}
