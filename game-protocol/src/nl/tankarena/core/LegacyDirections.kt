package nl.tankarena.core

import kotlin.math.PI
import kotlin.math.roundToInt

object LegacyDirections {
    const val NORTH: Int = 0
    const val EAST: Int = 4
    const val SOUTH: Int = 8
    const val WEST: Int = 12
    const val STEPS: Int = 16

    fun normalize(direction: Int): Int = ((direction % STEPS) + STEPS) % STEPS

    fun stepLeft(direction: Int): Int = normalize(direction - 1)

    fun stepRight(direction: Int): Int = normalize(direction + 1)

    fun stepToward(current: Int, desired: Int): Int {
        val normalizedCurrent = normalize(current)
        val normalizedDesired = normalize(desired)
        if (normalizedCurrent == normalizedDesired) return normalizedCurrent
        val diff = (normalizedDesired - normalizedCurrent + STEPS) % STEPS
        return if (diff <= STEPS / 2) stepRight(normalizedCurrent) else stepLeft(normalizedCurrent)
    }

    fun toFacing(direction: Int): Int2 {
        val (x, y) = unitVector(direction)
        return Int2(
            x = x.roundToInt(),
            y = y.roundToInt(),
        )
    }

    fun unitVector(direction: Int): Pair<Float, Float> {
        val angle = radians(direction)
        return DetMath.cos(angle).toFloat() to -DetMath.sin(angle).toFloat()
    }

    fun toVelocityStep(direction: Int, magnitude: Float): Pair<Float, Float> {
        val (x, y) = unitVector(direction)
        return x * magnitude to y * magnitude
    }

    fun fromFacing(facingX: Int, facingY: Int): Int {
        val sx = facingX.coerceIn(-1, 1)
        val sy = facingY.coerceIn(-1, 1)
        return when {
            sx == 0 && sy < 0 -> 0
            sx > 0 && sy < 0 -> 2
            sx > 0 && sy == 0 -> 4
            sx > 0 && sy > 0 -> 6
            sx == 0 && sy > 0 -> 8
            sx < 0 && sy > 0 -> 10
            sx < 0 && sy == 0 -> 12
            sx < 0 && sy < 0 -> 14
            else -> 0
        }
    }

    /**
     * Legacy radtoa16(angle(dx, dy)) (original/src/check/math.c): the nearest of the 16 directions from a
     * point towards another one at offset ([dx], [dy]) in screen pixels (y grows downwards).
     */
    fun fromAngle(dx: Int, dy: Int): Int {
        if (dx == 0 && dy == 0) return NORTH
        val angle = DetMath.atan2(-dy.toDouble(), dx.toDouble())
        return normalize(((PI / 2.0 - angle) / (2.0 * PI / STEPS)).roundToInt())
    }

    /**
     * Extended's smooth turret: a fine angle, [FINE_STEPS] to a turn (north 0, clockwise), so one of
     * the 16 directions is [FINE_PER_STEP] units and the conversion both ways is exact.
     */
    const val FINE_STEPS: Int = 1024
    const val FINE_PER_STEP: Int = FINE_STEPS / STEPS

    fun normalizeFine(angle: Int): Int = angle and (FINE_STEPS - 1)

    /** The fine angle of one of the 16 directions. */
    fun toFine(direction: Int): Int = normalize(direction) * FINE_PER_STEP

    /** The nearest of the 16 directions to a fine angle. */
    fun fromFine(angle: Int): Int = normalize((normalizeFine(angle) + FINE_PER_STEP / 2) / FINE_PER_STEP)

    /** The signed fine turn from [from] to [to] the short way, in -512..511. */
    fun fineDelta(from: Int, to: Int): Int = normalizeFine(to - from + FINE_STEPS / 2) - FINE_STEPS / 2

    /** Whole directions go through [unitVector], so Classic's numbers stay exactly what they were. */
    fun unitVectorFine(angle: Int): Pair<Float, Float> {
        if (angle % FINE_PER_STEP == 0) return unitVector(angle / FINE_PER_STEP)
        val a = PI / 2.0 - normalizeFine(angle) * 2.0 * PI / FINE_STEPS
        return DetMath.cos(a).toFloat() to -DetMath.sin(a).toFloat()
    }

    /** The fine angle from a point towards another one at offset ([dx], [dy]) in screen pixels. */
    fun fineFromAngle(dx: Int, dy: Int): Int {
        if (dx == 0 && dy == 0) return 0
        val angle = DetMath.atan2(-dy.toDouble(), dx.toDouble())
        return normalizeFine(((PI / 2.0 - angle) / (2.0 * PI / FINE_STEPS)).roundToInt())
    }

    private fun radians(direction: Int): Double {
        val normalized = normalize(direction)
        // Legacy angles rotate clockwise with north at 0, east at 4.
        return PI / 2.0 - (normalized * 2.0 * PI / STEPS)
    }
}
