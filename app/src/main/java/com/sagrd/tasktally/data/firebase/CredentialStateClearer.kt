package com.sagrd.tasktally.data.firebase

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface CredentialStateClearer {
    suspend fun clear(): Result<Unit>
}

@Singleton
class GoogleCredentialStateClearer @Inject constructor(
    @ApplicationContext private val context: Context
) : CredentialStateClearer {
    override suspend fun clear(): Result<Unit> =
        GoogleCredentialClient(context).clearCredentialState()
}
