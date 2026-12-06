package com.example.vindicaapp

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VindicaNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun lithuanianHomeRoutesAndBackNavigationAreAvailable() {
        compose.onNodeWithText("VINDICA").assertIsDisplayed()
        compose.onNodeWithText("Įrašai").performClick()
        compose.onNodeWithText("Importuoti banko išrašą").assertIsDisplayed()
        compose.onNodeWithText("Atgal").performClick()
        compose.onNodeWithText("Mėnesinės operacijos").performClick()
        compose.onNodeWithText("Mėnesinės operacijos").assertIsDisplayed()
        compose.onNodeWithText("Atgal").performClick()
        compose.onNodeWithText("Metiniai rezultatai").performClick()
        compose.onNodeWithText("Metiniai rezultatai").assertIsDisplayed()
        compose.onNodeWithText("Atgal").performClick()
        compose.onNodeWithText("Išsaugoti įrašai").performClick()
        compose.onNodeWithText("Išsaugoti įrašai").assertIsDisplayed()
    }
}
