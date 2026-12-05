package com.rakibul.realityai.domain.spatial

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-function tests for AR capability classification and geometry. */
class ArCapabilityTest {

    @Test
    fun `classifyAvailabilityName maps every ArCoreApk Availability value`() {
        assertEquals(ArSupportStatus.SUPPORTED, classifyAvailabilityName("SUPPORTED_INSTALLED"))
        assertEquals(ArSupportStatus.SUPPORTED_NOT_INSTALLED, classifyAvailabilityName("SUPPORTED_NOT_INSTALLED"))
        assertEquals(ArSupportStatus.SUPPORTED_UPDATE_REQUIRED, classifyAvailabilityName("SUPPORTED_APK_TOO_OLD"))
        assertEquals(ArSupportStatus.UNSUPPORTED, classifyAvailabilityName("UNSUPPORTED_DEVICE_NOT_CAPABLE"))
        assertEquals(ArSupportStatus.CHECKING, classifyAvailabilityName("UNKNOWN_CHECKING"))
        assertEquals(ArSupportStatus.UNKNOWN, classifyAvailabilityName("UNKNOWN_ERROR"))
        assertEquals(ArSupportStatus.UNKNOWN, classifyAvailabilityName("UNKNOWN_TIMED_OUT"))
        assertEquals(ArSupportStatus.UNKNOWN, classifyAvailabilityName("SOMETHING_NEW"))
    }

    @Test
    fun `distanceBetween is the straight-line distance in metres`() {
        assertEquals(5f, distanceBetween(Vec3(0f, 0f, 0f), Vec3(3f, 4f, 0f)), 0.001f)
        assertEquals(0f, distanceBetween(Vec3(1f, 2f, 3f), Vec3(1f, 2f, 3f)), 0.001f)
        assertEquals(1f, distanceBetween(Vec3(0f, 0f, 0f), Vec3(0f, 0f, -1f)), 0.001f)
    }

    @Test
    fun `formatDistance uses cm under a metre and m above`() {
        assertEquals("45 cm", formatDistance(0.45f))
        assertEquals("1.23 m", formatDistance(1.234f))
    }

    @Test
    fun `projectToScreen maps the origin to the screen centre with identity matrices`() {
        val identity = FloatArray(16) { if (it % 5 == 0) 1f else 0f }
        val projected = projectToScreen(Vec3(0f, 0f, 0f), identity, identity, 1000, 800)
        assertNotNull(projected)
        assertEquals(500f, projected!!.first, 0.01f)
        assertEquals(400f, projected.second, 0.01f)
    }

    @Test
    fun `projectToScreen returns null when the point is behind the camera`() {
        val view = FloatArray(16) { if (it % 5 == 0) 1f else 0f }
        // Projection whose w row is -1: every point gets clip w = -1.
        val projection = FloatArray(16) { 0f }.apply {
            this[0] = 1f
            this[5] = 1f
            this[10] = 1f
            this[15] = -1f
        }
        assertNull(projectToScreen(Vec3(0f, 0f, 0f), view, projection, 1000, 800))
    }

    @Test
    fun `describeSupportStatus never claims depth or LiDAR`() {
        val text = describeSupportStatus(ArSupportStatus.UNSUPPORTED)
        assertTrue(text.contains("cannot run ARCore"))
        assertTrue(!text.contains("LiDAR", ignoreCase = true))
    }
}
