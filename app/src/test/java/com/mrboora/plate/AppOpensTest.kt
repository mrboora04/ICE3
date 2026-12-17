package com.mrboora.plate

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The app's main state starts without crashing (2.16.6 crashed on opening: the first init block
 * read the week-burn state before it was declared). Kotlin runs init blocks and properties top to
 * bottom, so a test that only builds the ViewModel catches this kind of mistake.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppOpensTest {
    @Test fun viewModelStarts() {
        val vm = PlateViewModel(ApplicationProvider.getApplicationContext<Application>())
        assertNotNull(vm.weekBurn.value)
    }
}
