package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.game.core.MatchSummary
import com.example.game.core.SaveManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name resource is Spin Evo`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Spin Evo", appName)
    }

    @Test
    fun `save manager persists inside Android app filesDir`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = SaveManager(context.filesDir)
        val initial = manager.load()
        val (saved, isNew) = manager.recordMatchResult(
            initial,
            MatchSummary(
                survivalTimeSec = 92f,
                waveReached = 4,
                kills = 85,
                score = 1350,
                highestLevel = 6,
                strongestWeaponLabel = "Thanh Phong Kiếm Lv.3",
                strongestWeaponLevel = 3,
                evolvedCount = 0,
                isNewRecord = false
            )
        )
        assertTrue(isNew)
        val reloaded = manager.load()
        assertEquals(saved.bestSurvivalSec, reloaded.bestSurvivalSec, 0.01f)
        assertEquals(saved.totalKills, reloaded.totalKills)
    }
}
