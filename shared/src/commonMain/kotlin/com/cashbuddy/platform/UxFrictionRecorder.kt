// NO-NETWORK
package com.cashbuddy.platform

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class UxFrictionEventType {
    APP_START,
    APP_BG,
    SCREEN,
    OVERLAY_OPEN,
    OVERLAY_CLOSE,
    DEAD_TAP,
    RAGE_TAP,
    DIALOG_STUCK,
    NEAR_MISS,
    SCREEN_THRASH,
    ABANDON_AFTER_ERROR,
    LOG_LIMIT_REACHED
}

data class UxFrictionEvent(
    val type: UxFrictionEventType,
    val scope: String,
    val target: String,
    val xNorm: Float,
    val yNorm: Float,
    val durationMs: Long,
    val timestampMs: Long = 0L
)

/**
 * Continuous offline-only UX journey & friction recorder (`// NO-NETWORK`).
 *
 * Strict privacy guarantees:
 * - Zero network usage (`// NO-NETWORK`).
 * - Never records typed text, merchant names, notification bodies, amounts, or device IDs.
 * - Only stores layout tags, normalized tap coordinates, route/overlay names, and durations.
 * - Persists asynchronously to a single private file (`filesDir/ux_friction.log`) with no
 *   time-based expiration until the user turns recording OFF or taps Clear Log.
 */
