package nl.tankarena.sim

import nl.tankarena.content.LEGACY_TILE_SIZE
import nl.tankarena.content.MapMetadata
import nl.tankarena.content.MissionText
import nl.tankarena.content.TileLayers
import nl.tankarena.core.LegacyDirections
import nl.tankarena.input.PlayerIntentFrame
import nl.tankarena.protocol.snapshot.ProjectileState
import nl.tankarena.protocol.snapshot.TankState
import nl.tankarena.protocol.snapshot.WorldSnapshot
import nl.tankarena.sim.legacy.AuthoredObject
import nl.tankarena.sim.legacy.CanonicalMapDefinition
import nl.tankarena.sim.legacy.ObjectKinds
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** [RuleFlags.smoothTurret]: Extended's turret turns smoothly and fires the exact way it points. */
class SmoothTurretTest {

    @Test
    fun `fine angles convert to the 16 directions and back`() {
        assertEquals(0, LegacyDirections.fromFine(0))
        assertEquals(0, LegacyDirections.fromFine(31))
        assertEquals(1, LegacyDirections.fromFine(32))
        assertEquals(0, LegacyDirections.fromFine(1023))
        assertEquals(15, LegacyDirections.fromFine(980))
        assertEquals(0, LegacyDirections.fromFine(992))
        assertEquals(640, LegacyDirections.toFine(10))
        assertEquals(44, LegacyDirections.fineDelta(1000, 20))
        assertEquals(-44, LegacyDirections.fineDelta(20, 1000))
        assertEquals(256, LegacyDirections.fineFromAngle(10, 0))
        assertEquals(512, LegacyDirections.fineFromAngle(0, 10))
        for (direction in 0 until 16) {
            assertEquals(LegacyDirections.unitVector(direction), LegacyDirections.unitVectorFine(direction * 64))
        }
    }

    @Test
    fun `classic ignores the pointed angle and turns in whole directions`() {
        val match = start(Ruleset.CLASSIC)
        repeat(30) {
            val tank = match.tick(mapOf(0 to PlayerIntentFrame(aimRight = true, aimAngle = 100))).playerTank()
            assertEquals(0, tank.turretAngle % LegacyDirections.FINE_PER_STEP, "Classic turret at ${tank.turretAngle}")
        }
        match.dispose()
    }

    @Test
    fun `extended turns towards the pointed angle at the original's speed and stops on it`() {
        val match = start(Ruleset.EXTENDED)
        var previous = match.snapshot().playerTank().turretAngle
        assertEquals(0, previous)
        repeat(30) {
            val angle = match.tick(mapOf(0 to PlayerIntentFrame(aimAngle = 100))).playerTank().turretAngle
            // The standard tank turns a direction (64) every 3 steps, so 21 a step.
            assertTrue(LegacyDirections.fineDelta(previous, angle) in 0..21, "from $previous to $angle")
            previous = angle
        }
        val tank = match.snapshot().playerTank()
        assertEquals(100, tank.turretAngle)
        assertEquals(2, tank.turretDirection)
        // And the short way back past north.
        repeat(60) { match.tick(mapOf(0 to PlayerIntentFrame(aimAngle = 1000))) }
        assertEquals(1000, match.snapshot().playerTank().turretAngle)
        match.dispose()
    }

    @Test
    fun `extended aim keys turn the turret a little every step`() {
        val match = start(Ruleset.EXTENDED)
        repeat(3) { match.tick(mapOf(0 to PlayerIntentFrame(aimRight = true))) }
        assertEquals(21, match.snapshot().playerTank().turretAngle)
        match.dispose()
    }

