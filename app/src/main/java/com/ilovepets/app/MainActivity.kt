package com.ilovepets.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilovepets.app.data.ApiRepository
import com.ilovepets.app.data.DemoRepository
import com.ilovepets.app.ui.PetsApp
import com.ilovepets.app.ui.PetsTheme
import com.ilovepets.app.ui.PetsViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        val factory = viewModelFactory {
            initializer<PetsViewModel> {
                val api = BuildConfig.PETS_API_URL
                val repository = if (api.isEmpty()) DemoRepository(applicationContext)
                else ApiRepository(applicationContext, api)
                PetsViewModel(repository)
            }
        }
        val model = ViewModelProvider(this, factory)[PetsViewModel::class]
        setContent { PetsTheme { PetsApp(model) } }
    }
}
