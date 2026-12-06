package smoke

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle

class AndroidProbe : Instrumentation() {
    private external fun nativeBits(): Int
    private var testNative = false

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        testNative = arguments?.getString("native") == "true"
        start()
    }

    override fun onStart() {
        val result = Bundle()
        val message = smokeResult(19 + 23)
        if (testNative) {
            System.loadLibrary("smoke")
            result.putString("probe", "$message ${nativeBits()}")
        } else {
            result.putString("probe", message)
        }
        finish(Activity.RESULT_OK, result)
    }
}
