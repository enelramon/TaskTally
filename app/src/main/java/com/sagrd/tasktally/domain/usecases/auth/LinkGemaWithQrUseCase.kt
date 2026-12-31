package com.sagrd.tasktally.domain.usecases.auth

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.qr.QrInvitationCodec
import com.sagrd.tasktally.domain.repository.AuthRepository
import javax.inject.Inject

class LinkGemaWithQrUseCase @Inject constructor(private val authRepository: AuthRepository) {
    suspend operator fun invoke(textoQr: String): Resource<Unit> {
        val payload = QrInvitationCodec.parse(textoQr)
            ?: return Resource.Error(QrInvitationCodec.MENSAJE_INVALIDO)
        return authRepository.linkGemaWithQr(payload)
    }
}
