package kr.ac.lecture.mobilegame.game.battle.ui

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.audio.GameAudio
import kr.ac.lecture.mobilegame.game.battle.audio.Sfx
import kotlin.math.abs

/**
 * 소환 버튼 묶음. 버튼을 한 줄에 [PER_ROW]개씩 두 줄로 나눠, 앞줄만 누를 수 있게 아래에 두고 뒷줄은 그 뒤 위쪽에 흐리게 살짝 내보입니다.
 * 뒷줄이 보이는 띠를 누르거나 버튼 위에서 위아래로 밀면 두 줄이 자리를 바꿉니다. 버튼이 한 줄뿐이면 그냥 한 줄로 보여 줍니다.
 */
@SuppressLint("ViewConstructor")
class SummonDeckView(context: Context, slots: List<SummonSlotView>) : FrameLayout(context) {
    /** 뒤에 있는 동안에는 안의 버튼이 눌리지 않게 막는 줄 */
    private class Row(context: Context) : LinearLayout(context) {
        var blocked = false
        override fun onInterceptTouchEvent(event: MotionEvent) = blocked
    }

    private val rows = slots.chunked(PER_ROW).map { chunk ->
        Row(context).apply {
            orientation = LinearLayout.HORIZONTAL
            chunk.forEach { addView(it, LinearLayout.LayoutParams(context.dp(SLOT_WIDTH), context.dp(SLOT_HEIGHT)).apply { setMargins(context.dp(3), 0, context.dp(3), 0) }) }
        }
    }
    private val peek = if (rows.size > 1) context.dp(PEEK) else 0
    /** 뒷줄이 보이는 띠. 누르면 줄을 바꿉니다. */
    private val swapStrip = View(context).apply { setOnClickListener { swap() } }
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var front = 0
    private var downY = 0f
    private var swiped = false

    init {
        rows.forEach { addView(it, LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START)) }
        if (rows.size > 1) addView(swapStrip, LayoutParams(-1, peek, Gravity.TOP))
        minimumHeight = context.dp(SLOT_HEIGHT) + peek
        arrange(animate = false)
    }

    private fun swap() {
        if (rows.size < 2) return
        front = (front + 1) % rows.size
        GameAudio.play(Sfx.TAP)
        arrange(animate = true)
    }

    private fun arrange(animate: Boolean) {
        rows.forEachIndexed { index, row ->
            val isFront = index == front
            row.blocked = !isFront
            val y = if (isFront) 0f else -peek.toFloat()
            val alpha = if (isFront) 1f else BACK_ALPHA
            val scale = if (isFront) 1f else BACK_SCALE
            if (animate) row.animate().translationY(y).alpha(alpha).scaleX(scale).scaleY(scale).setDuration(SWAP_MILLIS).start()
            else {
                row.translationY = y
                row.alpha = alpha
                row.scaleX = scale
                row.scaleY = scale
            }
        }
        rows[front].bringToFront()
        swapStrip.bringToFront()
    }

    // 버튼 위에서 위아래로 밀면 버튼 누르기 대신 줄 바꾸기로 받습니다.
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        if (rows.size < 2) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downY = event.y
                swiped = false
            }
            MotionEvent.ACTION_MOVE -> if (abs(event.y - downY) > touchSlop) return true
        }
        return false
    }

    @SuppressLint("ClickableViewAccessibility") // 줄 바꾸기는 뒷줄 띠를 눌러도 됩니다.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_MOVE && !swiped && abs(event.y - downY) > touchSlop) {
            swiped = true
            swap()
        }
        return true
    }

    companion object {
        const val PER_ROW = 5
        private const val SLOT_WIDTH = 62
        /** 한 줄이 꽉 찼을 때의 폭(dp). 줄마다 버튼 수가 달라도 묶음 폭은 같습니다. */
        const val WIDTH = PER_ROW * (SLOT_WIDTH + 6)
        private const val SLOT_HEIGHT = 70
        /** 뒷줄이 앞줄 위로 내보이는 높이 */
        private const val PEEK = 24
        private const val BACK_ALPHA = 0.6f
        private const val BACK_SCALE = 0.94f
        private const val SWAP_MILLIS = 160L
    }
}
