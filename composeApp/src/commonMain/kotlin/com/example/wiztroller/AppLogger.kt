package com.example.wiztroller

/**
 * Cross-platform logging utility.
 * On Android: logs to Logcat + optional file
 * On Desktop: logs to console + optional file
 */
expect class AppLogger(logToFile: Boolean = false) {
    fun v(tag: String, message: String)
    fun d(tag: String, message: String)
    fun i(tag: String, message: String)
    fun w(tag: String, message: String)
    fun e(tag: String, message: String)
    fun e(tag: String, message: String, throwable: Throwable)
}
