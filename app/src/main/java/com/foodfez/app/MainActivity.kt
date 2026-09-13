package com.foodfez.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.foodfez.app.ui.navigation.FoodFezNavHost
import com.foodfez.app.ui.theme.FoodFezTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FoodFezApplication
        app.repository.reloadRecipes()
        setContent {
            FoodFezTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    FoodFezNavHost(
                        repository = app.repository,
                        ocrService = app.ocrService
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as FoodFezApplication).repository.reloadRecipes()
    }
}
