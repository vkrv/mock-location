package io.github.vkrv.pinmover.setupcheck

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class SetupCheckActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(
            TextView(this).apply {
                text = getString(R.string.app_name)
                textSize = 20f
                setPadding(48, 48, 48, 48)
            },
        )
    }
}
