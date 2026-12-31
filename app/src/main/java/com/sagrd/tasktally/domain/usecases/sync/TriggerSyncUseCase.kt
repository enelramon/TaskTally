package com.sagrd.tasktally.domain.usecases.sync

import com.sagrd.tasktally.domain.sync.SyncScheduler
import javax.inject.Inject

class TriggerSyncUseCase @Inject constructor(
    private val syncScheduler: SyncScheduler
) {
    operator fun invoke() {
        syncScheduler.enqueueSync()
    }
}