class UxFrictionRecorder(
    private val clock: () -> Long = ::currentTimeMillis,
    private val headerMetaProvider: () -> String = ::getUxLogHeaderMeta,
    private val onPersistLine: (String) -> Unit = {},
    private val onClearPersisted: () -> Unit = {}
) {
    private val events = ArrayDeque<UxFrictionEvent>(MAX_IN_MEMORY_EVENTS)
    private val _eventCount = MutableStateFlow(0)
    val eventCount: StateFlow<Int> = _eventCount.asStateFlow()

    private val _isEnabled = MutableStateFlow(true)
    val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private val elementBounds = LinkedHashMap<String, Rect>()
    private val recentTaps = ArrayDeque<TapSample>(8)
    private val routeHistory = ArrayDeque<RouteVisit>(6)

    private var currentScreen: String = "Home"
    private var screenEnteredAtMs: Long = clock()
    private var activeOverlay: String? = null
    private var overlayOpenedAtMs: Long = 0L
    private var lastDeadTap: DeadTapCandidate? = null
    private var pendingErrorTag: String? = null
    private var pendingErrorAtMs: Long = 0L

    private var viewportWidthPx: Int = 0
    private var viewportHeightPx: Int = 0
    private var density: Float = 1f
    private var fontScale: Float = 1f

    private data class TapSample(
        val x: Float,
        val y: Float,
        val atMs: Long
    )

    private data class RouteVisit(
        val route: String,
        val atMs: Long
    )

    private data class DeadTapCandidate(
        val tag: String,
        val xNorm: Float,
        val yNorm: Float,
        val atMs: Long
    )

    /**
     * Turns recording ON or OFF immediately without deleting the persisted log file.
     */
    fun setEnabled(enabled: Boolean) {
        _isEnabled.value = enabled
        if (!enabled) {
            recentTaps.clear()
            lastDeadTap = null
            pendingErrorTag = null
            pendingErrorAtMs = 0L
        }
    }

    fun updateViewport(
        widthPx: Int,
        heightPx: Int,
        density: Float,
        fontScale: Float
    ) {
        if (widthPx > 0) viewportWidthPx = widthPx
        if (heightPx > 0) viewportHeightPx = heightPx
        if (density > 0f) this.density = density
        if (fontScale > 0f) this.fontScale = fontScale
    }

    fun registerBounds(
        tag: String,
        bounds: Rect
    ) {
        if (bounds.width <= 0f || bounds.height <= 0f) return
        elementBounds[tag] = bounds
    }

    fun unregisterBounds(tag: String) {
        elementBounds.remove(tag)
    }

    fun onAppStart() {
        if (!_isEnabled.value) return
        val now = clock()
        screenEnteredAtMs = now
        recordEvent(
            UxFrictionEvent(
                type = UxFrictionEventType.APP_START,
                scope = currentScreen,
                target = "app",
                xNorm = 0f,
                yNorm = 0f,
                durationMs = 0L,
                timestampMs = now
            )
        )
    }

    fun onScreenChanged(route: String) {
        if (!_isEnabled.value) return
        val clean = route.ifBlank { return }
        if (clean == currentScreen) return
        val now = clock()
        val dwellMs = (now - screenEnteredAtMs).coerceAtLeast(0L)
        val prevScreen = currentScreen
        currentScreen = clean
        screenEnteredAtMs = now
        lastDeadTap = null
        pendingErrorTag = null

        recordEvent(
            UxFrictionEvent(
                type = UxFrictionEventType.SCREEN,
                scope = "$prevScreen->$clean",
                target = "route",
                xNorm = 0f,
                yNorm = 0f,
                durationMs = dwellMs,
                timestampMs = now
            )
        )

        routeHistory.addLast(RouteVisit(clean, now))
        while (routeHistory.size > 6) {
            routeHistory.removeFirst()
        }

        // Detect rapid A -> B -> A -> B thrashing within 4s
        if (routeHistory.size >= 4) {
            val s = routeHistory.size
            val r0 = routeHistory[s - 4]
            val r1 = routeHistory[s - 3]
            val r2 = routeHistory[s - 2]
            val r3 = routeHistory[s - 1]
            if (r0.route != r1.route &&
                r0.route == r2.route &&
                r1.route == r3.route &&
                (r3.atMs - r0.atMs) <= SCREEN_THRASH_WINDOW_MS
            ) {
                recordEvent(
                    UxFrictionEvent(
                        type = UxFrictionEventType.SCREEN_THRASH,
                        scope = "${r0.route}/${r1.route}",
                        target = "nav",
                        xNorm = 0f,
                        yNorm = 0f,
                        durationMs = r3.atMs - r0.atMs,
                        timestampMs = now
                    )
                )
                routeHistory.clear()
            }
        }
    }

    fun onOverlayOpened(name: String) {
        if (!_isEnabled.value) return
        val clean = name.ifBlank { return }
        val now = clock()
        activeOverlay = clean
        overlayOpenedAtMs = now
        recordEvent(
            UxFrictionEvent(
                type = UxFrictionEventType.OVERLAY_OPEN,
                scope = "$currentScreen/$clean",
                target = "overlay",
                xNorm = 0f,
                yNorm = 0f,
                durationMs = 0L,
                timestampMs = now
            )
        )
    }

    fun onOverlayClosed(name: String) {
        if (activeOverlay == name) {
            val now = clock()
            val openMs = if (overlayOpenedAtMs > 0L) (now - overlayOpenedAtMs).coerceAtLeast(0L) else 0L
            activeOverlay = null
            overlayOpenedAtMs = 0L
            if (_isEnabled.value) {
                recordEvent(
                    UxFrictionEvent(
                        type = UxFrictionEventType.OVERLAY_CLOSE,
                        scope = "$currentScreen/$name",
                        target = "overlay",
                        xNorm = 0f,
                        yNorm = 0f,
                        durationMs = openMs,
                        timestampMs = now
                    )
                )
            }
        }
    }

    fun onErrorState(tag: String = "error") {
        if (!_isEnabled.value) return
        pendingErrorTag = tag.ifBlank { "error" }
        pendingErrorAtMs = clock()
    }

    fun clearErrorState() {
        pendingErrorTag = null
        pendingErrorAtMs = 0L
    }

    fun onAppBackgrounded() {
        if (!_isEnabled.value) return
        val now = clock()
        val errTag = pendingErrorTag
        if (errTag != null) {
            val elapsed = (now - pendingErrorAtMs).coerceAtLeast(0L)
            recordEvent(
                UxFrictionEvent(
                    type = UxFrictionEventType.ABANDON_AFTER_ERROR,
                    scope = activeScope(),
                    target = errTag,
                    xNorm = 0f,
                    yNorm = 0f,
                    durationMs = elapsed,
                    timestampMs = now
                )
            )
            pendingErrorTag = null
            pendingErrorAtMs = 0L
        }
        recordEvent(
            UxFrictionEvent(
                type = UxFrictionEventType.APP_BG,
                scope = activeScope(),
                target = "app",
                xNorm = 0f,
                yNorm = 0f,
                durationMs = (now - screenEnteredAtMs).coerceAtLeast(0L),
                timestampMs = now
            )
        )
    }

    fun onTap(position: Offset) {
        if (!_isEnabled.value) return
        val now = clock()
        val xNorm = normalize(position.x, viewportWidthPx)
        val yNorm = normalize(position.y, viewportHeightPx)
        val scope = activeScope()
        val hitTag = findHitTag(position)

        // 1. Check DIALOG_STUCK if an overlay stayed open >= 15s while tapping
        val overlay = activeOverlay
        if (overlay != null && overlayOpenedAtMs > 0L && (now - overlayOpenedAtMs) >= DIALOG_STUCK_THRESHOLD_MS) {
            recordEvent(
                UxFrictionEvent(
                    type = UxFrictionEventType.DIALOG_STUCK,
                    scope = scope,
                    target = hitTag ?: "outside",
                    xNorm = xNorm,
                    yNorm = yNorm,
                    durationMs = now - overlayOpenedAtMs,
                    timestampMs = now
                )
            )
        }

        // 2. Check RAGE_TAP (3+ taps within 50px radius in <= 1s)
        recentTaps.addLast(TapSample(position.x, position.y, now))
        while (recentTaps.isNotEmpty() && (now - recentTaps.first().atMs) > RAGE_TAP_WINDOW_MS) {
            recentTaps.removeFirst()
        }
        val clusterCount = recentTaps.count {
            hypot((position.x - it.x).toDouble(), (position.y - it.y).toDouble()) <= RAGE_TAP_RADIUS_PX
        }
        if (clusterCount >= RAGE_TAP_MIN_COUNT) {
            val firstInCluster = recentTaps.firstOrNull {
                hypot((position.x - it.x).toDouble(), (position.y - it.y).toDouble()) <= RAGE_TAP_RADIUS_PX
            }
            recordEvent(
                UxFrictionEvent(
                    type = UxFrictionEventType.RAGE_TAP,
                    scope = scope,
                    target = hitTag ?: "none",
                    xNorm = xNorm,
                    yNorm = yNorm,
                    durationMs = if (firstInCluster != null) (now - firstInCluster.atMs).coerceAtLeast(0L) else 0L,
                    timestampMs = now
                )
            )
            recentTaps.clear()
        }

        // 3. Check NEAR_MISS (dead tap within 24px of element, followed by hit on same element within 1.2s)
        if (hitTag != null) {
            val prev = lastDeadTap
            if (prev != null && prev.tag == hitTag && (now - prev.atMs) <= NEAR_MISS_WINDOW_MS) {
                recordEvent(
                    UxFrictionEvent(
                        type = UxFrictionEventType.NEAR_MISS,
                        scope = scope,
                        target = hitTag,
                        xNorm = prev.xNorm,
                        yNorm = prev.yNorm,
                        durationMs = (now - prev.atMs).coerceAtLeast(0L),
                        timestampMs = now
                    )
                )
            }
            lastDeadTap = null
            return
        }

        // 4. Tap landed outside all registered bounds -> DEAD_TAP (+ track NEAR_MISS candidate)
        if (elementBounds.isNotEmpty()) {
            val nearestTag = findNearestWithin(position, NEAR_MISS_RADIUS_PX)
            lastDeadTap = nearestTag?.let {
                DeadTapCandidate(tag = it, xNorm = xNorm, yNorm = yNorm, atMs = now)
            }
            recordEvent(
                UxFrictionEvent(
                    type = UxFrictionEventType.DEAD_TAP,
                    scope = scope,
                    target = "none",
                    xNorm = xNorm,
                    yNorm = yNorm,
                    durationMs = (now - screenEnteredAtMs).coerceAtLeast(0L),
                    timestampMs = now
                )
            )
        }
    }

    /**
     * Clears both the in-memory tail buffer and the persisted `ux_friction.log` file.
     */
    fun clear() {
        events.clear()
        recentTaps.clear()
        routeHistory.clear()
        lastDeadTap = null
        pendingErrorTag = null
        pendingErrorAtMs = 0L
        _eventCount.value = 0
        onClearPersisted()
    }

    /**
     * Returns a compact inline snippet (last 12 events, <= 1 KB) safe for GitHub Issues / mailto URLs.
     */
    fun exportCompactReport(
        maxEvents: Int = DEFAULT_EXPORT_LIMIT,
        maxBytes: Int = DEFAULT_EXPORT_MAX_BYTES
    ): String {
        if (events.isEmpty()) return ""
        val header = buildHeader()
        val tail = events.takeLast(maxEvents.coerceAtLeast(1))
        val lines = ArrayList<String>(tail.size)
        var totalBytes = header.encodeToByteArray().size
        for (i in tail.lastIndex downTo 0) {
            val line = formatEventLine(tail[i])
            val cost = line.encodeToByteArray().size + 1
            if (totalBytes + cost > maxBytes) break
            lines.add(line)
            totalBytes += cost
        }
        lines.reverse()
        return buildString {
            append(header)
            for (line in lines) {
                append('\n')
                append(line)
            }
        }
    }

    private fun activeScope(): String {
        val overlay = activeOverlay
        return if (overlay != null) "$currentScreen/$overlay" else currentScreen
    }

    private fun recordEvent(event: UxFrictionEvent) {
        val stamped = if (event.timestampMs > 0L) event else event.copy(timestampMs = clock())
        if (events.size >= MAX_IN_MEMORY_EVENTS) {
            events.removeFirst()
        }
        events.addLast(stamped)
        _eventCount.value = events.size
        onPersistLine("${stamped.timestampMs} | ${formatEventLine(stamped)}")
    }

    private fun findHitTag(position: Offset): String? {
        for ((tag, rect) in elementBounds) {
            if (rect.contains(position)) return tag
        }
        return null
    }

    private fun findNearestWithin(
        position: Offset,
        radiusPx: Float
    ): String? {
        var bestTag: String? = null
        var bestDist = radiusPx + 0.001f
        for ((tag, rect) in elementBounds) {
            val dx = when {
                position.x < rect.left -> rect.left - position.x
                position.x > rect.right -> position.x - rect.right
                else -> 0f
            }
            val dy = when {
                position.y < rect.top -> rect.top - position.y
                position.y > rect.bottom -> position.y - rect.bottom
                else -> 0f
            }
            val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (dist > 0f && dist < bestDist) {
                bestDist = dist
                bestTag = tag
            }
        }
        return bestTag
    }

    private fun buildHeader(): String {
        val wDp = if (viewportWidthPx > 0 && density > 0f) (viewportWidthPx / density).roundToInt() else 0
        val hDp = if (viewportHeightPx > 0 && density > 0f) (viewportHeightPx / density).roundToInt() else 0
        val font = formatTwoDecimals(fontScale)
        val viewport = if (wDp > 0 && hDp > 0) "${wDp}x${hDp}dp ${font}x" else "unknown"
        return "UX Log | ${headerMetaProvider()} | $viewport"
    }

    private fun formatEventLine(event: UxFrictionEvent): String {
        val x = formatTwoDecimals(event.xNorm)
        val y = formatTwoDecimals(event.yNorm)
        val sec = formatOneDecimal(event.durationMs / 1000f)
        return "${event.type.name} | ${event.scope} | ${event.target} | $x,$y | ${sec}s"
    }

    private fun normalize(
        value: Float,
        max: Int
    ): Float {
        if (max <= 0) return 0f
        return (value / max.toFloat()).coerceIn(0f, 1f)
    }

    private fun formatTwoDecimals(value: Float): String {
        val scaled = (value * 100f).roundToInt()
        val whole = scaled / 100
        val frac = kotlin.math
            .abs(scaled % 100)
            .toString()
            .padStart(2, '0')
        return "$whole.$frac"
    }

    private fun formatOneDecimal(value: Float): String {
        val scaled = (value * 10f).roundToInt()
        val whole = scaled / 10
        val frac = kotlin.math.abs(scaled % 10)
        return "$whole.$frac"
    }

    companion object {
        const val MAX_IN_MEMORY_EVENTS = 50
        const val DEFAULT_EXPORT_LIMIT = 12
        const val DEFAULT_EXPORT_MAX_BYTES = 1024
        const val RAGE_TAP_RADIUS_PX = 50f
        const val RAGE_TAP_WINDOW_MS = 1_000L
        const val RAGE_TAP_MIN_COUNT = 3
        const val NEAR_MISS_RADIUS_PX = 24f
        const val NEAR_MISS_WINDOW_MS = 1_200L
        const val DIALOG_STUCK_THRESHOLD_MS = 15_000L
        const val SCREEN_THRASH_WINDOW_MS = 4_000L

        val shared: UxFrictionRecorder = UxFrictionRecorder(
            onPersistLine = ::persistUxLogLine,
            onClearPersisted = ::clearPersistedUxLog
        )
    }
}

