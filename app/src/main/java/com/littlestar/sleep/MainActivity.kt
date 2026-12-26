package com.littlestar.sleep

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.littlestar.sleep.ui.SleepApp
import com.littlestar.sleep.ui.SleepViewModel
import com.littlestar.sleep.ui.theme.LittleStarSleepTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as SleepApplication
        setContent {
            LittleStarSleepTheme {
                val vm: SleepViewModel = viewModel(
                    factory = SleepViewModel.Factory(app.applicationContext, app.repository)
                )
                SleepApp(viewModel = vm)
            }
        }
    }
}
