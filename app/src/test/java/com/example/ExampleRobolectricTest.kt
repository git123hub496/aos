package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.state.LuminaViewModel
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun `app name and home intent filter are configured`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected aOS app_name", appName == "aOS")

    val homeIntent =
      Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_HOME)
        `package` = context.packageName
      }
    val resolved = context.packageManager.queryIntentActivities(homeIntent, 0)
    assertNotNull(resolved)
    assertTrue("MainActivity must declare CATEGORY_HOME", resolved.isNotEmpty())
  }

  @Test
  fun `clicking edit button opens customize sheet without crashing`() {
    val vm = LuminaViewModel()
    vm.setEditMode(true)

    composeRule.setContent {
      LuminaOsRoot(viewModel = vm)
    }

    composeRule.onNodeWithTag("edit_add_btn").assertIsDisplayed()
    composeRule.onNodeWithTag("edit_add_btn").performClick()
    composeRule.mainClock.advanceTimeBy(500)
    assertTrue("Expected widgetDrawerOpen to become true", vm.uiState.value.widgetDrawerOpen)
    composeRule.onNodeWithTag("customize_home_sheet").assertIsDisplayed()
  }
}
