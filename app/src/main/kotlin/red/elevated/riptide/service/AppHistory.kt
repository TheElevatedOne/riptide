package red.elevated.riptide.service

/**
 * The apps the user came from, newest first, for the "previous app" and "next app" actions. It is fed with the
 * package names of windows that came to the front, which is all the accessibility service is told.
 *
 * Stepping back several times in a row walks further into the past, the way Alt+Tab does: while a walk is going
 * on the order is left alone, and it is put right once the walk has been over for [WALK_MS].
 */
class AppHistory(private val now: () -> Long, private val isSwitchable: (String) -> Boolean) {
    private val order = ArrayList<String>()
    private var walkAt = 0
    private var walkUntil = 0L

    /** The app in front, also when it is one that never enters the history (the home screen). */
    var current: String? = null
        private set

    val apps: List<String> get() = order

    private val walking: Boolean get() = now() < walkUntil

    fun onForeground(pkg: String) {
        current = pkg
        if (!isSwitchable(pkg)) return
        if (walking) {
            // The app the walk just opened, or the user tapped something else, which ends the walk.
            if (order.getOrNull(walkAt) == pkg) return
            endWalk()
        }
        order.remove(pkg)
        order.add(0, pkg)
        while (order.size > MAX) order.removeAt(order.size - 1)
    }

    fun forget(pkg: String) {
        order.remove(pkg)
    }

    private fun endWalk() {
        if (walkAt in 1 until order.size) order.add(0, order.removeAt(walkAt))
        walkAt = 0
        walkUntil = 0
    }

    /** The app to open for one step back, or null when there is none. */
    fun previous(): String? = step(+1)

    fun next(): String? = step(-1)

    private fun step(by: Int): String? {
        if (!walking) {
            endWalk()
            // On the home screen the newest app is itself the one to go back to.
            walkAt = if (current != null && order.firstOrNull() != current) -1 else 0
        }
        val target = walkAt + by
        if (target < 0 || target >= order.size) return null
        walkAt = target
        walkUntil = now() + WALK_MS
        return order[target]
    }

    companion object {
        const val MAX = 16
        const val WALK_MS = 3000L
    }
}
