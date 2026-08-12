package com.wuwalogdecoder.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.wuwalogdecoder.R
import com.wuwalogdecoder.ui.theme.WuWaLogDecoderTheme
import org.junit.Rule
import org.junit.Test

class DecoderScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun homeScreen_hasVisibleContentAndPassesAccessibilityChecks() {
        composeRule.setContent {
            WuWaLogDecoderTheme {
                DecoderScreen(
                    state = DecoderUiState(),
                    onPickLog = {},
                    onRequestShizuku = {},
                    onOpenShizuku = {},
                    onRequestRoot = {},
                    onServerSelected = {},
                    onRefreshLogs = {},
                    onSelectGameLog = {},
                    onSetBatchSelection = {},
                    onBatchDecrypt = {},
                    onRequestOutput = {},
                    onCancel = {},
                    onClear = {},
                    onOpenResult = {},
                    onShareResult = {},
                    onOpenOutputFolder = {},
                    onChooseOutputDirectory = {},
                    onLanguageSelected = {},
                    onThemeModeSelected = {},
                    onDynamicColorChanged = {},
                    onOpenHistory = {},
                    onDeleteHistory = { _, _ -> },
                    onOpenBilibili = {},
                    onOpenQqGroup = {},
                    onMessageConsumed = {},
                )
            }
        }

        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.home_not_connected),
        ).assertIsDisplayed()
        composeRule.enableAccessibilityChecks()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }
}
