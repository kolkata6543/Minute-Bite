package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.data.FoodItem
import com.example.ui.screens.FoodItemCard
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun greeting_screenshot() {
    val item = FoodItem(
        id = 1,
        name = "Tacos de Barbacoa",
        description = "Tasty beef tacos.",
        category = "Mexican",
        price = 11.20,
        imageUrl = "",
        prepTimeMinutes = 6,
        rating = 4.8,
        isAISpecial = true,
        chefNote = "AI Chef Recommended Pick!"
    )
    composeTestRule.setContent { 
      MyApplicationTheme { 
        FoodItemCard(item = item, onAddToCart = {}) 
      } 
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }
}
