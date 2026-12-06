package smoke

expect fun appleProbeAdd(left: Int, right: Int): Int

fun appleSmokeResult(left: Int, right: Int): String {
    check(appleProbeAdd(left, right) == 42) { "Expected the C interop function to return 42" }
    return "KMP_APPLE_SMOKE_OK"
}
