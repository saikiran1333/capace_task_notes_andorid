package com.capace.notepad.util

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast

// one place to show toasts from anywhere in the app
object AppToast {

    private lateinit var appContext: Context
    private val mainHandler = Handler(Looper.getMainLooper())
    private var current: Toast? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun show(message: String) {
        // toasts can only be shown from the main thread
        mainHandler.post {
            // hide the old toast so they don't pile up
            current?.cancel()
            current = Toast.makeText(appContext, message, Toast.LENGTH_SHORT).also { it.show() }
        }
    }
}
