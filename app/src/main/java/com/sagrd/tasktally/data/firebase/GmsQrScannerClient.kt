package com.sagrd.tasktally.data.firebase

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import dagger.hilt.android.qualifiers.ApplicationContext
import com.sagrd.tasktally.domain.repository.QrScannerClient
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** Escáner de Google Play Services: no requiere permiso de cámara. */
@Singleton
class GmsQrScannerClient @Inject constructor(
    @ApplicationContext private val context: Context
) : QrScannerClient {

    override suspend fun scanQrCode(): Result<String?> = suspendCancellableCoroutine { continuation ->
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        GmsBarcodeScanning.getClient(context, options)
            .startScan()
            .addOnSuccessListener { continuation.resume(Result.success(it.rawValue)) }
            .addOnCanceledListener { continuation.resume(Result.success(null)) }
            .addOnFailureListener { continuation.resume(Result.failure(it)) }
    }
}
