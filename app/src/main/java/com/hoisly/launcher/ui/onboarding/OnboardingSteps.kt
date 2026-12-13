package com.hoisly.launcher.ui.onboarding

/**
 * Screens of the first-run setup, in the order they are shown: the order of an iPhone's Setup Assistant
 * (hello, language, data & privacy, the system permissions, "Setting Up" while the factory Home Screen is
 * installed, and "Welcome" last).
 */
enum class OnboardingStep { Hello, Language, Privacy, DefaultHome, WallpaperAccess, Preparing, Welcome }

/**
 * [Full] is the first-run setup. [FinishSetup] is opened from Settings and only repeats the
 * essentials the user skipped (see [finishSetupItems]).
 */
enum class OnboardingMode { Full, FinishSetup }

/** What the device already provides; read again whenever the settings activity resumes. */
data class SetupSystemState(
    val isDefaultHome: Boolean,
    /** Whether Android lets apps ask for the home role at all. */
    val homeRoleAvailable: Boolean,
    val hasWallpaperAccess: Boolean,
)

private val SetupSystemState.needsDefaultHome: Boolean get() = !isDefaultHome && homeRoleAvailable

/** Skipped essentials, offered again by "Finish Setting Up" in Settings. */
fun finishSetupItems(state: SetupSystemState): List<OnboardingStep> = listOfNotNull(
    OnboardingStep.DefaultHome.takeIf { state.needsDefaultHome },
    OnboardingStep.WallpaperAccess.takeIf { !state.hasWallpaperAccess },
)

/** Steps worth showing right now: a step whose job is already done (or impossible) is left out. */
fun onboardingSteps(state: SetupSystemState, mode: OnboardingMode): List<OnboardingStep> = when (mode) {
    OnboardingMode.FinishSetup -> finishSetupItems(state)
    OnboardingMode.Full -> OnboardingStep.entries.filter { step ->
        when (step) {
            OnboardingStep.DefaultHome -> state.needsDefaultHome
            OnboardingStep.WallpaperAccess -> !state.hasWallpaperAccess
            else -> true
        }
    }
}

/** The step after [current], or `null` when the flow is over. */
fun nextStep(current: OnboardingStep, steps: List<OnboardingStep>): OnboardingStep? = steps.firstOrNull { it > current }

/**
 * The step "back" returns to, or `null` when back leaves the flow. Hello is never replayed, Language is the
 * first screen back can reach (like the first list of an iPhone's setup), and once the Home Screen is being
 * installed ([OnboardingStep.Preparing], then Welcome) there is no way back, like "Welcome to iPhone".
 */
fun previousStep(current: OnboardingStep, steps: List<OnboardingStep>): OnboardingStep? =
    if (current <= OnboardingStep.Language || current >= OnboardingStep.Preparing) null
    else steps.lastOrNull { it < current && it != OnboardingStep.Hello }

/**
 * Where to be after the steps were recomputed, e.g. back from the system dialog: the same step
 * if it is still needed, otherwise the next one (`null` = the flow is over).
 */
fun resolveStep(current: OnboardingStep, steps: List<OnboardingStep>): OnboardingStep? =
    if (current in steps) current else nextStep(current, steps)
