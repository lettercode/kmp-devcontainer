package smoke

import kotlin.test.Test
import kotlin.test.assertEquals

class RustJniTest {
    @Test
    fun callsRustThroughJni() {
        val library = checkNotNull(System.getenv("KMP_RUST_LIB")) {
            "KMP_RUST_LIB must point to the Rust JNI library."
        }
        System.load(library)
        assertEquals(42, Rust.add(19, 23))
    }
}
