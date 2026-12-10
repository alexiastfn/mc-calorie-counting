package mobile.caloriecounter.data.sync

interface SyncScheduler {
    fun scheduleUpload()
}

object NoOpSyncScheduler : SyncScheduler {
    override fun scheduleUpload() = Unit
}
