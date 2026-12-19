package com.hoisly.launcher.lockscreen

/** Lock-screen widgets were removed. Only the ids below stay, so saved preferences still load. */
internal const val LOCK_WIDGET_NONE = "none"
internal const val LOCK_CLOCK_WIDGET_AUTO = "auto"
internal val LockWidgetIds: Set<String> = setOf(LOCK_WIDGET_NONE, "info")
