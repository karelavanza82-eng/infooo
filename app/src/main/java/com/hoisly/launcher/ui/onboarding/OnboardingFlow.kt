package com.hoisly.launcher.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import com.hoisly.launcher.ui.settings.SettingsActions
import com.hoisly.launcher.ui.settings.SettingsViewModel

/** Hello hands over to the first list: the word has already flown off, the list springs up from slightly small. */
private const val HELLO_FADE_IN_MS = 520
private const val HELLO_FADE_OUT_MS = 220
private const val HELLO_SCALE_FROM = 0.92f

/** The backdrop's gold light: strongest on Hello and Welcome, softer behind the lists. */
private const val GLOW_HELLO = 1f
private const val GLOW_STEPS = 0.30f
private const val GLOW_PREPARING = 0.55f
private const val GLOW_WELCOME = 0.15f
private const val BACKDROP_MS = 900
private const val WALLPAPER_REVEAL_MS = 1100

/** A step slides over the next like an iOS push, with a spring; the leaving page fades fast so two pages never show through each other. */
private const val STEP_DAMPING = 0.86f
private const val STEP_STIFFNESS = Spring.StiffnessMediumLow
private const val STEP_FADE_OUT_MS = 140
private const val STEP_FADE_IN_MS = 200
private const val STEP_FADE_IN_DELAY_MS = 80
private const val WELCOME_FADE_MS = 800

/** What the setup knows about the device, from the activity (refreshed in onResume). */
fun SettingsActions.setupState(): SetupSystemState = SetupSystemState(
    isDefaultHome = isDefaultHome,
    homeRoleAvailable = isHomeRoleAvailable,
    hasWallpaperAccess = hasWallpaperAccess,
)

/**
 * The first-run setup ([OnboardingMode.Full]) or "Finish Setting Up" ([OnboardingMode.FinishSetup]).
 *
 * It follows an iPhone's Setup Assistant: "hello" in many languages on black, then one question per screen
 * (language, data & privacy, the system permissions) with "Back" at the top left, then "Setting Up" while the
 * factory Home Screen is installed (wallpaper, settings and layout of `res/raw/default_setup.json`, see
 * [FactorySetup]) and "Welcome" last, over the wallpaper the Home Screen will have. The backdrop is a single
 * fixed layer under the whole flow; the steps are transparent pages that spring over it.
 *
 * The steps come from [onboardingSteps] over the live system state, so a step whose job got done
 * outside (home role granted, access given) disappears and the flow moves on. The current step is
 * saved, so recreation (language change) and process death return to the same step without replaying
 * Hello. Each step applies its action immediately; [onFinish] runs after the last one (Get Started on Welcome
 * in the full setup).
 */
@Composable
fun OnboardingFlow(vm: SettingsViewModel, actions: SettingsActions, mode: OnboardingMode, onFinish: () -> Unit) {
    val context = LocalContext.current
    fun steps(): List<OnboardingStep> = onboardingSteps(actions.setupState(), mode)

    val steps = steps()
    var current by rememberSaveable { mutableStateOf(steps.firstOrNull() ?: OnboardingStep.Language) }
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

    // Read in the draw phase by the backdrop: animating them never recomposes the flow.
    val glow = animateFloatAsState(
        when (current) {
            OnboardingStep.Hello -> GLOW_HELLO
            OnboardingStep.Preparing -> GLOW_PREPARING
            OnboardingStep.Welcome -> GLOW_WELCOME
            else -> GLOW_STEPS
        },
        tween(BACKDROP_MS),
        label = "onboardingGlow",
    )
    val wallpaper = animateFloatAsState(
        if (current == OnboardingStep.Welcome) 1f else 0f,
        tween(WALLPAPER_REVEAL_MS),
        label = "onboardingWallpaper",
    )

    Box(Modifier.fillMaxSize()) {
        OnboardingBackground(glow = { glow.value }, wallpaper = { wallpaper.value })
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
                OnboardingStep.Preparing ->
                    PreparingScreen(work = { FactorySetup.apply(context, vm.settings) }, onDone = { next(step) })
                OnboardingStep.Welcome -> WelcomeScreen(onContinue = { next(step) })
            }
        }
    }
}

private fun stepTransition(from: OnboardingStep, to: OnboardingStep): ContentTransform {
    if (from == OnboardingStep.Hello) {
        return (fadeIn(tween(HELLO_FADE_IN_MS)) + scaleIn(spring(0.7f, Spring.StiffnessLow), initialScale = HELLO_SCALE_FROM)) togetherWith
            fadeOut(tween(HELLO_FADE_OUT_MS))
    }
    // The Home Screen has just been installed: dissolve into Welcome instead of pushing.
    if (to == OnboardingStep.Welcome || from == OnboardingStep.Preparing) {
        return fadeIn(tween(WELCOME_FADE_MS)) togetherWith fadeOut(tween(WELCOME_FADE_MS / 2))
    }
    val slide = spring<IntOffset>(STEP_DAMPING, STEP_STIFFNESS, IntOffset.VisibilityThreshold)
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
