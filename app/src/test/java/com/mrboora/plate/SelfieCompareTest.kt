package com.mrboora.plate

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.mrboora.plate.data.SelfieAlign
import com.mrboora.plate.data.Selfies
import com.mrboora.plate.ui.components.SelfieCompare
import com.mrboora.plate.ui.theme.PlateTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class SelfieCompareTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val today = LocalDate.now().toEpochDay()

    private fun photo(day: Long) {
        val bmp = Bitmap.createBitmap(600, 750, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFC99A86.toInt()) }
        Selfies.file(ctx, day).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    @Test fun adjustmentIsSavedPerPhotoAndForgottenWithIt() {
        assertTrue(Selfies.tweak(ctx, 5).isNone)
        val t = SelfieAlign.Tweak(1.08f, 0.25f, -0.1f, -7.5f)
        Selfies.setTweak(ctx, 5, t)
        assertEquals(t, Selfies.tweak(ctx, 5))
        Selfies.delete(ctx, 5)
        assertTrue(Selfies.tweak(ctx, 5).isNone)
    }

    @Test fun savedTextReadsTheSameOnAnyPhoneLanguage() {
        val was = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            val t = SelfieAlign.Tweak(1.25f, 0.5f, 0f, 3f)
            assertEquals(t, SelfieAlign.Tweak.parse(t.text()))
        } finally { java.util.Locale.setDefault(was) }
    }

    @Test fun distanceGapOnlyWhenClear() {
        val near = SelfieAlign.Eyes(0.5f, 0.4f, 0.26f)
        val far = SelfieAlign.Eyes(0.5f, 0.4f, 0.20f)
        assertEquals(30, SelfieAlign.distanceGap(far, near))
        assertNull(SelfieAlign.distanceGap(far, SelfieAlign.Eyes(0.5f, 0.4f, 0.22f)))   // 10%: not worth a note
        assertNull(SelfieAlign.distanceGap(null, near))
    }

    @Test fun fadeAdjustAndTips() {
        photo(today - 42); photo(today)
        rule.setContent { PlateTheme { SelfieCompare(listOf(today - 42, today), 0) {} } }
        rule.onNodeWithText("BEFORE / AFTER").assertIsDisplayed()
        rule.onNodeWithText("Fade").performClick()
        rule.onNodeWithText("Adjust").performClick()
        rule.onNodeWithText("Save").assertIsDisplayed()
        rule.onNodeWithText("Size 100% · Turn +0°").assertIsDisplayed()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithText("BEFORE / AFTER").assertIsDisplayed()
        rule.onNodeWithText("Photo tips").performClick()
        rule.onNodeWithText("PHOTO TIPS").assertIsDisplayed()
    }
}
