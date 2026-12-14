@file:OptIn(kotlin.experimental.ExperimentalNativeApi::class, kotlinx.cinterop.ExperimentalForeignApi::class)

import kotlin.native.CName
import kotlinx.cinterop.COpaquePointer
import probe.probe_add
import probe.probe_pointer_bits
import smoke.smokeResult

@CName("Java_smoke_AndroidProbe_nativeBits")
fun nativeBits(env: COpaquePointer?, receiver: COpaquePointer?): Int {
    smokeResult(probe_add(19, 23))
    return probe_pointer_bits()
}
