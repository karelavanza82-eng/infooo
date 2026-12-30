package com.hoisly.launcher.controlcenter

import androidx.core.os.BundleCompat
import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Drawable
import android.media.session.MediaSession
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class NotifItem(
    val key: String,
    val pkg: String,
    /** Account or sub-text line above the title; the app name when there is none. */
    val header: String,
    val title: String,
    val text: String,
    val bigText: String?,
    val time: Long,
    val clearable: Boolean,
    val appIcon: ImageBitmap?,
    val largeIcon: ImageBitmap?,
    val actions: List<Notification.Action>,
    val contentIntent: PendingIntent?,
    val autoCancel: Boolean,
    val channelId: String? = null,
    /** Non-empty for a group: the individual notifications, newest first. */
    val children: List<NotifItem> = emptyList(),
    /** BigPictureStyle image. */
    val picture: ImageBitmap? = null,
    /** MessagingStyle history, oldest first: sender to text. */
    val messages: List<Pair<String, String>> = emptyList(),
    /** Progress bar: 0..1, or -1 for indeterminate; null when there is none. */
    val progress: Float? = null,
    /** Notification.category (CATEGORY_MESSAGE, CATEGORY_ALARM, ...); used by the Notification Center sections. */
    val category: String? = null,
) {
    /** Whether expanding shows more than the collapsed card (the text may also just be ellipsized). */
    val hasMore: Boolean
        get() = children.isNotEmpty() || bigText != null || picture != null || messages.size > 1 || actions.isNotEmpty()
}

class NotifListener : NotificationListenerService() {

    companion object {
        @Volatile var instance: NotifListener? = null
            private set
        private val _items = MutableStateFlow<List<NotifItem>>(emptyList())
        val items: StateFlow<List<NotifItem>> = _items

        fun component(ctx: Context) = ComponentName(ctx, NotifListener::class.java)
    }

    private val iconCache = HashMap<String, ImageBitmap?>()

    // rebuild() decodes every icon/picture of every notification. It used to run on the main thread for each post,
    // removal and ranking update, which froze the launcher ("Hoisly is not responding", blank screens) with many
    // notifications. Now: one background thread, and bursts of callbacks are merged into one rebuild.
    private val worker = android.os.HandlerThread("hoisly-notif").apply { start() }
    private val workerHandler = android.os.Handler(worker.looper)
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val rebuildTask = Runnable {
        try { doRebuild() } catch (e: Throwable) { android.util.Log.w("NotifListener", "rebuild failed", e) }
    }

    override fun onDestroy() {
        workerHandler.removeCallbacksAndMessages(null)
        worker.quitSafely()
        super.onDestroy()
    }

    override fun onListenerConnected() {
        instance = this
        rebuild()
    }

