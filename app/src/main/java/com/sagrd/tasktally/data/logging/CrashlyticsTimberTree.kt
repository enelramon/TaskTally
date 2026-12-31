package com.sagrd.tasktally.data.logging

import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import timber.log.Timber

/**
 * Árbol de Timber para builds de producción: reenvía los logs relevantes a
 * Firebase Crashlytics.
 *
 * - Ignora VERBOSE, DEBUG e INFO.
 * - Para WARN, ERROR y ASSERT, registra el mensaje como log de Crashlytics,
 *   anteponiendo el tag cuando exista.
 * - Si hay un [Throwable] asociado, lo registra con `recordException`.
 */
class CrashlyticsTimberTree(
    private val crashlytics: FirebaseCrashlytics = FirebaseCrashlytics.getInstance(),
) : Timber.Tree() {

    override fun isLoggable(tag: String?, priority: Int): Boolean =
        priority >= Log.WARN

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        report(priority, tag, message, t)
    }

    /**
     * Lógica de reenvío a Crashlytics, extraída para poder probarse sin la
     * ambigüedad de sobrecarga del método [log] heredado de [Timber.Tree].
     */
    internal fun report(priority: Int, tag: String?, message: String, t: Throwable?) {
        if (!isLoggable(tag, priority)) return

        val line = if (tag.isNullOrBlank()) message else "$tag: $message"
        crashlytics.log(line)

        if (t != null) {
            crashlytics.recordException(t)
        }
    }
}
