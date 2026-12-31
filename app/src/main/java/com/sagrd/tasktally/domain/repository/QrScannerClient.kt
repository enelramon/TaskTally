package com.sagrd.tasktally.domain.repository

interface QrScannerClient {
    /** Abre el escáner y devuelve el texto leído, o `null` si el usuario lo cancela. */
    suspend fun scanQrCode(): Result<String?>
}
