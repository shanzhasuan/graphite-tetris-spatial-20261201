package com.example.graphitetetris.p12d60101.content

import android.util.Log
import android.view.View
import android.view.ViewTreeObserver
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner

/** Observe the actual attachment's Android view rather than the launcher activity stub. */
@Composable
internal fun SessionWindowEvents(phase: Phase, onDeactivate: () -> Unit, onCancelAbandon: () -> Unit) {
    val view = LocalView.current
    val deactivate by rememberUpdatedState(onDeactivate)
    val cancel by rememberUpdatedState(onCancelAbandon)
    DisposableEffect(view) {
        var lifecycle: Lifecycle? = null
        var tree: ViewTreeObserver? = null
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                Log.i(GameLog, "console lifecycle $event")
                deactivate()
            }
        }
        val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { focused ->
            Log.i(GameLog, "console focus=$focused")
            if (!focused) deactivate()
        }
        fun unbind() {
            tree?.takeIf { it.isAlive }?.removeOnWindowFocusChangeListener(focusListener)
            lifecycle?.removeObserver(lifecycleObserver)
            tree = null
            lifecycle = null
        }
        fun bind() {
            unbind()
            tree = view.viewTreeObserver.also { it.addOnWindowFocusChangeListener(focusListener) }
            lifecycle = view.findViewTreeLifecycleOwner()?.lifecycle?.also { it.addObserver(lifecycleObserver) }
            Log.i(GameLog, "console bound lifecycle=${lifecycle?.currentState} focus=${view.hasWindowFocus()}")
        }
        val listener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = bind()
            override fun onViewDetachedFromWindow(v: View) { unbind(); deactivate() }
        }
        view.addOnAttachStateChangeListener(listener)
        if (view.isAttachedToWindow) bind()
        onDispose { view.removeOnAttachStateChangeListener(listener); unbind() }
    }
    DisposableEffect(view, phase) {
        val callback = OnBackInvokedCallback { if (phase == Phase.Confirm) cancel() }
        var dispatcher: OnBackInvokedDispatcher? = null
        fun unbind() {
            dispatcher?.unregisterOnBackInvokedCallback(callback)
            dispatcher = null
        }
        fun bind() {
            if (phase == Phase.Paused || phase == Phase.Confirm) {
                dispatcher = view.findOnBackInvokedDispatcher()
                dispatcher?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
                Log.i(GameLog, "console back=$phase bound=${dispatcher != null}")
            }
        }
        val listener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = bind()
            override fun onViewDetachedFromWindow(v: View) = unbind()
        }
        view.addOnAttachStateChangeListener(listener)
        if (view.isAttachedToWindow) bind()
        onDispose { view.removeOnAttachStateChangeListener(listener); unbind() }
    }
}
