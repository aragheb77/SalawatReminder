package app.salahreminder.engine.reminders

/** Pure decision logic of the scheduler sync (unit-tested). */
object SyncDiff {
    class Result(val cancel: Set<String>, val schedule: Map<String, Long>)

    /**
     * @param want key -> trigger time (ms) the app wants registered
     * @param prev key -> time the app's own ledger says it registered earlier
     * @param isRegistered asks the SYSTEM whether the alarm still exists (it may have been wiped by reboot, update, force-stop)
     */
    fun diff(want: Map<String, Long>, prev: Map<String, Long>, isRegistered: (String) -> Boolean, force: Boolean): Result {
        val cancel = prev.keys.filter { it !in want }.toSet()
        val schedule = want.filter { (k, ms) -> force || prev[k] != ms || !isRegistered(k) }
        return Result(cancel, schedule)
    }
}
