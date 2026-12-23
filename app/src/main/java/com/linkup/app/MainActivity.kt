package com.linkup.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.linkup.app.ui.AppRoot
import com.linkup.app.ui.LinkUpViewModel

class MainActivity : ComponentActivity() {
    private val vm: LinkUpViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        vm.handleDeepLink(intent?.data)
        setContent {
            AppRoot(vm = vm)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        vm.handleDeepLink(intent.data)
    }
}