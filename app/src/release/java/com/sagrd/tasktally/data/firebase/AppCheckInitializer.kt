package com.sagrd.tasktally.data.firebase

import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import timber.log.Timber

/**
 * Inicializador de Firebase App Check para la variante `release`.
 *
 * Utiliza exclusivamente [PlayIntegrityAppCheckProviderFactory] en producción.
 */
internal object AppCheckInitializer {

    fun install() {
        runCatching {
            Firebase.appCheck.installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance()
            )
        }.onFailure {
            Timber.w(it, "No se pudo inicializar Firebase App Check (release)")
        }
    }
}
