package smoke

object Rust {
    external fun add(left: Int, right: Int): Int
}

fun main() {
    System.loadLibrary("smoke")
    println(smokeResult(Rust.add(19, 23)))
}
