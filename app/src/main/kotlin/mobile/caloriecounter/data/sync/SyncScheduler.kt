package mobile.caloriecounter.data.sync

interface SyncScheduler {
    fun scheduleUpload()

    fun schedulePeriodicRefresh()
}

object NoOpSyncScheduler : SyncScheduler {
    override fun scheduleUpload() = Unit

    override fun schedulePeriodicRefresh() = Unit
}
