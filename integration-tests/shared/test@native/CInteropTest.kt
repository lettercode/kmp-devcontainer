@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package smoke

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.cinterop.COpaquePointerVar
import kotlinx.cinterop.sizeOf
import probe.probe_add
import probe.probe_pointer_bits

class CInteropTest {
    @Test
    fun callsCFunctions() {
        assertEquals(42, probe_add(19, 23))

        val pointerBits = probe_pointer_bits()
        assertEquals(sizeOf<COpaquePointerVar>().toInt() * 8, pointerBits)
        println("KMP_C_INTEROP_OK $pointerBits")
    }
}