val LocalUxFrictionRecorder = staticCompositionLocalOf<UxFrictionRecorder> {
    UxFrictionRecorder.shared
}

/**
 * Passive root pointer observer using [PointerEventPass.Initial].
 * Never consumes touch events and updates viewport dp/fontScale for normalized coordinates.
 */
fun Modifier.uxTouchObserver(recorder: UxFrictionRecorder): Modifier =
    composed {
        val d = LocalDensity.current
        this
            .onSizeChanged { size ->
                recorder.updateViewport(
                    widthPx = size.width,
                    heightPx = size.height,
                    density = d.density,
                    fontScale = d.fontScale
                )
            }.pointerInput(recorder) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    recorder.onTap(down.position)
                }
            }
    }

/**
 * Tracks a high-value control's bounds in root coordinates and unregisters on dispose.
 */
fun Modifier.trackUxBounds(
    recorder: UxFrictionRecorder,
    tag: String
): Modifier =
    composed {
        DisposableEffect(recorder, tag) {
            onDispose { recorder.unregisterBounds(tag) }
        }
        this.onGloballyPositioned { coords ->
            if (coords.isAttached) {
                recorder.registerBounds(tag, coords.boundsInRoot())
            }
        }
    }

/**
 * Tracks an active AlertDialog or ModalBottomSheet open/close lifecycle via [DisposableEffect].
 */
@Composable
fun TrackUxOverlay(
    name: String,
    recorder: UxFrictionRecorder = LocalUxFrictionRecorder.current
) {
    DisposableEffect(recorder, name) {
        recorder.onOverlayOpened(name)
        onDispose { recorder.onOverlayClosed(name) }
    }
}
