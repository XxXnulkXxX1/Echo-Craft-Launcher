package com.echocraft.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.echocraft.launcher.ui.EchoCraftRoot
import com.echocraft.launcher.ui.LauncherViewModel
import com.echocraft.launcher.ui.theme.EchoBg
import com.echocraft.launcher.ui.theme.EchoCraftTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as EchoCraftApp).container
        setContent {
            EchoCraftTheme {
                Surface(modifier = Modifier.fillMaxSize().background(EchoBg)) {
                    EchoCraftRoot(viewModel<LauncherViewModel>(factory = LauncherViewModel.factory(container)))
                }
            }
        }
    }
}
