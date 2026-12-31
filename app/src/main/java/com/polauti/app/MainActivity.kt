package com.polauti.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.polauti.app.ui.theme.PolaUtiColors
import com.polauti.app.ui.theme.PolaUtiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PolaUtiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = PolaUtiColors.WarmLinen,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = "Pola Uti")
                    }
                }
            }
        }
    }
}
