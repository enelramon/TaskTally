package com.sagrd.tasktally.data.remote.sync

import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.sagrd.tasktally.domain.sync.SyncScheduler
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkManagerSyncScheduler @Inject constructor(
    private val workManager: WorkManager
) : SyncScheduler {
    override fun enqueueSync() {
        val request = OneTimeWorkRequestBuilder<SyncWorker>().build()
        workManager.enqueue(request)
    }
}
