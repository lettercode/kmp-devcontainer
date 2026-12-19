package smoke

import kotlin.test.Test
import kotlin.test.assertEquals

class SmokeTest {
    @Test
    fun sharedCodeRuns() {
        assertEquals("KMP_SMOKE_OK", smokeResult(19 + 23))
    }
}
