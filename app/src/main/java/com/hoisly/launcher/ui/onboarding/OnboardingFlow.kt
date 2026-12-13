package com.hoisly.launcher.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import com.hoisly.launcher.ui.settings.SettingsActions
import com.hoisly.launcher.ui.settings.SettingsViewModel

/** Hello hands over to the first list with a crossfade (the word has already faded out). */
private const val HELLO_FADE_IN_MS = 600
private const val HELLO_FADE_OUT_MS = 300

/** A step slides over the next like an iOS push; the leaving page fades fast so two pages never show through each other. */
private const val STEP_SLIDE_MS = 320
private const val STEP_FADE_OUT_MS = 140
private const val STEP_FADE_IN_MS = 200
private const val STEP_FADE_IN_DELAY_MS = 90

/** What the setup knows about the device, from the activity (refreshed in onResume). */
fun SettingsActions.setupState(): SetupSystemState = SetupSystemState(
    isDefaultHome = isDefaultHome,
    homeRoleAvailable = isHomeRoleAvailable,
    hasWallpaperAccess = hasWallpaperAccess,
)

/**
 * The first-run setup ([OnboardingMode.Full]) or "Finish Setting Up" ([OnboardingMode.FinishSetup]).
 *
 * It is laid out like an iPhone's Setup Assistant: the handwritten "hello" over the wallpaper, then one
 * question per screen (language, data & privacy, the system permissions, icon look) with "Back" at the top
 * left, and "Welcome" last. The wallpaper is a single fixed backdrop under the whole flow; the steps are
 * transparent pages that slide over it.
 *
 * The steps come from [onboardingSteps] over the live system state, so a step whose job got done
 * outside (home role granted, access given) disappears and the flow moves on. The current step is
 * saved, so recreation (language change) and process death return to the same step without replaying
 * Hello. Each step applies its action immediately; [onFinish] runs after the last one (Get Started on Welcome
 * in the full setup).
 */
@Composable
fun OnboardingFlow(vm: SettingsViewModel, actions: SettingsActions, mode: OnboardingMode, onFinish: () -> Unit) {
    fun steps(): List<OnboardingStep> = onboardingSteps(actions.setupState(), mode)

    val steps = steps()
    var current by rememberSaveable { mutableStateOf(steps.firstOrNull() ?: OnboardingStep.Appearance) }
    var finished by remember { mutableStateOf(false) }

    fun go(step: OnboardingStep?) {
        when {
            finished -> Unit
            step == null -> {
                finished = true
                onFinish()
            }
            else -> current = step
        }
    }

    /** Leaves [from]; a second tap during the transition (already left) is ignored. */
    fun next(from: OnboardingStep) {
        if (current != from) return
        go(nextStep(from, steps()))
    }

    // Back from a system screen: a step whose job is now done moves on by itself.
    LaunchedEffect(steps) {
        if (current !in steps) go(resolveStep(current, steps))
    }

    val previous = previousStep(current, steps)
    // On Hello and Language back is not handled: it leaves the app, the setup stays unfinished.
    BackHandler(enabled = previous != null) { go(previous) }

    // The wallpaper stays bright while "hello" is written and deepens once there is text to read.
    val dim by animateFloatAsState(
        if (current == OnboardingStep.Hello) OnboardingStyle.DIM_HELLO else OnboardingStyle.DIM_STEPS,
        tween(OnboardingStyle.DIM_MS),
        label = "onboardingDim",
    )

    Box(Modifier.fillMaxSize()) {
        OnboardingBackground(dim = { dim })
        AnimatedContent(
            targetState = current,
            transitionSpec = { stepTransition(initialState, targetState) },
            label = "onboarding",
        ) { step ->
            val back: (() -> Unit)? = previousStep(step, steps)?.let { target -> { go(target) } }
            when (step) {
                OnboardingStep.Hello -> HelloScreen(onFinished = { next(step) })
                OnboardingStep.Language ->
                    LanguageStep(onSelect = actions::setAppLanguage, onContinue = { next(step) }, onBack = back)
                OnboardingStep.Privacy -> PrivacyStep(onContinue = { next(step) }, onBack = back)
                OnboardingStep.DefaultHome ->
                    DefaultHomeStep(onRequest = actions::requestDefaultHome, onSkip = { next(step) }, onBack = back)
                OnboardingStep.WallpaperAccess ->
                    WallpaperAccessStep(onRequest = actions::requestWallpaperAccess, onSkip = { next(step) }, onBack = back)
                OnboardingStep.Appearance -> AppearanceStep(vm, onNext = { next(step) }, onBack = back)
                OnboardingStep.Welcome -> WelcomeScreen(onContinue = { next(step) }, onBack = back)
            }
        }
    }
}

private fun stepTransition(from: OnboardingStep, to: OnboardingStep): ContentTransform {
    if (from == OnboardingStep.Hello) {
        return fadeIn(tween(HELLO_FADE_IN_MS)) togetherWith fadeOut(tween(HELLO_FADE_OUT_MS))
    }
    val slide = tween<IntOffset>(STEP_SLIDE_MS, easing = FastOutSlowInEasing)
    val leave = fadeOut(tween(STEP_FADE_OUT_MS))
    val enter = fadeIn(tween(STEP_FADE_IN_MS, delayMillis = STEP_FADE_IN_DELAY_MS))
    val push = to > from
    val transition = if (push) {
        (slideInHorizontally(slide) { it / 3 } + enter) togetherWith (slideOutHorizontally(slide) { -it / 4 } + leave)
    } else {
        (slideInHorizontally(slide) { -it / 4 } + enter) togetherWith (slideOutHorizontally(slide) { it / 3 } + leave)
    }
    transition.targetContentZIndex = if (push) 1f else -1f
    return transition
}
