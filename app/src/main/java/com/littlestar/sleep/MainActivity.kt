package com.littlestar.sleep

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
            val vm: SleepViewModel = viewModel(
                factory = SleepViewModel.Factory(app.applicationContext, app.repository)
            )
            val themeMode by vm.themeMode.collectAsStateWithLifecycle()
            val ultraDark by vm.ultraDarkNight.collectAsStateWithLifecycle()
            LittleStarSleepTheme(themeMode = themeMode, ultraDarkNight = ultraDark) {
                SleepApp(viewModel = vm)
            }
        }
    }
}
