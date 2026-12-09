package app.salahreminder.ui

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/** Catch installable APKs that compile but crash during Application/Activity startup. */
@RunWith(AndroidJUnit4::class)
class LaunchSmokeTest {
    @Test
    fun mainActivityLaunchesAndCreatesWindow() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull("Main Activity must have a window/decor view", activity.window.decorView)
            }
        }
    }
}
