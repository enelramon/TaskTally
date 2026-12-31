package com.sagrd.tasktally.data.logging

import com.google.firebase.crashlytics.CustomKeysAndValues
import com.google.firebase.crashlytics.FirebaseCrashlytics
import io.mockk.mockk
import io.mockk.verify
import org.junit.Test

/**
 * Pruebas unitarias de [CrashlyticsTimberTree] sobre [CrashlyticsTimberTree.report].
 *
 * Se usan literales de prioridad de `android.util.Log` para no depender del
 * runtime de Android: VERBOSE=2, DEBUG=3, INFO=4, WARN=5, ERROR=6.
 */
class CrashlyticsTimberTreeTest {

    private val verbose = 2
    private val debug = 3
    private val info = 4
    private val warn = 5
    private val error = 6

    @Test
    fun `ignora VERBOSE DEBUG e INFO (no envia nada a Crashlytics)`() {
        val crashlytics = mockk<FirebaseCrashlytics>(relaxed = true)
        val tree = CrashlyticsTimberTree(crashlytics)

        tree.report(verbose, "TAG", "a", null)
        tree.report(debug, "TAG", "b", null)
        tree.report(info, "TAG", "c", null)

        verify(exactly = 0) { crashlytics.log(any()) }
        verify(exactly = 0) { crashlytics.recordException(any<Throwable>()) }
    }

    @Test
    fun `WARN con tag antepone el tag al mensaje`() {
        val crashlytics = mockk<FirebaseCrashlytics>(relaxed = true)
        CrashlyticsTimberTree(crashlytics).report(warn, "Scanner", "qr vacío", null)

        verify { crashlytics.log("Scanner: qr vacío") }
        verify(exactly = 0) { crashlytics.recordException(any<Throwable>()) }
    }

    @Test
    fun `WARN sin tag envia solo el mensaje`() {
        val crashlytics = mockk<FirebaseCrashlytics>(relaxed = true)
        CrashlyticsTimberTree(crashlytics).report(warn, null, "mensaje", null)

        verify { crashlytics.log("mensaje") }
    }

    @Test
    fun `ERROR con throwable registra el mensaje y la excepcion`() {
        val crashlytics = mockk<FirebaseCrashlytics>(relaxed = true)
        val boom = IllegalStateException("boom")

        CrashlyticsTimberTree(crashlytics).report(error, "Repo", "falló", boom)

        verify { crashlytics.log("Repo: falló") }
        // Desambigua frente a recordException(Throwable, CustomKeysAndValues).
        verify(exactly = 1) { crashlytics.recordException(boom) }
        verify(exactly = 0) { crashlytics.recordException(any(), any<CustomKeysAndValues>()) }
    }
}
