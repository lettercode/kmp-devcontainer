package smoke

import kotlin.test.Test
import kotlin.test.assertEquals

class AppleSmokeTest {
    @Test
    fun commonCodeCallsCInteropOnAppleTargets() {
        assertEquals("KMP_APPLE_SMOKE_OK", appleSmokeResult(19, 23))
    }
}
