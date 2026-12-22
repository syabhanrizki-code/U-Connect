
package com.uconnect.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.uconnect.app.core.navigation.AppNavHost
import com.uconnect.app.core.theme.UConnectTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            UConnectTheme {
                AppNavHost()
            }
        }
    }
}
