package com.example.vindicaapp

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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

    @Test
    fun accountFormExplainsInvalidDateAndProtectsChangesWhenLeaving() {
        compose.onNodeWithText("Nustatymai").performClick()
        compose.onNodeWithText("Sąskaitos").performClick()
        compose.onNodeWithText("Pridėti sąskaitą").performClick()
        compose.onNodeWithText("Pavadinimas").performTextInput("Bandomoji")
        compose.onNodeWithText("Pradinio likučio data (YYYY-MM-DD)").performTextInput("2026-99-99")
        compose.onNodeWithText("Įveskite datą formatu YYYY-MM-DD.").assertExists()
        compose.onNodeWithText("Įrašyti").assertIsNotEnabled()

        compose.onNodeWithText("Atgal").performClick()
        compose.onNodeWithText("Atmesti pakeitimus?").assertIsDisplayed()
        compose.onNodeWithText("Tęsti redagavimą").performClick()
        compose.onNodeWithText("Bandomoji").assertExists()

        compose.onNodeWithText("Atgal").performClick()
        compose.onNodeWithText("Atmesti").performClick()
        compose.onNodeWithText("Sąskaitos").assertIsDisplayed()
    }
}
