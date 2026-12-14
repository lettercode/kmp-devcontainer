@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

import probe.probe_add
import probe.probe_pointer_bits
import smoke.smokeResult

fun main() {
    println("${smokeResult(probe_add(19, 23))} ${probe_pointer_bits()}")
}
