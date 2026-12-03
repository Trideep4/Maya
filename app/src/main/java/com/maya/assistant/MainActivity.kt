package com.maya.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maya.assistant.ui.HomeScreen
import com.maya.assistant.ui.MainViewModel
import com.maya.assistant.ui.MayaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MayaTheme { HomeScreen(viewModel<MainViewModel>()) } }
    }
}
