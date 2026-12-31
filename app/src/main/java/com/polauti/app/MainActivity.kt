package com.polauti.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.polauti.app.ui.navigation.PolaUtiNavHost
import com.polauti.app.ui.theme.PolaUtiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PolaUtiTheme {
                PolaUtiNavHost()
            }
        }
    }
}