    override fun onListenerDisconnected() {
        instance = null
        _items.value = emptyList()
        runCatching { requestRebind(component(this)) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) = rebuild()
    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?) = rebuild()
    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) = rebuild()

    fun dismiss(item: NotifItem) {
        if (item.children.isEmpty()) cancelNotification(item.key)
        else (item.children.map { it.key } + item.key).forEach { cancelNotification(it) }
    }

    fun dismissAll() = cancelAllNotifications()

    /** "Remind me": hides the notification and brings it back after [millis]. */
    fun snooze(item: NotifItem, millis: Long) {
        (item.children.map { it.key } + item.key).distinct().forEach {
            try { snoozeNotification(it, millis) } catch (_: Exception) {}
        }
    }

    /** Re-reads the list, e.g. after screenshot mode was switched. */
    fun refresh() = rebuild()

    private fun rebuild() {
        workerHandler.removeCallbacks(rebuildTask)
        workerHandler.postDelayed(rebuildTask, 80L)
    }

    /** Runs on the worker thread. Only the final publish (MediaRepo + state) is posted back to the main thread. */
    private fun doRebuild() {
        if (Demo.enabled(this)) {
            val demo = Demo.notifications(this)
            mainHandler.post { _items.value = demo }
            return
        }
        val active = try { activeNotifications } catch (_: Exception) { null } ?: return
        val order = currentRanking?.orderedKeys?.withIndex()?.associate { it.value to it.index } ?: emptyMap()
        val ranked = active
            .filter { it.packageName != packageName }
            .sortedBy { order[it.key] ?: Int.MAX_VALUE }

        // Media notifications become players in the carousel, as on Pixel, and leave the list.
        val media = ranked.mapNotNull { sbn ->
            mediaToken(sbn)?.let {
                val icon = runCatching {
                    sbn.notification.getLargeIcon()?.loadDrawable(this)?.let { d -> d.toBitmap(512, 512) }
                }.getOrNull()
                MediaRepo.Source(sbn.key, it, sbn.notification.contentIntent, sbn.notification.actions?.toList().orEmpty(), icon)
            }
        }
        val mediaKeys = media.map { it.key }.toSet()
        val sorted = ranked.filter { it.key !in mediaKeys }

        val byGroup = sorted.groupBy { it.groupKey }
        val out = ArrayList<NotifItem>()
        val seenGroups = HashSet<String>()
        for (sbn in sorted) {
            val members = byGroup[sbn.groupKey].orEmpty()
            val isGroup = sbn.isGroup && members.size > 1
            if (!isGroup) {
                toItem(sbn)?.let(out::add)
                continue
            }
            if (!seenGroups.add(sbn.groupKey)) continue
            val summary = members.firstOrNull { it.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 }
            val kids = members.filter { it !== summary }
                .sortedByDescending { it.notification.`when` }
                .mapNotNull { toItem(it) }
            if (kids.size <= 1) {
                // A group of one reads better as a plain card.
                (kids.firstOrNull() ?: summary?.let { toItem(it) })?.let(out::add)
                continue
            }
            val head = (summary?.let { toItem(it) } ?: kids.first())
            out += head.copy(
                key = summary?.key ?: kids.first().key,
                clearable = kids.any { it.clearable },
                children = kids,
                time = kids.maxOf { it.time },
            )
        }
        // MediaController callbacks need a Looper and MediaRepo is not thread-safe: update it on the main thread.
        mainHandler.post {
            MediaRepo.update(this, media)
            _items.value = out
        }
    }

    private fun toItem(sbn: StatusBarNotification): NotifItem? {
        val n = sbn.notification
        val ex: Bundle = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?: ex.getCharSequence(Notification.EXTRA_TITLE_BIG)
            ?: ex.getCharSequence(Notification.EXTRA_TITLE)
        var text = ex.getCharSequence(Notification.EXTRA_TEXT)
        @Suppress("DEPRECATION")
        val messages = ex.getParcelableArray(Notification.EXTRA_MESSAGES)
        val history = messages.orEmpty().mapNotNull { m ->
            val b = m as? Bundle ?: return@mapNotNull null
            val body = b.getCharSequence("text")?.toString() ?: return@mapNotNull null
            @Suppress("DEPRECATION")
            val who = (b.getParcelable<android.app.Person>("sender_person"))?.name ?: b.getCharSequence("sender")
            (who?.toString() ?: "") to body
        }
        if (history.isNotEmpty()) text = history.last().second
        val bigText = ex.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: ex.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n")
        // Notifikasi bertampilan khusus (unduhan, game) sering tanpa judul/teks: tetap tampilkan.
        val blank = title.isNullOrBlank() && text.isNullOrBlank()
        if (blank && n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null

        val appLabel = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        } catch (_: Exception) {
            sbn.packageName
        }
        val sub = ex.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        return NotifItem(
            key = sbn.key,
            pkg = sbn.packageName,
            header = sub?.takeIf { it.isNotBlank() } ?: appLabel,
            title = if (blank) appLabel else title?.toString().orEmpty(),
            text = if (blank) (n.tickerText ?: bigText)?.toString().orEmpty() else text?.toString().orEmpty(),
            bigText = bigText?.toString()?.takeIf { it != text?.toString() },
            time = if (n.`when` > 0) n.`when` else sbn.postTime,
            clearable = sbn.isClearable,
            appIcon = appIcon(sbn.packageName),
            largeIcon = n.getLargeIcon()?.loadDrawable(this)?.let { bitmapOf(it, 96) },
            actions = n.actions?.toList().orEmpty(),
            contentIntent = n.contentIntent,
            autoCancel = n.flags and Notification.FLAG_AUTO_CANCEL != 0,
            channelId = n.channelId,
            picture = picture(n),
            messages = history.takeLast(6),
            progress = progress(ex),
            category = n.category,
        )
    }

    private fun picture(n: Notification): ImageBitmap? = try {
        val ex = n.extras
        val bmp = BundleCompat.getParcelable(ex, Notification.EXTRA_PICTURE, android.graphics.Bitmap::class.java)
            ?: BundleCompat.getParcelable(ex, Notification.EXTRA_PICTURE_ICON, android.graphics.drawable.Icon::class.java)
                ?.loadDrawable(this)?.let { d -> d.toBitmap(d.intrinsicWidth.coerceIn(1, 1080), d.intrinsicHeight.coerceIn(1, 1080)) }
        bmp?.let { b ->
            // Keep memory sane: big pictures can be full-resolution photos.
            val f = (720f / maxOf(b.width, b.height)).coerceAtMost(1f)
            android.graphics.Bitmap.createScaledBitmap(b, (b.width * f).toInt().coerceAtLeast(1), (b.height * f).toInt().coerceAtLeast(1), true).asImageBitmap()
        }
    } catch (_: Exception) {
        null
    }

    private fun progress(ex: Bundle): Float? {
        val max = ex.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val indeterminate = ex.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        return when {
            indeterminate -> -1f
            max > 0 -> (ex.getInt(Notification.EXTRA_PROGRESS, 0).toFloat() / max).coerceIn(0f, 1f)
            else -> null
        }
    }

    /** The action [index] of the notification [key] (searched in groups too), for inline reply. */
    fun action(key: String, index: Int): Notification.Action? {
        val all = _items.value.flatMap { listOf(it) + it.children }
        return all.firstOrNull { it.key == key }?.actions?.getOrNull(index)
    }

    private fun mediaToken(sbn: StatusBarNotification): MediaSession.Token? = try {
        BundleCompat.getParcelable(sbn.notification.extras, Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
    } catch (_: Exception) {
        null
    }

    private fun appIcon(pkg: String): ImageBitmap? = iconCache.getOrPut(pkg) {
        try { bitmapOf(packageManager.getApplicationIcon(pkg), 144) } catch (_: Exception) { null }
    }

    private fun bitmapOf(d: Drawable, px: Int): ImageBitmap = d.toBitmap(px, px).asImageBitmap()
}
