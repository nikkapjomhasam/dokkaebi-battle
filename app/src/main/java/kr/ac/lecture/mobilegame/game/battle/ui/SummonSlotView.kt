package kr.ac.lecture.mobilegame.game.battle.ui

import kr.ac.lecture.mobilegame.game.battle.combat.SlotUi
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp

/**
 * 소환 버튼 한 칸: 종이 칸 위에 도깨비 그림, 아래에 빨간 엽전 표.
 * 엽전이 모자라거나 재소환 중이면 그림이 흐려지고 엽전 표가 회색이 되며, 재소환 중에는 남은 초를 크게 보여 줍니다. 값이 바뀐 부분만 다시 그립니다.
 */
@SuppressLint("ViewConstructor")
class SummonSlotView(context: Context, image: String, onClick: () -> Unit) : FrameLayout(context) {
    private val picture = BattleUi.faceImage(context, image)
    private val costReady = BattleUi.rounded(context, BattleUi.RED, 6, BattleUi.GOLD, 1)
    private val costBlocked = BattleUi.rounded(context, Color.rgb(128, 120, 112), 6, Color.rgb(170, 160, 150), 1)
    private val cost = BattleUi.label(context, 12f, Color.WHITE, bold = true).apply {
        gravity = Gravity.CENTER
        setPadding(context.dp(4), 0, context.dp(4), 0)
        background = costReady
    }
    private val cooldown = BattleUi.shadowed(BattleUi.label(context, 22f, Color.WHITE, bold = true)).apply {
        gravity = Gravity.CENTER
        setBackgroundColor(Color.argb(140, 0, 0, 0))
        visibility = View.GONE
    }
    private var last: SlotUi? = null

    init {
        background = BattleUi.rounded(context, Color.argb(240, 248, 238, 216), 8, Color.rgb(120, 70, 35), 2)
        val column = BattleUi.column(context).apply { gravity = Gravity.CENTER_HORIZONTAL }
        column.addView(picture, LinearLayout.LayoutParams(context.dp(50), context.dp(44)))
        column.addView(cost, LinearLayout.LayoutParams(-1, -2))
        addView(column, LayoutParams(-1, -1).apply { setMargins(context.dp(3), context.dp(3), context.dp(3), context.dp(3)) })
        addView(cooldown, LayoutParams(-1, -1))
        setOnClickListener { onClick() }
    }

    fun show(slot: SlotUi) {
        if (slot == last) return
        if (slot.cost != last?.cost) cost.text = context.getString(R.string.battle_cost, slot.cost)
        if (slot.cooldownLeft > 0) {
            cooldown.visibility = View.VISIBLE
            cooldown.text = slot.cooldownLeft.toString()
        } else {
            cooldown.visibility = View.GONE
        }
        isEnabled = slot.ready
        // 부를 수 없으면 그림을 흐리게 하고 엽전 표를 회색으로 바꿉니다.
        if (slot.ready != last?.ready) {
            picture.alpha = if (slot.ready) 1f else 0.4f
            cost.background = if (slot.ready) costReady else costBlocked
        }
        contentDescription = slot.name
        last = slot
    }
}
