package com.rakibul.realityai.domain.spatial

import kotlin.math.sqrt

/**
 * Pure AR-capability and geometry logic. No Android framework calls here,
 * so every function is unit-testable on the JVM.
 *
 * Honesty rules enforced by this file's callers:
 * - ARCore support is reported exactly as [ArCoreApk.Availability] says it.
 * - Depth support is only known once a Session exists; until then it is
 *   reported as unknown, never assumed.
 * - Distances are computed from real anchor poses in metres.
 */

/** What the device can actually do, after an ArCoreApk availability check. */
enum class ArSupportStatus {
    SUPPORTED,
    SUPPORTED_NOT_INSTALLED,
    SUPPORTED_UPDATE_REQUIRED,
    UNSUPPORTED,
    CHECKING,
    UNKNOWN,
}

/**
 * Maps an [ArCoreApk.Availability] enum name to [ArSupportStatus] without
 * importing ARCore, so tests can pass plain strings.
 */
fun classifyAvailabilityName(name: String): ArSupportStatus = when (name) {
    "SUPPORTED_INSTALLED" -> ArSupportStatus.SUPPORTED
    "SUPPORTED_NOT_INSTALLED" -> ArSupportStatus.SUPPORTED_NOT_INSTALLED
    "SUPPORTED_APK_TOO_OLD" -> ArSupportStatus.SUPPORTED_UPDATE_REQUIRED
    "UNSUPPORTED_DEVICE_NOT_CAPABLE" -> ArSupportStatus.UNSUPPORTED
    "UNKNOWN_CHECKING" -> ArSupportStatus.CHECKING
    "UNKNOWN_ERROR", "UNKNOWN_TIMED_OUT" -> ArSupportStatus.UNKNOWN
    else -> ArSupportStatus.UNKNOWN
}

/** Human-readable explanation for a support status. Never claims more than the check found. */
fun describeSupportStatus(status: ArSupportStatus): String = when (status) {
    ArSupportStatus.SUPPORTED ->
        "This device supports ARCore. AR placement, labels and measurement are available."
    ArSupportStatus.SUPPORTED_NOT_INSTALLED ->
        "This device can run ARCore, but Google Play Services for AR is not installed. " +
            "Install it from the Play Store to use AR."
    ArSupportStatus.SUPPORTED_UPDATE_REQUIRED ->
        "This device can run ARCore, but Google Play Services for AR is too old. " +
            "Update it from the Play Store to use AR."
    ArSupportStatus.UNSUPPORTED ->
        "This device cannot run ARCore, so camera-based AR is not available. " +
            "You can still save room notes and anchors by hand below — nothing here " +
            "pretends to be a live AR measurement."
    ArSupportStatus.CHECKING ->
        "Checking whether this device supports ARCore…"
    ArSupportStatus.UNKNOWN ->
        "ARCore support could not be determined (for example, the device is offline). " +
            "AR is unavailable for now; manual room notes still work below."
}

data class Vec3(val x: Float, val y: Float, val z: Float)

/** Straight-line distance between two anchor positions, in metres. */
fun distanceBetween(a: Vec3, b: Vec3): Float {
    val dx = a.x - b.x
    val dy = a.y - b.y
    val dz = a.z - b.z
    return sqrt(dx * dx + dy * dy + dz * dz)
}

/** "45 cm" under a metre, otherwise "1.23 m". */
fun formatDistance(meters: Float): String =
    if (meters < 1f) "${(meters * 100).toInt()} cm" else "%.2f m".format(meters)

/** Camera pose copied out of an ARCore Frame (translation + quaternion). */
data class PoseData(
    val x: Float,
    val y: Float,
    val z: Float,
    val qx: Float,
    val qy: Float,
    val qz: Float,
    val qw: Float,
)

fun formatPose(pose: PoseData): String =
    "Position (%.2f, %.2f, %.2f) m".format(pose.x, pose.y, pose.z)

/**
 * Projects a world-space point to screen pixels using the camera view and
 * projection matrices (column-major, as ARCore returns them).
 * Returns null when the point is behind the camera (clip w <= 0).
 */
fun projectToScreen(
    world: Vec3,
    viewMatrix: FloatArray,
    projectionMatrix: FloatArray,
    widthPx: Int,
    heightPx: Int,
): Pair<Float, Float>? {
    require(viewMatrix.size == 16 && projectionMatrix.size == 16)
    val viewSpace = multiplyMatVec(viewMatrix, floatArrayOf(world.x, world.y, world.z, 1f))
    val clip = multiplyMatVec(projectionMatrix, viewSpace)
    val w = clip[3]
    if (w <= 0f) return null
    val ndcX = clip[0] / w
    val ndcY = clip[1] / w
    val screenX = (ndcX * 0.5f + 0.5f) * widthPx
    val screenY = (1f - (ndcY * 0.5f + 0.5f)) * heightPx
    return screenX to screenY
}

/** Column-major 4x4 matrix times a 4-vector. */
fun multiplyMatVec(matrix: FloatArray, vec: FloatArray): FloatArray {
    val out = FloatArray(4)
    for (row in 0..3) {
        out[row] = matrix[row] * vec[0] +
            matrix[4 + row] * vec[1] +
            matrix[8 + row] * vec[2] +
            matrix[12 + row] * vec[3]
    }
    return out
}
