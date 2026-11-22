package nl.tankarena.app

import nl.tankarena.input.ControlMapping
import nl.tankarena.ui.compose.menu.ControlMode
import nl.tankarena.input.Heading
import nl.tankarena.input.InputState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Extended's smooth turret on the client: the exact aim angle, and the turret drawn between steps. */
class SmoothTurretInputTest {

    @Test
    fun `the second stick gives its exact angle as well as the aim keys`() {
        val frame = ControlMapping.frame(InputState(aimX = 100, aimY = 0), 0, 1, ControlMode.RELATIVE, Heading(0, 0))
        assertEquals(256, frame.aimAngle)
        assertTrue(frame.aimRight)
        assertFalse(frame.aimLeft)
    }

    @Test
    fun `a mouse angle wins over the stick vector`() {
        val frame = ControlMapping.frame(InputState(aimX = 100, aimY = 0, aimAngle = 270), 0, 1, ControlMode.RELATIVE, Heading(0, 4))
        assertEquals(270, frame.aimAngle)
    }

    @Test
    fun `no aim means no angle`() {
        assertEquals(-1, ControlMapping.frame(InputState(), 0, 1, ControlMode.RELATIVE, Heading(0, 0)).aimAngle)
    }

    @Test
    fun `turret angles are drawn the short way between steps, jumps where they end`() {
        assertEquals(9, lerpAngle(1000, 20, 0.75f))
        assertEquals(110, lerpAngle(100, 120, 0.5f))
        assertEquals(500, lerpAngle(0, 500, 0.5f))
    }
}
