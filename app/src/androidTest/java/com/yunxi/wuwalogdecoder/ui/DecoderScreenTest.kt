package com.yunxi.wuwalogdecoder.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.yunxi.wuwalogdecoder.R
import com.yunxi.wuwalogdecoder.ui.theme.WuWaLogDecoderTheme
import org.junit.Rule
import org.junit.Test

class DecoderScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun authorizationScreen_hasVisibleContentAndPassesAccessibilityChecks() {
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
                    onRequestOutput = {},
                    onCancel = {},
                    onClear = {},
                    onOpenResult = {},
                    onShareResult = {},
                    onMessageConsumed = {},
                )
            }
        }

        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.access_title),
        ).assertIsDisplayed()
        composeRule.enableAccessibilityChecks()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }
}
