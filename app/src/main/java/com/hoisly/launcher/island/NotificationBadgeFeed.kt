package com.hoisly.launcher.island

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import android.content.Context
import com.hoisly.launcher.data.BadgeNotification
import com.hoisly.launcher.data.profileId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Cumulative per-app notification totals by [com.hoisly.launcher.data.badgeKey], published by the
 * connected [IslandListenerService]. Totals persist locally; the published feed is empty while
 * badges are off or the listener is disconnected.
 */
object NotificationBadgeFeed {
    private val mutable = MutableStateFlow<Map<String, Long>>(emptyMap())
    val counts: StateFlow<Map<String, Long>> = mutable

    internal fun publish(value: Map<String, Long>): Unit {
        mutable.value = value
    }

    private const val OPTIONS = "notification_badge_options"
    private const val FOLLOW = "follow_notifications"
    private val followMutable = MutableStateFlow(true)
    /** true = badge hanya menghitung notifikasi yang masih ada; false = total terus menumpuk. */
    val follow: StateFlow<Boolean> = followMutable

    internal var tracker: BadgeTracker? = null

    fun load(context: Context) {
        followMutable.value = context.getSharedPreferences(OPTIONS, Context.MODE_PRIVATE).getBoolean(FOLLOW, true)
    }

    fun setFollow(context: Context, value: Boolean) {
        context.getSharedPreferences(OPTIONS, Context.MODE_PRIVATE).edit().putBoolean(FOLLOW, value).apply()
        followMutable.value = value
        tracker?.refresh()
    }

    /** Nolkan badge satu aplikasi ([key] = badgeKey), atau semua kalau null. */
    fun reset(context: Context, key: String?) {
        val prefs = context.getSharedPreferences("notification_badge_totals", Context.MODE_PRIVATE)
        val editor = prefs.edit()
        if (key != null) editor.remove(key)
        else prefs.all.forEach { (name, value) -> if (value is Long) editor.remove(name) }
        editor.apply()
        val custom = com.hoisly.launcher.island.CustomBadgeStore
        if (key != null) custom.set(context, key, null)
        else custom.counts.value.keys.toList().forEach { custom.set(context, it, null) }
        val live = tracker
        if (live != null) live.forget(key)
        else publish(if (key == null) emptyMap() else mutable.value - key)
    }
}

/**
 * The listener's badge bookkeeping, independent of the Island window. Keeps the minimal
 * [BadgeNotification] of each active notification by key (no text or extras are copied), adds
 * one to the persistent app total only for a new notification key, and coalesces UI updates.
 * Called on the main thread, like every listener callback.
 */
internal class BadgeTracker(private val service: NotificationListenerService) {
    private val main = Handler(Looper.getMainLooper())
    private val entries = LinkedHashMap<String, BadgeNotification>()
    private val totals = LinkedHashMap<String, Long>()
    private val countedActiveKeys = LinkedHashSet<String>()
    /** Notifikasi aktif yang dihitung badge: key notifikasi -> badgeKey aplikasi. */
    private val unread = LinkedHashMap<String, String>()
    private val prefs by lazy { service.getSharedPreferences("notification_badge_totals", Context.MODE_PRIVATE) }
    private var enabled = false
    private var connected = false
    private val flush = Runnable { publish() }

    init {
        NotificationBadgeFeed.tracker = this
    }

    fun refresh() {
        if (enabled && connected) publish()
    }

    fun forget(key: String?) {
        if (key == null) { totals.clear(); unread.clear() } else { totals.remove(key); unread.values.removeAll { it == key } }
        if (enabled && connected) publish()
    }

    /** Badges turned on or off in settings. Off drops everything and ignores events. */
    fun enabled(value: Boolean, active: () -> Array<StatusBarNotification>?): Unit {
        if (enabled == value) return
        NotificationBadgeFeed.load(service)
        enabled = value
        if (value && connected) reset(active()) else clear()
    }

    fun connected(active: Array<StatusBarNotification>?): Unit {
        connected = true
        NotificationBadgeFeed.load(service)
        if (enabled) reset(active)
    }

    fun disconnected(): Unit {
        connected = false
        clear()
    }

