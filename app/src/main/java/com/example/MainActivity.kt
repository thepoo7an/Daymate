package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.daymate.app.DayMateApplication
import com.daymate.app.presentation.MainViewModel
import com.daymate.app.presentation.navigation.DayMateApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as DayMateApplication).container
        val targetTab = intent?.getStringExtra("target_tab")
        setContent {
            val vm: MainViewModel = viewModel(factory = MainViewModel.Factory(container))
            DayMateApp(
                container = container,
                viewModel = vm,
                initialTabRoute = targetTab
            )
        }
    }
}
