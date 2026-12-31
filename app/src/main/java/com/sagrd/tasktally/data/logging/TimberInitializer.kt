package com.sagrd.tasktally.data.logging

import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.sagrd.tasktally.BuildConfig
import timber.log.Timber

/**
 * Inicializa Timber según la variante de compilación y alinea con ella la
 * recopilación de Crashlytics.
 *
 * - **Debug:** planta [Timber.DebugTree] y refuerza en runtime la desactivación
 *   configurada en `src/debug/AndroidManifest.xml`.
 * - **Release:** activa la recopilación y planta [CrashlyticsTimberTree].
 */
object TimberInitializer {

    fun install(crashlytics: FirebaseCrashlytics? = null) {
        val instance = crashlytics ?: runCatching { FirebaseCrashlytics.getInstance() }.getOrNull()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
            runCatching { instance?.isCrashlyticsCollectionEnabled = false }
        } else {
            runCatching { instance?.isCrashlyticsCollectionEnabled = true }
            if (instance != null) {
                Timber.plant(CrashlyticsTimberTree(instance))
            }
        }
    }
}
