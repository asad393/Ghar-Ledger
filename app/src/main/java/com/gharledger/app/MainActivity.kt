package com.gharledger.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gharledger.app.ui.AppViewModel
import com.gharledger.app.ui.GharApp
import com.gharledger.app.ui.theme.GharTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as GharLedgerApp).container
        setContent {
            val vm: AppViewModel = viewModel { AppViewModel(container) }
            val mode by vm.themeMode.collectAsState()
            val dark = when (mode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            GharTheme(darkTheme = dark) {
                GharApp(vm)
            }
        }
    }
}
