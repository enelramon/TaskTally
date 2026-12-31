package edu.ucne.tasktally.domain.usecases.sync

import edu.ucne.tasktally.domain.sync.SyncScheduler
import javax.inject.Inject

class TriggerSyncUseCase @Inject constructor(
    private val syncScheduler: SyncScheduler
) {
    operator fun invoke() {
        syncScheduler.enqueueSync()
    }
}
