package com.hintreader.app.ui.reader

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import com.hintreader.app.reader.layout.Pagination
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The slide page turn (B-10) as a pager. [scroll] (in pages, see PageTurn.kt) is the single
 * source of truth for what is on screen: page `i` is drawn at `(i - scroll) × width`. Drags
 * move it, a release animates it to a whole page; a new drag simply takes over from wherever
 * the animation is, so fast flicking never loses a swipe and never jumps.
 *
 * The reader (view model) is told the page a release settles on at the moment of release
 * ([onShowPage]), so its page index (footer, saved position) never lags behind or races the
 * animation. Page index changes the slider did not cause — jumps from the contents or the
 * slider, re-pagination — are applied by [sync] during composition, before anything is drawn.
 *
 * Main thread only.
 */
class PageSlider(private val scope: CoroutineScope, pageIndex: Int, private var pagination: Pagination) {

    private val position = mutableFloatStateOf(pageIndex.toFloat())
    var scroll: Float
        get() = position.floatValue
        private set(value) { position.floatValue = value }

    /** The page in the middle of the screen: its neighbours are composed (and drawn) too. */
    val center by derivedStateOf { position.floatValue.roundToInt() }

    /** The page index the reader has (or has been told). */
    private var reported = pageIndex
    private var settleJob: Job? = null
    private var dragFrom = pageIndex
    private var dragging = false
    private var dragStartScroll = 0f
    private var resume = false
    private val lastPage get() = pagination.pageCount - 1

    /** Follows the reader's state; call during composition, before [scroll] is read. */
    fun sync(pageIndex: Int, pagination: Pagination) {
        if (pagination === this.pagination && pageIndex == reported) return
        val settling = settleJob != null
        settleJob?.cancel()
        settleJob = null
        if (pagination !== this.pagination) {
            // Re-paginated (first open: more or all of the book is ready): the page on screen
            // has a new number. It stays where it is; the slide goes on from there to the
            // reader's page ([resumeSettle]), which differs when turns back were queued.
            val shown = this.pagination.pages.getOrNull(reported)?.let { pagination.pageFor(it.start) } ?: pageIndex
            val shift = shown - reported
            scroll += shift
            dragFrom += shift
            resume = settling || shown != pageIndex
        } else {
            // A jump (contents, slider, go to page): straight there.
            scroll = pageIndex.toFloat()
            dragFrom = pageIndex
            resume = false
        }
        this.pagination = pagination
        reported = pageIndex
    }

    /** Continues a settle cut short by [sync]; call from an effect keyed on the pagination. */
    fun resumeSettle() {
        if (resume && !dragging) settle(reported, 0f)
        resume = false
    }

    fun dragStart() {
        // A drag during a settle continues from that settle's target page.
        dragFrom = if (settleJob != null || resume) reported else scroll.roundToInt()
        settleJob?.cancel()
        settleJob = null
        resume = false
        dragging = true
        dragStartScroll = scroll
    }

    fun drag(dxPx: Float, width: Float) {
        scroll = dragScroll(scroll, dxPx, width, lastPage)
    }

    /**
     * Ends a drag released with [velocityPx]; returns true when the reader asked for a page
     * before the first one (not prepared yet on a first open: the reader queues the turn).
     */
    fun release(velocityPx: Float, width: Float, flingVelocityPx: Float, onShowPage: (Int) -> Unit): Boolean {
        dragging = false
        val target = settlePage(scroll - dragStartScroll, dragFrom, velocityPx, flingVelocityPx, lastPage)
        val beforeFirst = target == 0 && dragFrom == 0 && scroll < 0f &&
            (velocityPx >= flingVelocityPx || scroll - dragStartScroll <= -BEFORE_FIRST_PULL)
        if (target != reported) {
            reported = target
            onShowPage(target)
        }
        settle(target, -velocityPx / width)
        return beforeFirst
    }

    /** A cancelled drag: back to the page it started from. */
    fun cancel() {
        dragging = false
        settle(dragFrom, 0f)
    }

    private fun settle(target: Int, velocityPages: Float) {
        settleJob?.cancel()
        val start = scroll
        val end = target.toFloat()
        settleJob = scope.launch {
            animate(start, end, velocityPages, TurnSpring) { value, _ ->
                // A hard fling must not carry the pages past the target.
                scroll = if (end >= start) min(value, end) else max(value, end)
            }
            scroll = end
            settleJob = null
        }
    }

    private companion object {
        /**
         * Critically damped (no bounce), started at the finger's velocity: the page arrives in
         * ~0.3 s and slows down smoothly (PM: a fixed 220 ms tween ended too abruptly).
         */
        val TurnSpring = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 600f, visibilityThreshold = 0.001f)

        /** Pull before the first page that counts as "previous page" on a slow release. */
        const val BEFORE_FIRST_PULL = 0.05f
    }
}
