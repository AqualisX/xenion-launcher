package com.xenoorigin.xenion.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi")
class SettingsPageTest {
    @get:Rule(order = -1) val apps = TestApps()
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    /** About holds the game log and the crash report: on a phone held sideways its icon must not be below the edge. */
    @Test fun everySectionIsInSightOnALowScreen() {
        val vm = apps.start()
        rule.mainClock.autoAdvance = false
        rule.setContent { Box(Modifier.size(440.dp, 260.dp)) { SettingsPage(vm) } }
        rule.mainClock.advanceTimeBy(2_000)
        for (s in SettingsSection.entries) rule.onNode(hasContentDescription(s.label + if (s == SettingsSection.APPEARANCE) ", selected" else "") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).assertIsDisplayed()
    }
}
