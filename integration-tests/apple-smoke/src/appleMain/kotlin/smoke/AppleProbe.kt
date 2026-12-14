@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package smoke

import smoke.appleprobe.apple_probe_add

actual fun appleProbeAdd(left: Int, right: Int): Int = apple_probe_add(left, right)
