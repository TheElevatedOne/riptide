package red.elevated.riptide.anim

import kotlin.math.abs
import kotlin.math.pow

/**
 * A damped spring with the same numbers as Facebook's Rebound library (BSD licence), which the original app
 * animated with: fourth order Runge-Kutta in steps of 1 ms, at most 64 ms per frame, at rest below 0.005.
 */
class SpringConfig(val tension: Double, val friction: Double) {
    companion object {
        fun fromOrigami(tension: Double, friction: Double) = SpringConfig(
            if (tension == 0.0) 0.0 else 194.0 + (tension - 30.0) * 3.62,
            if (friction == 0.0) 0.0 else 25.0 + (friction - 8.0) * 3.0,
        )

        /** Rebound's "bounciness and speed", the form the original uses everywhere. */
        fun fromBouncinessAndSpeed(bounciness: Double, speed: Double): SpringConfig {
            fun normalize(v: Double, lo: Double, hi: Double) = (v - lo) / (hi - lo)
            fun project(n: Double, lo: Double, hi: Double) = lo + n * (hi - lo)
            fun lerp(t: Double, a: Double, b: Double) = b * t + (1.0 - t) * a
            fun quadraticOut(t: Double, a: Double, b: Double) = lerp(2.0 * t - t * t, a, b)
            fun b3Nobounce(tension: Double) = when {
                tension <= 18.0 -> tension.pow(3) * 7.0E-4 - tension.pow(2) * 0.031 + tension * 0.64 + 1.28
                tension <= 44.0 -> tension.pow(3) * 4.4E-5 - tension.pow(2) * 0.006 + tension * 0.36 + 2.0
                else -> tension.pow(3) * 4.5E-7 - tension.pow(2) * 3.32E-4 + tension * 0.1078 + 5.84
            }
            val b = project(normalize(bounciness / 1.7, 0.0, 20.0), 0.0, 0.8)
            val bouncyTension = project(normalize(speed / 1.7, 0.0, 20.0), 0.5, 200.0)
            val bouncyFriction = quadraticOut(b, b3Nobounce(bouncyTension), 0.01)
            return fromOrigami(bouncyTension, bouncyFriction)
        }
    }
}

interface SpringListener {
    fun onUpdate(spring: Spring) {}
    fun onAtRest(spring: Spring) {}
}

class Spring internal constructor(private val system: SpringSystem) {
    var config = SpringConfig.fromOrigami(40.0, 7.0)
    private var position = 0.0
    private var velocity = 0.0
    private var prevPosition = 0.0
    private var prevVelocity = 0.0
    private var tempPosition = 0.0
    private var tempVelocity = 0.0
    private var startValue = 0.0
    private var end = 0.0
    private var wasAtRest = true
    private var accumulator = 0.0
    private val listeners = ArrayList<SpringListener>(2)

    val value: Double get() = position
    val endValue: Double get() = end

    fun addListener(l: SpringListener) = apply { listeners += l }

    /** Jumps to [v] and stays there. */
    fun setCurrent(v: Double) = apply {
        startValue = v
        position = v
        system.activate(this)
        for (l in listeners) l.onUpdate(this)
        setAtRest()
    }

    fun setEnd(v: Double) = apply {
        if (end == v && isAtRest()) return@apply
        startValue = position
        end = v
        system.activate(this)
    }

    fun setAtRest() = apply {
        end = position
        tempPosition = position
        velocity = 0.0
    }

    fun isAtRest(): Boolean =
        abs(velocity) <= REST_SPEED && (abs(end - position) <= REST_DISPLACEMENT || config.tension == 0.0)

    internal fun shouldAdvance() = !isAtRest() || !wasAtRest

    internal fun advance(seconds: Double) {
        var atRest = isAtRest()
        if (atRest && wasAtRest) return
        accumulator += if (seconds <= MAX_DELTA) seconds else MAX_DELTA
        val tension = config.tension
        val friction = config.friction
        var p = position
        var v = velocity
        var tp = tempPosition
        var tv = tempVelocity
        while (accumulator >= STEP) {
            accumulator -= STEP
            if (accumulator < STEP) {
                prevPosition = p
                prevVelocity = v
            }
            val aV = v
            val aA = tension * (end - tp) - friction * v
            tp = p + aV * STEP * 0.5
            tv = v + aA * STEP * 0.5
            val bV = tv
            val bA = tension * (end - tp) - friction * tv
            tp = p + bV * STEP * 0.5
            tv = v + bA * STEP * 0.5
            val cV = tv
            val cA = tension * (end - tp) - friction * tv
            tp = p + cV * STEP
            tv = v + cA * STEP
            val dV = tv
            val dA = tension * (end - tp) - friction * tv
            p += (aV + 2.0 * (bV + cV) + dV) / 6.0 * STEP
            v += (aA + 2.0 * (bA + cA) + dA) / 6.0 * STEP
        }
        tempPosition = tp
        tempVelocity = tv
        position = p
        velocity = v
        if (accumulator > 0.0) {
            val alpha = accumulator / STEP
            position = position * alpha + prevPosition * (1.0 - alpha)
            velocity = velocity * alpha + prevVelocity * (1.0 - alpha)
        }
        if (isAtRest()) {
            if (tension > 0.0) {
                startValue = end
                position = end
            } else {
                end = position
                startValue = end
            }
            velocity = 0.0
            atRest = true
        }
        wasAtRest = atRest
        // A copy: a listener may finish the animation, which touches other springs but never this list.
        for (i in listeners.indices) {
            listeners[i].onUpdate(this)
            if (atRest) listeners[i].onAtRest(this)
        }
    }

    private companion object {
        const val STEP = 0.001
        const val MAX_DELTA = 0.064
        const val REST_SPEED = 0.005
        const val REST_DISPLACEMENT = 0.005
    }
}

/** Runs its springs once per frame while any of them moves. [frames] asks for the next frame. */
class SpringSystem(private val frames: FrameSource) {
    interface FrameSource {
        fun start(onFrame: (elapsedMs: Double) -> Unit)
        fun stop()
    }

    private val active = LinkedHashSet<Spring>()
    private val scratch = ArrayList<Spring>()
    private var running = false

    fun createSpring() = Spring(this)

    internal fun activate(spring: Spring) {
        active += spring
        if (!running) {
            running = true
            frames.start(::loop)
        }
    }

    fun loop(elapsedMs: Double) {
        scratch.clear()
        scratch.addAll(active)
        for (s in scratch) {
            if (s.shouldAdvance()) s.advance(elapsedMs / 1000.0) else active -= s
        }
        if (active.isEmpty() && running) {
            running = false
            frames.stop()
        }
    }
}
