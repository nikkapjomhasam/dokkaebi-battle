package kr.ac.lecture.mobilegame.game.battle.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.data.BattleRepository

/**
 * 전장 가운데에 띄우는 창(승리 · 패배 · 일시정지). 한지 종이 판(panel_paper) 위에 [그림] · 제목 · 설명 · 버튼 줄을 놓습니다.
 */
class BattlePanel(private val context: Context) {
    class Action(val text: String, val color: Int = BattleUi.RED, val onClick: () -> Unit)

    val view = BattleUi.column(context).apply {
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(context.dp(48), context.dp(26), context.dp(48), context.dp(26))
        setBackgroundResource(BattleRepository.drawableId(context, "panel_paper"))
        minimumWidth = context.dp(380)
        visibility = View.GONE
        // 창 뒤 전장 버튼이 눌리지 않게 터치를 받아 둡니다.
        isClickable = true
    }

    /** image는 res/drawable-nodpi 그림 이름(승리·패배 그림)입니다. extra는 설명과 버튼 사이에 넣는 칸(새로 얻은 도깨비 등)입니다. */
    fun show(title: String, body: String?, actions: List<Action>, image: String? = null, extra: View? = null) {
        view.removeAllViews()
        image?.let { view.addView(BattleUi.namedImage(context, it), LinearLayout.LayoutParams(context.dp(200), context.dp(96))) }
        // 그림·설명이 없는 창(일시정지)은 한지 판이 남지 않게 제목과 버튼을 크게 씁니다.
        val compact = image == null && body == null
        view.addView(BattleUi.label(context, if (compact) 34f else 28f, BattleUi.RED, bold = true, title).apply { gravity = Gravity.CENTER }, BattleUi.wrap())
        body?.let {
            view.addView(
                BattleUi.label(context, 15f, BattleUi.INK, text = it).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.2f) },
                BattleUi.wrap().apply { topMargin = context.dp(8) },
            )
        }
        extra?.let { view.addView(it, BattleUi.wrap().apply { topMargin = context.dp(10) }) }
        val row = BattleUi.row(context, Gravity.CENTER)
        actions.forEach { action ->
            val button = BattleUi.button(context, action.text, action.color, if (compact) 18f else 15f, action.onClick)
            if (compact) button.setPadding(context.dp(22), context.dp(12), context.dp(22), context.dp(12))
            row.addView(button, BattleUi.wrap().apply { setMargins(context.dp(6), 0, context.dp(6), 0) })
        }
        view.addView(row, LinearLayout.LayoutParams(-2, -2).apply { topMargin = context.dp(if (compact) 22 else 14) })
        view.visibility = View.VISIBLE
    }

    fun hide() {
        view.visibility = View.GONE
    }

    companion object {
        /** 마을로 돌아가기처럼 덜 중요한 버튼 색 */
        val SECONDARY = Color.argb(225, 70, 60, 80)
        val WARNING = Color.argb(225, 120, 80, 40)
    }
}
