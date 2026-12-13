package com.hoisly.launcher.ui.onboarding

import com.hoisly.launcher.ui.onboarding.OnboardingMode.FinishSetup
import com.hoisly.launcher.ui.onboarding.OnboardingMode.Full
import com.hoisly.launcher.ui.onboarding.OnboardingStep.DefaultHome
import com.hoisly.launcher.ui.onboarding.OnboardingStep.Hello
import com.hoisly.launcher.ui.onboarding.OnboardingStep.Privacy
import com.hoisly.launcher.ui.onboarding.OnboardingStep.Language
import com.hoisly.launcher.ui.onboarding.OnboardingStep.Preparing
import com.hoisly.launcher.ui.onboarding.OnboardingStep.WallpaperAccess
import com.hoisly.launcher.ui.onboarding.OnboardingStep.Welcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingStepsTest {
    private val fresh = SetupSystemState(isDefaultHome = false, homeRoleAvailable = true, hasWallpaperAccess = false)

    @Test
    fun freshInstallShowsEveryStep() {
        assertEquals(OnboardingStep.entries, onboardingSteps(fresh, Full))
    }

    @Test
    fun doneOrImpossibleStepsAreLeftOut() {
        assertFalse(DefaultHome in onboardingSteps(fresh.copy(isDefaultHome = true), Full))
        assertFalse(DefaultHome in onboardingSteps(fresh.copy(homeRoleAvailable = false), Full))
        assertFalse(WallpaperAccess in onboardingSteps(fresh.copy(hasWallpaperAccess = true), Full))
                    }

    @Test
    fun forwardAndBackSkipMissingSteps() {
        val steps = onboardingSteps(fresh.copy(isDefaultHome = true), Full)
        assertEquals(Privacy, nextStep(Language, steps))
        assertEquals(WallpaperAccess, nextStep(Privacy, steps))
        assertEquals(Preparing, nextStep(WallpaperAccess, steps))
        assertEquals(Welcome, nextStep(Preparing, steps))
        assertEquals(Privacy, previousStep(WallpaperAccess, steps))
        assertEquals(Language, previousStep(Privacy, steps))
        assertNull(nextStep(Welcome, steps))
    }

    @Test
    fun backLeavesTheFlowOnLanguageAndHello() {
        val steps = onboardingSteps(fresh, Full)
        assertNull(previousStep(Language, steps))
        assertNull(previousStep(Hello, steps))
    }

    @Test
    fun noWayBackOnceTheHomeScreenIsBeingInstalled() {
        val steps = onboardingSteps(fresh, Full)
        assertNull(previousStep(Preparing, steps))
        assertNull(previousStep(Welcome, steps))
    }

    @Test
    fun finishSetupNeverShowsTheFactoryInstall() {
        assertFalse(Preparing in onboardingSteps(fresh, FinishSetup))
    }

    @Test
    fun welcomeIsTheLastStepAndHelloTheFirst() {
        val steps = onboardingSteps(fresh, Full)
        assertEquals(Hello, steps.first())
        assertEquals(Welcome, steps.last())
    }

    @Test
    fun returningFromSystemScreenMovesOnOnlyWhenDone() {
        val granted = onboardingSteps(fresh.copy(isDefaultHome = true), Full)
        assertEquals(WallpaperAccess, resolveStep(DefaultHome, granted))
        val refused = onboardingSteps(fresh, Full)
        assertEquals(DefaultHome, resolveStep(DefaultHome, refused))
        val accessGiven = onboardingSteps(fresh.copy(hasWallpaperAccess = true), Full)
        assertEquals(Preparing, resolveStep(WallpaperAccess, accessGiven))
    }

    @Test
    fun finishSetupListsSkippedEssentials() {
        assertEquals(listOf(DefaultHome, WallpaperAccess), finishSetupItems(fresh))
        assertEquals(listOf(WallpaperAccess), finishSetupItems(fresh.copy(isDefaultHome = true)))
        assertEquals(listOf(WallpaperAccess), finishSetupItems(fresh.copy(homeRoleAvailable = false)))
        assertTrue(finishSetupItems(fresh.copy(isDefaultHome = true, hasWallpaperAccess = true)).isEmpty())
        assertEquals(finishSetupItems(fresh), onboardingSteps(fresh, FinishSetup))
    }

    @Test
    fun finishSetupEndsWhenLastItemIsDone() {
        val steps = onboardingSteps(fresh.copy(isDefaultHome = true, hasWallpaperAccess = true), FinishSetup)
        assertNull(resolveStep(WallpaperAccess, steps))
        assertNull(previousStep(DefaultHome, onboardingSteps(fresh, FinishSetup)))
    }
}
