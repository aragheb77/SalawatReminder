package app.salahreminder.ui

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import androidx.lifecycle.Lifecycle

/**
 * A minimal cold-start smoke test.
 *
 * Keep assertions focused on lifecycle startup so a failure points at Application /
 * Activity initialization rather than a UI-specific interaction or rendering detail.
 */
@RunWith(AndroidJUnit4::class)
class MainActivityStartupTest {
    @Test
    fun mainActivityReachesResumedStateOnColdStart() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            scenario.onActivity { activity ->
                assertFalse("MainActivity unexpectedly finished during startup", activity.isFinishing)
                assertFalse("MainActivity unexpectedly destroyed during startup", activity.isDestroyed)
            }
        }
    }
}
