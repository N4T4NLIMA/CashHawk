package com.fabio.cashcontrol

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.fabio.cashcontrol.ui.App
import com.fabio.cashcontrol.ui.AppViewModel
import com.fabio.cashcontrol.ui.theme.CashHawkTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CashHawkTheme { App(viewModel) }
        }
    }
}
