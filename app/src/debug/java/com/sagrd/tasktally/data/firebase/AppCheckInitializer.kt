package com.sagrd.tasktally.data.firebase

import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import timber.log.Timber

/**
 * Inicializador de Firebase App Check para la variante `debug`.
 *
 * Aislado en `src/debug` para garantizar que `firebase-appcheck-debug` nunca
 * se incluya en el binario de producción (`release`).
 */
internal object AppCheckInitializer {

    fun install() {
        runCatching {
            Firebase.appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        }.onFailure {
            Timber.w(it, "No se pudo inicializar Firebase App Check (debug)")
        }
    }
}
