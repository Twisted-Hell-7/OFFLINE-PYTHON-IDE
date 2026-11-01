package dev.cue.offlinepythonide

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.cue.offlinepythonide.domain.PythonRuntime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RuntimeTestEntryPoint {
    fun pythonRuntime(): PythonRuntime
}

@RunWith(AndroidJUnit4::class)
class AndroidRuntimeSmokeTest {
    @Test
    fun editorScreenLaunches() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withText("Run")).check(matches(isDisplayed()))
        }
    }

    @Test
    fun embeddedPythonExecutesAndReportsSyntaxErrors() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val runtime = EntryPointAccessors.fromApplication(context, RuntimeTestEntryPoint::class.java).pythonRuntime()
        val ok = runtime.execute("print('runtime-ok')", "instrumentation-smoke", context.filesDir.absolutePath, emptyList(), 5_000)
        assertTrue(ok.succeeded)
        assertEquals("runtime-ok\n", ok.stdout)

        val syntax = runtime.execute("if :", "syntax-smoke", context.filesDir.absolutePath, emptyList(), 5_000)
        assertEquals("SyntaxError", syntax.errorType)
        assertTrue(syntax.stderr.contains("SyntaxError"))
    }
}
