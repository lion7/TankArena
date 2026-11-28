package nl.tankarena.render.actor

import nl.tankarena.render.PictureCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import nl.tankarena.core.LegacyDirections
import nl.tankarena.content.LEGACY_TILE_SIZE
import nl.tankarena.content.LegacySpriteResources
import nl.tankarena.protocol.snapshot.TankState
import nl.tankarena.render.LegacySpriteCatalog
import nl.tankarena.render.RuntimeSnapshot
import nl.tankarena.render.drawSprite
import org.jetbrains.compose.resources.DrawableResource

internal class TankActor(
    id: Long,
    snapshot: RuntimeSnapshot,
    private val pictures: PictureCache,
    private val sprites: LegacySpriteCatalog,
    /** Legacy write_objects(): vehicles from height 4 up are drawn above the top structure layer. */
    override val layerIndex: Int = 2,
) : RenderActor(
    id = id,
    snapshot = snapshot,
    width = LEGACY_TILE_SIZE,
    height = LEGACY_TILE_SIZE,
) {
    private var tankType: Int = 0
    /** The hull's fine angle (1024 to a turn); between the 16 frames with Extended's smooth hull. */
    private var bodyAngle: Int = 0
    /** The turret's fine angle (1024 to a turn); between the 16 frames with Extended's smooth turret. */
    private var turretAngle: Int = 0
    private var alive: Boolean = true
    private var shielded: Boolean = false
    private var height: Int = 1
    private var chopper: Boolean = false
    /** False while a cloaked vehicle is invisible to this viewport (or blinked off for its driver). */
    private var visible: Boolean = true
    private var trackFrame: Int = 0
    private var lastX: Int = Int.MIN_VALUE
    private var lastY: Int = Int.MIN_VALUE
    private var distanceSinceToggle: Int = 0

    /** [ownVehicle]: this viewport's player drives it (legacy `o == game.tk[game.tn]`). */
    /** Legacy write_objects() draws objects by height, lowest first; things on the ground are at 0. */
    private var drawHeight: Int = 0
    override val drawingOrder: Float get() = -drawHeight.toFloat()

    fun sync(state: TankState, ownVehicle: Boolean = false) {
        drawHeight = state.height
        // Legacy write_tank(): a cloaked vehicle is only drawn for its own driver, blinking.
        visible = (!state.cloaked || ownVehicle) && state.cloakFlash
        chopper = state.chopper
        tankType = state.tankType
        bodyAngle = if (state.bodyAngle >= 0) state.bodyAngle else LegacyDirections.toFine(state.bodyDirection)
        turretAngle = if (state.turretAngle >= 0) state.turretAngle else LegacyDirections.toFine(state.turretDirection)
        alive = state.alive
        shielded = state.shielded
        height = state.height
        // Legacy new_position(): the body alternates between frames dir and dir+16 every
        // `motion.change` pixels driven.
        if (lastX != Int.MIN_VALUE) {
            distanceSinceToggle += kotlin.math.abs(state.x - lastX) + kotlin.math.abs(state.y - lastY)
            if (distanceSinceToggle >= TRACK_TOGGLE_DISTANCE) {
                distanceSinceToggle = 0
                trackFrame = trackFrame xor TRACK_FRAME_OFFSET
            }
        }
        lastX = state.x
        lastY = state.y
        setCenter(
            x = snapshot.renderOffsetX + state.x,
            y = snapshot.renderOffsetY + state.y,
        )
    }

    fun collectSpriteResources(target: MutableSet<DrawableResource>) {
        sprites.findResource(bodyName())?.let(target::add)
        turretName()?.let(sprites::findResource)?.let(target::add)
        sprites.findResource(SHIELD_SPRITE)?.let(target::add)
        for (depth in 0..4) {
            sprites.findResource(LegacySpriteResources.nameForTankBody(tankType, PIT_FRAME_BASE + depth))?.let(target::add)
        }
    }

    /**
     * Legacy frames (0-based): body `dir` (+16 animated), turret `32 + ldir`, wreck `48`; legacy
     * write_tank() shows `pic[49 - h]` while sinking into a pit, and at its bottom once dead.
     */
    private fun bodyName(): String = when {
        height < 1 -> LegacySpriteResources.nameForTankBody(tankType, PIT_FRAME_BASE - height)
        !alive -> LegacySpriteResources.nameForTankBody(tankType, WRECK_FRAME)
        else -> LegacySpriteResources.nameForTankBody(tankType, LegacyDirections.fromFine(bodyAngle) + trackFrame)
    }

    /** The turret on top (frame `32 + ldir`), none in a pit or as a wreck. */
    private fun turretName(): String? =
        if (height < 1 || !alive) {
            null
        } else {
            LegacySpriteResources.nameForTankBody(tankType, TURRET_FRAME_OFFSET + LegacyDirections.fromFine(turretAngle))
        }

    /** How far [angle] is past its frame (the nearest of the 16), in degrees: within ±11.25. */
    private fun leftoverDegrees(angle: Int): Float =
        LegacyDirections.fineDelta(LegacyDirections.toFine(LegacyDirections.fromFine(angle)), angle) *
            360f / LegacyDirections.FINE_STEPS

    /** The hull's leftover: only the driving frames have a direction (not a wreck or a sinking vehicle). */
    private fun bodyLeftoverDegrees(): Float = if (height < 1 || !alive) 0f else leftoverDegrees(bodyAngle)

    // Drawn for every vehicle in every frame: no lists, so nothing to collect afterwards.
    override fun DrawScope.draw() {
        if (alive && height >= 1 && !visible) return
        // Sprites load asynchronously at mission start; draw nothing until the body frame is ready.
        val body = sprites.findResource(bodyName())?.let(pictures::get) ?: return
        // Vehicles without a separate turret have no frames past 31; then there is none to draw.
        val turret = turretName()?.let(sprites::findResource)?.let(pictures::get)
        // Legacy write_tank(): above the ground a vehicle casts its shadow `h` right and `2h` down,
        // a helicopter's rotor too.
        // The turret frames turn about the tile's centre; Extended's smooth turret turns the nearest
        // one the rest of the way.
        val leftover = leftoverDegrees(turretAngle)
        val bodyLeftover = bodyLeftoverDegrees()
        val pivot = LEGACY_TILE_SIZE / 2f
        if (height > 1) {
            rotate(bodyLeftover, pivot = Offset(pivot + height, pivot + 2 * height)) {
                drawLegacyShadow(body, height, 2 * height)
            }
            if (chopper && turret != null) {
                rotate(leftover, pivot = Offset(pivot + height, pivot + 2 * height)) {
                    drawLegacyShadow(turret, height, 2 * height)
                }
            }
        }
        if (bodyLeftover == 0f) {
            drawSprite(body, x = 0f, y = 0f, width = LEGACY_TILE_SIZE, height = LEGACY_TILE_SIZE)
        } else {
            rotate(bodyLeftover, pivot = Offset(pivot, pivot)) {
                drawSprite(body, x = 0f, y = 0f, width = LEGACY_TILE_SIZE, height = LEGACY_TILE_SIZE)
            }
        }
        if (turret != null) {
            if (leftover == 0f) {
                drawSprite(turret, x = 0f, y = 0f, width = LEGACY_TILE_SIZE, height = LEGACY_TILE_SIZE)
            } else {
                rotate(leftover, pivot = Offset(pivot, pivot)) {
                    drawSprite(turret, x = 0f, y = 0f, width = LEGACY_TILE_SIZE, height = LEGACY_TILE_SIZE)
                }
            }
        }
        // Legacy write_tank(): the ARMOR ring while the shield key works or the start shield blinks on.
        if (shielded && alive && height >= 1) {
            sprites.findResource(SHIELD_SPRITE)?.let(pictures::get)?.let { ring ->
                drawSprite(ring, x = 0f, y = 0f, width = LEGACY_TILE_SIZE, height = LEGACY_TILE_SIZE)
            }
        }
    }

    private companion object {
        const val TRACK_FRAME_OFFSET = 16
        const val TRACK_TOGGLE_DISTANCE = 6
        const val TURRET_FRAME_OFFSET = 32
        const val WRECK_FRAME = 48
        const val PIT_FRAME_BASE = 49
        const val SHIELD_SPRITE = "ARMOR"
    }
}