    @Test
    fun `extended shells fly the exact way the turret points`() {
        val match = start(Ruleset.EXTENDED)
        repeat(30) { match.tick(mapOf(0 to PlayerIntentFrame(aimAngle = 100))) }
        assertEquals(100, match.snapshot().playerTank().turretAngle)
        var first: ProjectileState? = null
        var last: ProjectileState? = null
        repeat(40) {
            val world = match.tick(mapOf(0 to PlayerIntentFrame(aimAngle = 100, firePrimary = it < 3)))
            val shell = world.actors.filterIsInstance<ProjectileState>().minByOrNull { p -> p.actorId }
            if (shell != null) {
                if (first == null) first = shell
                if (shell.actorId == first!!.actorId) last = shell
            }
        }
        val from = first ?: error("no shell fired")
        val to = last!!
        assertTrue(abs(to.x - from.x) + abs(to.y - from.y) > 40, "the shell should have flown")
        val flown = LegacyDirections.fineFromAngle(to.x - from.x, to.y - from.y)
        assertTrue(abs(LegacyDirections.fineDelta(100, flown)) <= 4, "the shell flew at $flown, not 100")
        match.dispose()
    }

    @Test
    fun `classic hull turns in whole directions whatever the steered angle`() {
        val match = start(Ruleset.CLASSIC)
        repeat(30) {
            val tank = match.tick(mapOf(0 to PlayerIntentFrame(turnRight = true, driveAngle = 100))).playerTank()
            assertEquals(0, tank.bodyAngle.coerceAtLeast(0) % LegacyDirections.FINE_PER_STEP, "Classic hull at ${tank.bodyAngle}")
        }
        match.dispose()
    }

    @Test
    fun `extended hull turns a little every step and stops on the steered angle`() {
        val match = start(Ruleset.EXTENDED)
        repeat(3) { match.tick(mapOf(0 to PlayerIntentFrame(turnRight = true))) }
        assertEquals(21, match.snapshot().playerTank().bodyAngle)
        repeat(30) { match.tick(mapOf(0 to PlayerIntentFrame(driveAngle = 900))) }
        val tank = match.snapshot().playerTank()
        assertEquals(900, tank.bodyAngle)
        assertEquals(14, tank.bodyDirection)
        match.dispose()
    }

    @Test
    fun `extended vehicles drive the exact way the hull faces`() {
        val match = start(Ruleset.EXTENDED)
        repeat(30) { match.tick(mapOf(0 to PlayerIntentFrame(driveAngle = 100))) }
        val from = match.snapshot().playerTank()
        assertEquals(100, from.bodyAngle)
        var to = from
        repeat(150) { to = match.tick(mapOf(0 to PlayerIntentFrame(forward = true, driveAngle = 100))).playerTank() }
        assertTrue(abs(to.x - from.x) + abs(to.y - from.y) > 40, "the vehicle should have driven")
        val driven = LegacyDirections.fineFromAngle(to.x - from.x, to.y - from.y)
        assertTrue(abs(LegacyDirections.fineDelta(100, driven)) <= 6, "it drove at $driven, not 100")
        match.dispose()
    }

    private fun start(ruleset: Ruleset): Match =
        Match.fromCanonicalMap(openField(), ruleset = ruleset).also { it.initialize() }

    private fun WorldSnapshot.playerTank(): TankState = actors.filterIsInstance<TankState>().single { it.controlled }

    private fun openField(): CanonicalMapDefinition {
        val width = 20
        val height = 15
        val cells = width * height
        return CanonicalMapDefinition(
            metadata = MapMetadata(name = "smooth-turret", widthTiles = width, heightTiles = height, missionCode = "TEST"),
            layers = TileLayers(
                base = List(cells) { -1 },
                solid = List(cells) { -1 },
                top = List(cells) { -1 },
                goalLayer = List(cells) { 0 },
                bonusLayer = List(cells) { -1 },
                manTypeLayer = List(cells) { 0 },
                manAmountLayer = List(cells) { 0 },
            ),
            missionText = MissionText(),
            objects = listOf(
                AuthoredObject(
                    id = "p1",
                    kind = ObjectKinds.PLAYER_START,
                    x = (width / 2) * LEGACY_TILE_SIZE + LEGACY_TILE_SIZE / 2,
                    y = (height / 2) * LEGACY_TILE_SIZE + LEGACY_TILE_SIZE / 2,
                    properties = mapOf("direction" to "0", "lives" to "3"),
                ),
            ),
        )
    }
}
