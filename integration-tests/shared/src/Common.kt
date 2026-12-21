package smoke

fun smokeResult(value: Int): String {
    check(value == 42) { "Expected 42, got $value" }
    return "KMP_SMOKE_OK"
}
