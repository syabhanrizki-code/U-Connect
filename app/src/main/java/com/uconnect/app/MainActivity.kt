package com.uconnect.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.uconnect.app.core.components.UConnectLaunchSplashOverlay
import com.uconnect.app.core.navigation.AppNavHost
import com.uconnect.app.core.theme.UConnectTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            UConnectTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    AppNavHost()
                    UConnectLaunchSplashOverlay()
                }
            }
        }
    }
}
