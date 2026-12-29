package com.github.idemichaela.hoppelauto.ui

import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.LocaleSpan
import android.view.MotionEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import java.util.Locale

/**
 * Ein Knopf oder eine Anzeige für Vorlesehilfe, Schaltersteuerung und Tastatur. Ohne [action] nur zum Vorlesen.
 * Am [key] ist er wiederzuerkennen, wenn andere dazukommen oder wegfallen. Ändert sich die Beschriftung, braucht er einen eigenen.
 */
class Target(val area: RectF, val label: String, val selected: Boolean = false, val key: Any = label, val action: (() -> Unit)? = null)

/** Macht die gezeichneten Knöpfe der Spielfläche für TalkBack und Schaltersteuerung sichtbar. */
@Suppress("DEPRECATION") // obtain() braucht es bis Android 10
class GameNodes(private val view: GameView) : AccessibilityNodeProvider() {
    private val manager = view.context.getSystemService(AccessibilityManager::class.java)
    /** Feste Nummern der Knöpfe dieses Bildschirms, sonst springt der Fokus, wenn sich die Liste ändert. */
    private val ids = HashMap<Any, Int>()
    private var nextId = 0
    private var focused = HOST_VIEW_ID
    private var hovered = HOST_VIEW_ID

    fun idOf(target: Target) = ids.getOrPut(target.key) { nextId++ }

    private fun find(id: Int) = view.targets.firstOrNull { idOf(it) == id }

    override fun createAccessibilityNodeInfo(id: Int): AccessibilityNodeInfo? {
        if (id == HOST_VIEW_ID) return AccessibilityNodeInfo.obtain(view).also { node ->
            view.onInitializeAccessibilityNodeInfo(node)
            view.targets.forEach { node.addChild(view, idOf(it)) }
        }
        val target = find(id) ?: return null
        return AccessibilityNodeInfo.obtain(view, id).apply {
            setParent(view)
            packageName = view.context.packageName
            className = className(target)
            contentDescription = spoken(target)
            setBoundsInScreen(boundsOnScreen(target))
            isVisibleToUser = true
            isEnabled = true
            isFocusable = true
            isSelected = target.selected
            isAccessibilityFocused = focused == id
            addAction(
                if (focused == id) AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS
                else AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS,
            )
            if (target.action != null) {
                isClickable = true
                addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
            }
        }
    }

    override fun performAction(id: Int, action: Int, arguments: Bundle?): Boolean {
        if (id == HOST_VIEW_ID) return view.performAccessibilityAction(action, arguments)
        if (action == AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS) {
            // Auch für einen Knopf, den es nicht mehr gibt.
            if (focused != id) return find(id) == null
            focused = HOST_VIEW_ID
            send(id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED)
            return true
        }
        val target = find(id) ?: return false
        when (action) {
            AccessibilityNodeInfo.ACTION_CLICK -> {
                val click = target.action ?: return false
                send(id, AccessibilityEvent.TYPE_VIEW_CLICKED)
                click()
                changed()
            }
            AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS -> {
                if (focused == id) return false
                focused = id
                send(id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED)
            }
            else -> return false
        }
        return true
    }

    /** Mit TalkBack tastet der Finger die Fläche ab; [x] und [y] sind virtuell. */
    fun hover(e: MotionEvent, x: Float, y: Float): Boolean {
        if (!manager.isTouchExplorationEnabled) return false
        val now = if (e.actionMasked == MotionEvent.ACTION_HOVER_EXIT) HOST_VIEW_ID
        // Kleine Knöpfe liegen vorn, zum Beispiel das Haus über der Sprungfläche.
        else view.targets.filter { it.area.contains(x, y) }.minByOrNull { it.area.width() * it.area.height() }?.let(::idOf) ?: HOST_VIEW_ID
        if (now != hovered) {
            if (hovered != HOST_VIEW_ID) send(hovered, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT)
            hovered = now
            if (now != HOST_VIEW_ID) send(now, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER)
        }
        return true
    }

    /** Knöpfe oder Beschriftungen haben sich geändert. */
    fun changed(newScreen: Boolean = false) {
        val before = focused
        if (newScreen) {
            focused = HOST_VIEW_ID
            hovered = HOST_VIEW_ID
            // Die Nummern laufen weiter: Sonst hält Android den nächsten Knopf mit derselben Nummer für den alten.
            ids.clear()
        } else if (focused != HOST_VIEW_ID && find(focused) == null) focused = HOST_VIEW_ID
        if (!manager.isEnabled) return
        if (focused != before) send(before, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED)
        val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        event.contentChangeTypes = AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE
        event.packageName = view.context.packageName
        event.setSource(view)
        view.parent?.requestSendAccessibilityEvent(view, event)
    }

    private fun send(id: Int, type: Int) {
        if (!manager.isEnabled) return
        val event = AccessibilityEvent.obtain(type)
        event.packageName = view.context.packageName
        find(id)?.let {
            event.className = className(it)
            event.contentDescription = spoken(it)
        }
        event.setSource(view, id)
        view.parent?.requestSendAccessibilityEvent(view, event)
    }

    private fun className(target: Target) = if (target.action != null) "android.widget.Button" else "android.widget.TextView"

    /** Die Sprache der App kann eine andere sein als die des Geräts. */
    private fun spoken(target: Target) = SpannableString(target.label).apply {
        setSpan(LocaleSpan(Locale.forLanguageTag(view.store.language)), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
    }

    private fun boundsOnScreen(target: Target): Rect {
        val at = IntArray(2)
        view.getLocationOnScreen(at)
        return view.pixels(target.area).apply { offset(at[0], at[1]) }
    }
}
