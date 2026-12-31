package io.github.vkrv.pinmover.locationclient

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/**
 * Tiny separate app used only as a location client during instrumented tests.
 */
class ClientActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(
            TextView(this).apply {
                text = getString(R.string.client_blurb)
                textSize = 18f
                setPadding(48, 48, 48, 48)
            },
        )
    }
}
