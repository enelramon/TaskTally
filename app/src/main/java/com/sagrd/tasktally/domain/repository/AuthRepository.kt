package com.sagrd.tasktally.domain.repository

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.LoginResult
import com.sagrd.tasktally.domain.models.QrInvitationPayload
import com.sagrd.tasktally.domain.models.UserData
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun signInWithGoogle(idToken: String): Resource<LoginResult>
    /** Inicia una sesión anónima y vincula este teléfono con la Gema de la invitación. */
    suspend fun linkGemaWithQr(payload: QrInvitationPayload): Resource<Unit>
    suspend fun logout(): Resource<Unit>
    fun isLoggedIn(): Flow<Boolean>
    fun getCurrentUser(): Flow<UserData>
}
