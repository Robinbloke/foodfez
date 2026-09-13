package com.foodfez.app

import android.app.Application
import com.foodfez.app.data.OcrService
import com.foodfez.app.data.RecipeRepository

class FoodFezApplication : Application() {
    lateinit var repository: RecipeRepository
        private set
    lateinit var ocrService: OcrService
        private set

    override fun onCreate() {
        super.onCreate()
        repository = RecipeRepository(this)
        repository.initialize()
        ocrService = OcrService(this)
    }
}
