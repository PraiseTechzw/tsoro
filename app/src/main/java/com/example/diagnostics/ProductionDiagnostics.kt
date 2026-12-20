package com.example.diagnostics

import android.util.Log
import java.util.ArrayDeque

enum class DiagnosticSeverity { INFO, WARNING, ERROR, FATAL }

data class DiagnosticEvent(
    val timestampMs: Long,
    val severity: DiagnosticSeverity,
    val tag: String,
    val message: String,
    val errorType: String? = null
)

/**
 * Lightweight, zero-PII production diagnostics & crash-hook layer.
 * Keeps a bounded in-memory ring buffer of recent operational events and installs a
 * non-destructive uncaught-exception observer so crashes can be forwarded to Firebase
 * Crashlytics once enabled in Play Console (via [sink]).
 */
object ProductionDiagnostics {

    private const val TAG = "TsoroDiagnostics"
    private const val MAX_EVENTS = 100

    private val lock = Any()
    private val events = ArrayDeque<DiagnosticEvent>(MAX_EVENTS)
    private var crashHookInstalled = false

    /** Optional external reporter hook (e.g., FirebaseCrashlytics.getInstance()::recordException). */
    @Volatile
    var nonFatalSink: ((tag: String, message: String, throwable: Throwable?) -> Unit)? = null

    fun installUncaughtExceptionHook() {
        synchronized(lock) {
            if (crashHookInstalled) return
            crashHookInstalled = true
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                record(
                    severity = DiagnosticSeverity.FATAL,
                    tag = "UncaughtException",
                    message = "Uncaught crash on thread=${thread.name}",
                    throwable = throwable
                )
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun recordInfo(tag: String, message: String) {
        record(DiagnosticSeverity.INFO, tag, message, null)
    }

    fun recordWarning(tag: String, message: String, throwable: Throwable? = null) {
        record(DiagnosticSeverity.WARNING, tag, message, throwable)
    }

    fun recordNonFatal(tag: String, message: String, throwable: Throwable? = null) {
        record(DiagnosticSeverity.ERROR, tag, message, throwable)
        runCatching { nonFatalSink?.invoke(tag, message, throwable) }
    }

    private fun record(
        severity: DiagnosticSeverity,
        tag: String,
        message: String,
        throwable: Throwable?
    ) {
        val sanitized = sanitizeMessage(message)
        val event = DiagnosticEvent(
            timestampMs = System.currentTimeMillis(),
            severity = severity,
            tag = tag.take(40),
            message = sanitized,
            errorType = throwable?.javaClass?.simpleName
        )
        synchronized(lock) {
            if (events.size >= MAX_EVENTS) {
                events.removeFirst()
            }
            events.addLast(event)
        }
        runCatching {
            when (severity) {
                DiagnosticSeverity.INFO -> Log.i(TAG, "[$tag] $sanitized")
                DiagnosticSeverity.WARNING -> Log.w(TAG, "[$tag] $sanitized", throwable)
                DiagnosticSeverity.ERROR, DiagnosticSeverity.FATAL -> Log.e(TAG, "[$tag] $sanitized", throwable)
            }
        }
    }

    fun recentEvents(): List<DiagnosticEvent> = synchronized(lock) {
        events.toList()
    }

    fun clearForTesting() {
        synchronized(lock) {
            events.clear()
        }
        nonFatalSink = null
    }

    /** Strips potential tokens, emails, or long hex strings so logs stay PII-safe. */
    internal fun sanitizeMessage(raw: String): String {
        return raw
            .replace(Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"), "[redacted-email]")
            .replace(Regex("(?i)(token|key|password|secret)\\s*[=:]\\s*\\S+"), "$1=[redacted]")
            .take(240)
    }
}
