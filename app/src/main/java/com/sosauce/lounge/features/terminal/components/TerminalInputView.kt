package com.sosauce.lounge.features.terminal.components

import android.annotation.SuppressLint
import android.content.Context
import android.text.InputType
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.view.SoftwareKeyboardControllerCompat
import com.sosauce.lounge.features.terminal.ALT_MODIFIER
import com.sosauce.lounge.features.terminal.CTRL_MODIFIER
import com.sosauce.lounge.features.terminal.NO_MODIFIERS
import com.sosauce.lounge.features.terminal.SHIFT_MODIFIER
import com.sosauce.lounge.features.terminal.TerminalKeyboard
import org.connectbot.terminal.VTermKey

private const val NO_ACCENT = 0

private val TERMINAL_KEYS = mapOf(
    KeyEvent.KEYCODE_ENTER to VTermKey.ENTER,
    KeyEvent.KEYCODE_NUMPAD_ENTER to VTermKey.KP_ENTER,
    KeyEvent.KEYCODE_TAB to VTermKey.TAB,
    KeyEvent.KEYCODE_DEL to VTermKey.BACKSPACE,
    KeyEvent.KEYCODE_ESCAPE to VTermKey.ESCAPE,
    KeyEvent.KEYCODE_DPAD_UP to VTermKey.UP,
    KeyEvent.KEYCODE_DPAD_DOWN to VTermKey.DOWN,
    KeyEvent.KEYCODE_DPAD_LEFT to VTermKey.LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT to VTermKey.RIGHT,
    KeyEvent.KEYCODE_INSERT to VTermKey.INS,
    KeyEvent.KEYCODE_FORWARD_DEL to VTermKey.DEL,
    KeyEvent.KEYCODE_MOVE_HOME to VTermKey.HOME,
    KeyEvent.KEYCODE_MOVE_END to VTermKey.END,
    KeyEvent.KEYCODE_PAGE_UP to VTermKey.PAGEUP,
    KeyEvent.KEYCODE_PAGE_DOWN to VTermKey.PAGEDOWN
) + (KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12).associateWith {
    VTermKey.FUNCTION_1 + it - KeyEvent.KEYCODE_F1
}

@SuppressLint("ViewConstructor")
class TerminalInputView(context: Context, private val keyboard: TerminalKeyboard) : View(context) {
    private var pendingAccent = NO_ACCENT

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    fun showKeyboard() {
        requestFocus()
        SoftwareKeyboardControllerCompat(this).show()
    }

    override fun onDetachedFromWindow() {
        SoftwareKeyboardControllerCompat(this).hide()
        super.onDetachedFromWindow()
    }

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        keyboard.finishComposing()
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        outAttrs.imeOptions = EditorInfo.IME_ACTION_NONE or
            EditorInfo.IME_FLAG_NO_ENTER_ACTION or
            EditorInfo.IME_FLAG_NO_EXTRACT_UI or
            EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        return TerminalInputConnection()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val key = TERMINAL_KEYS[keyCode]
        if (key != null) {
            pendingAccent = NO_ACCENT
            keyboard.press(key, event.terminalModifiers)
            return true
        }
        val character = event.getUnicodeChar(event.characterMetaState)
        if (character == 0) return super.onKeyDown(keyCode, event)
        typeWithAccent(character, event.terminalModifiers)
        return true
    }

    private fun typeWithAccent(character: Int, modifiers: Int) {
        val isAccent = character and KeyCharacterMap.COMBINING_ACCENT != 0
        val base = character and KeyCharacterMap.COMBINING_ACCENT_MASK
        val accent = pendingAccent
        if (isAccent && accent == NO_ACCENT) {
            pendingAccent = base
            return
        }
        pendingAccent = NO_ACCENT
        val accented = if (accent == NO_ACCENT) base else KeyCharacterMap.getDeadChar(accent, base)
        if (accented != 0) {
            keyboard.type(accented, modifiers)
        } else {
            keyboard.type(accent)
            keyboard.type(base, modifiers)
        }
    }

    private inner class TerminalInputConnection : BaseInputConnection(this, false) {
        override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
            keyboard.compose(text?.toString().orEmpty())
            return true
        }

        override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
            keyboard.commit(text?.toString().orEmpty())
            return true
        }

        override fun finishComposingText(): Boolean {
            keyboard.finishComposing()
            return true
        }

        override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
            repeat(beforeLength) { keyboard.press(VTermKey.BACKSPACE) }
            repeat(afterLength) { keyboard.press(VTermKey.DEL) }
            return true
        }

        override fun sendKeyEvent(event: KeyEvent): Boolean = dispatchKeyEvent(event)
    }
}

private val KeyEvent.isAltGrPressed: Boolean
    get() = metaState and KeyEvent.META_ALT_RIGHT_ON != 0

private val KeyEvent.terminalModifiers: Int
    get() = (if (isShiftPressed) SHIFT_MODIFIER else NO_MODIFIERS) or
        (if (isAltPressed && !isAltGrPressed) ALT_MODIFIER else NO_MODIFIERS) or
        (if (isCtrlPressed) CTRL_MODIFIER else NO_MODIFIERS)

private val KeyEvent.characterMetaState: Int
    get() {
        val ignored = if (isAltGrPressed) KeyEvent.META_CTRL_MASK else KeyEvent.META_CTRL_MASK or KeyEvent.META_ALT_MASK
        return metaState and ignored.inv()
    }