    fun posted(sbn: StatusBarNotification): Unit {
        if (!enabled || !connected) return
        val fresh = sbn.key !in countedActiveKeys
        entries[sbn.key] = sbn.badgeNotification()
        if (fresh) {
            countedActiveKeys += sbn.key
            eligibleKey(sbn)?.let { key ->
                unread[sbn.key] = key
                totals[key] = addSaturated(totals[key] ?: 0L, 1L)
                persist()
            }
        }
        schedule()
    }

    private fun eligibleKey(sbn: StatusBarNotification): String? {
        val item = sbn.badgeNotification()
        val currentRanking = runCatching { service.currentRanking }.getOrNull()
        val ranking = NotificationListenerService.Ranking()
        val canBadge = currentRanking == null ||
            !currentRanking.getRanking(item.key, ranking) || ranking.canShowBadge()
        val skip = Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE or Notification.FLAG_GROUP_SUMMARY
        if (item.packageName == service.packageName || !canBadge || item.media || item.flags and skip != 0) return null
        return com.hoisly.launcher.data.badgeKey(sbn.packageName, com.hoisly.launcher.data.profileId(sbn.user))
    }

    fun removed(sbn: StatusBarNotification): Unit {
        if (!enabled || !connected) return
        if (entries.remove(sbn.key) != null) {
            countedActiveKeys.remove(sbn.key)
            unread.remove(sbn.key)
            prefs.edit().putStringSet(ACTIVE_KEYS, countedActiveKeys.toSet()).apply()
            schedule()
        }
    }

    /** A channel's badge setting may have changed: [publish] reads the current ranking. */
    fun rankingChanged(): Unit {
        if (enabled && connected && entries.isNotEmpty()) schedule()
    }

    private fun reset(active: Array<StatusBarNotification>?) {
        entries.clear()
        loadTotals()
        countedActiveKeys.clear()
        unread.clear()
        active?.forEach {
            eligibleKey(it)?.let { key -> unread[it.key] = key }
            entries[it.key] = it.badgeNotification()
            countedActiveKeys += it.key
        }
        prefs.edit().putStringSet(ACTIVE_KEYS, countedActiveKeys.toSet()).apply()
        Log.d(TAG, "rebuilt from ${entries.size} active notifications")
        main.removeCallbacks(flush)
        publish()
    }

    /** Badges disappear at once rather than freezing with old numbers. */
    private fun clear() {
        entries.clear()
        main.removeCallbacks(flush)
        NotificationBadgeFeed.publish(emptyMap())
    }

    private fun schedule() {
        if (!main.hasCallbacks(flush)) main.postDelayed(flush, COALESCE_MS)
    }

    private fun publish() {
        NotificationBadgeFeed.publish(
            if (NotificationBadgeFeed.follow.value) unread.values.groupingBy { it }.eachCount().mapValues { it.value.toLong() }
            else totals.toMap(),
        )
    }

    private fun loadTotals() {
        totals.clear()
        prefs.all.forEach { (key, value) ->
            if (value is Long && value > 0L) totals[key] = value
        }
    }

    private fun persist() {
        val editor = prefs.edit().clear()
        totals.forEach { (key, value) -> editor.putLong(key, value) }
        editor.putStringSet(ACTIVE_KEYS, countedActiveKeys.toSet())
        editor.apply()
    }

    private fun addSaturated(a: Long, b: Long): Long =
        if (b > 0L && Long.MAX_VALUE - a < b) Long.MAX_VALUE else a + b

    private fun StatusBarNotification.badgeNotification(): BadgeNotification {
        val extras = notification.extras
        return BadgeNotification(
            key = key,
            packageName = packageName,
            profile = profileId(user),
            number = notification.number,
            flags = notification.flags,
            media = extras.containsKey(Notification.EXTRA_MEDIA_SESSION) || extras.getString(Notification.EXTRA_TEMPLATE) in MEDIA_TEMPLATES,
            groupKey = groupKey,
        )
    }

    private companion object {
        const val TAG = "HoislyBadges"
        const val ACTIVE_KEYS = "__active_notification_keys"
        const val COALESCE_MS = 250L
        val MEDIA_TEMPLATES = setOf(
            "android.app.Notification\$MediaStyle",
            "android.app.Notification\$DecoratedMediaCustomViewStyle",
        )
    }
}
