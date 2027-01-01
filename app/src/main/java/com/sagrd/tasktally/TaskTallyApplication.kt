package com.sagrd.tasktally

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import com.sagrd.tasktally.data.firebase.AppCheckInitializer
import com.sagrd.tasktally.data.logging.TimberInitializer
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber

@HiltAndroidApp
class TaskTallyApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        TimberInitializer.install()
        configureFirestoreOfflinePersistence()
        AppCheckInitializer.install()
    }

    private fun configureFirestoreOfflinePersistence() {
        runCatching {
            Firebase.firestore.firestoreSettings = firestoreSettings {
                setLocalCacheSettings(persistentCacheSettings {})
            }
        }.onFailure {
            Timber.w(it, "No se pudo configurar la persistencia offline de Firestore")
        }
    }
}
