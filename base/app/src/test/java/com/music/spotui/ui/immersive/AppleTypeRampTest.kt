package com.music.spotui.ui.immersive

import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Immersive look's type against Apple's own numbers: the Dynamic Type ramp at the Large
 * (default) content size, and the SF Pro tracking table from HIG > Typography. If one of these
 * fails, the app has drifted from the ramp — either the table or this test is wrong, not both.
 * Plain JVM: nothing here reads the app's settings.
 */
class AppleTypeRampTest {
    @Test fun sizesAndLeadingAreTheRampsOwn() {
        // Large Title, Title 2, Title 3, Callout, Subhead, Caption 1, at the Large size.
        assertStep(AppleTypeRamp.LARGE_TITLE, 34f, 41f)
        assertStep(AppleTypeRamp.TITLE, 22f, 28f)
        assertStep(AppleTypeRamp.HEADLINE, 20f, 25f)
        assertStep(AppleTypeRamp.BODY, 16f, 21f)
        assertStep(AppleTypeRamp.SUBHEAD, 15f, 20f)
        assertStep(AppleTypeRamp.CAPTION, 12f, 16f)
    }

    @Test fun trackingIsTheSFProTable() {
        // 34 -> +0.40, 30 -> +0.40, 22 -> -0.26, 20 -> -0.45, 16 -> -0.31, 15 -> -0.23, 12 -> 0.
        assertEquals(0.40f, AppleTypeRamp.LARGE_TITLE.tracking, 0.001f)
        assertEquals(0.40f, AppleTypeRamp.LYRIC.tracking, 0.001f)
        assertEquals(-0.26f, AppleTypeRamp.TITLE.tracking, 0.001f)
        assertEquals(-0.45f, AppleTypeRamp.HEADLINE.tracking, 0.001f)
        assertEquals(-0.31f, AppleTypeRamp.BODY.tracking, 0.001f)
        assertEquals(-0.23f, AppleTypeRamp.SUBHEAD.tracking, 0.001f)
        assertEquals(0f, AppleTypeRamp.CAPTION.tracking, 0.001f)
    }

    @Test fun weightsStayTheApps() {
        assertEquals(FontWeight.Bold, AppleTypeRamp.LARGE_TITLE.weight)
        assertEquals(FontWeight.Bold, AppleTypeRamp.TITLE.weight)
        assertEquals(FontWeight.SemiBold, AppleTypeRamp.HEADLINE.weight)
        assertEquals(FontWeight.Normal, AppleTypeRamp.BODY.weight)
    }

    @Test fun everyStepHasRoomForItsText() {
        // A leading under its own size would clip the line at any font scale.
        for (step in listOf(
            AppleTypeRamp.LARGE_TITLE, AppleTypeRamp.TITLE, AppleTypeRamp.HEADLINE,
            AppleTypeRamp.BODY, AppleTypeRamp.SUBHEAD, AppleTypeRamp.CAPTION, AppleTypeRamp.LYRIC,
        )) {
            assertTrue("leading ${step.leading} vs size ${step.size}", step.leading > step.size)
        }
    }

    private fun assertStep(step: AppleTypeRamp.Step, size: Float, leading: Float) {
        assertEquals(size, step.size, 0.001f)
        assertEquals(leading, step.leading, 0.001f)
    }
}
