package io.github.vkrv.pinmover

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.vkrv.pinmover.ui.PinMoverApp
import io.github.vkrv.pinmover.ui.theme.PinMoverTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PinMoverTheme {
                PinMoverApp()
            }
        }
    }
}
