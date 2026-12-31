package com.sagrd.tasktally.data.remote.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.repository.AuthRepository
import com.sagrd.tasktally.domain.repository.GemaRepository
import com.sagrd.tasktally.domain.repository.MentorRepository
import kotlinx.coroutines.flow.first
import timber.log.Timber

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val mentorRepository: MentorRepository,
    private val gemaRepository: GemaRepository,
    private val authRepository: AuthRepository
) : CoroutineWorker(context, workerParams) {
    override suspend fun doWork(): Result {
        return try {
            // userData
            val userData = authRepository.getCurrentUser().first()
            val zoneId = userData.zoneId?.toIntOrNull() ?: 0;
            val mentorId = userData.mentorId?.toIntOrNull() ?: 0;
            val gemaId = userData.gemaId?.toIntOrNull() ?: 0;


            //region Sincronizar Mentor
            val tareasResult = mentorRepository.postPendingTareas(zoneId,mentorId)
            val recompensasResult = mentorRepository.postPendingRecompensas(zoneId,mentorId)
            //endregion

            //region SincronizarGema
            val gemaEstadosResult = gemaRepository.postPendingEstadosTareas(gemaId)
            val gemaRecompensasResult = gemaRepository.postPendingCanjearRecompensas(gemaId)
            //endregion

            val allSuccessful = listOf(
                tareasResult,
                recompensasResult,
                gemaEstadosResult,
                gemaRecompensasResult
            ).all { it is Resource.Success }
            when {
                allSuccessful -> Result.success()
                listOf(tareasResult, recompensasResult, gemaEstadosResult, gemaRecompensasResult)
                    .any { it is Resource.Error } -> Result.retry()

                else -> Result.failure()
            }
        } catch (e: Exception) {
            Timber.e(e, "SyncWorker falló")
            Result.failure()
        }
    }
}