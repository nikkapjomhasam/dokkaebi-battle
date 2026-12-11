package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.audio.GameAudio
import kr.ac.lecture.mobilegame.game.battle.audio.Sfx
import kr.ac.lecture.mobilegame.game.battle.data.AllyDef
import kr.ac.lecture.mobilegame.game.battle.rules.OwnedUnit
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi

/** 편성·토벌 화면에서 함께 쓰는 도깨비 카드와 빈칸 */
internal object UnitCard {
    /**
     * 도깨비 카드: 등급 색이 은은하게 번지는 바탕 위에 얼굴, 아래 빨간 엽전 표.
     * slotNumber가 있으면 왼쪽 위에 칸 번호, mark가 있으면 오른쪽 위에 그 글자 띠와 금테를 붙입니다. tag는 엽전 표 자리에 대신 쓸 글자입니다.
     */
    fun card(host: HubHost, ally: AllyDef, slotNumber: Int? = null, mark: String? = null, tag: String? = null, onClick: () -> Unit): View {
        val context = host.activity
        val stats = host.rules.battleStats(ally, host.progress.units[ally.id] ?: OwnedUnit())
        val color = BattleUi.gradeColor(ally.grade)
        val gold = slotNumber != null || mark != null
        return FrameLayout(context).apply {
            // 종이 카드 안에 얼굴을 등급 색 테두리 틀에 넣습니다. 편성된 카드는 바깥 테두리가 금색입니다.
            background = BattleUi.rounded(context, Color.rgb(250, 242, 224), 10, if (gold) BattleUi.GOLD else Color.argb(200, 150, 120, 90), if (gold) 3 else 2)
            val frame = FrameLayout(context).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.rgb(255, 252, 244), blend(color, 0.22f))).apply {
                    cornerRadius = context.dp(8).toFloat()
                    setStroke(context.dp(2), color)
                }
                setPadding(context.dp(3), context.dp(3), context.dp(3), context.dp(3))
                addView(BattleUi.faceImage(context, stats.look.image), FrameLayout.LayoutParams(-1, -1))
            }
            addView(frame, FrameLayout.LayoutParams(-1, -1).apply { setMargins(context.dp(7), context.dp(7), context.dp(7), context.dp(42)) })
            val bottom = BattleUi.column(context).apply { gravity = Gravity.CENTER_HORIZONTAL }
            bottom.addView(BattleUi.label(context, 10f, BattleUi.INK, bold = true, stats.name).apply { maxLines = 1; gravity = Gravity.CENTER; ellipsize = android.text.TextUtils.TruncateAt.END }, BattleUi.fillWidth().apply { setMargins(context.dp(3), 0, context.dp(3), context.dp(1)) })
            bottom.addView(BattleUi.label(context, 12f, Color.WHITE, bold = true, tag ?: context.getString(R.string.hub_lineup_cost, stats.cost)).apply {
                gravity = Gravity.CENTER
                background = BattleUi.rounded(context, BattleUi.RED, 6, BattleUi.GOLD, 1)
            }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(context.dp(4), 0, context.dp(4), context.dp(4)) })
            addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            slotNumber?.let {
                addView(BattleUi.label(context, 11f, Color.WHITE, bold = true, it.toString()).apply {
                    gravity = Gravity.CENTER
                    background = BattleUi.rounded(context, Color.rgb(74, 46, 28), 12, BattleUi.GOLD, 1)
                }, FrameLayout.LayoutParams(context.dp(22), context.dp(22), Gravity.START or Gravity.TOP).apply { setMargins(context.dp(3), context.dp(3), 0, 0) })
            }
            mark?.let {
                addView(BattleUi.label(context, 10f, Color.WHITE, bold = true, it).apply {
                    setPadding(context.dp(6), 0, context.dp(6), 0)
                    background = BattleUi.rounded(context, BattleUi.RED, 4)
                }, FrameLayout.LayoutParams(-2, -2, Gravity.END or Gravity.TOP).apply { setMargins(0, context.dp(4), context.dp(4), 0) })
            }
            contentDescription = stats.name
            isClickable = true
            setOnClickListener {
                GameAudio.play(Sfx.TAP)
                onClick()
            }
        }
    }

    fun emptySlot(host: HubHost, number: Int): View {
        val context = host.activity
        return BattleUi.label(context, 22f, Color.argb(120, 255, 230, 190), bold = true, number.toString()).apply {
            gravity = Gravity.CENTER
            background = BattleUi.rounded(context, Color.argb(60, 0, 0, 0), 10, Color.argb(140, 255, 215, 90), 2)
        }
    }

    /** 흰색과 등급 색을 섞습니다. ratio가 클수록 등급 색이 진해집니다. */
    private fun blend(color: Int, ratio: Float): Int {
        fun mix(c: Int) = (255 + (c - 255) * ratio).toInt()
        return Color.rgb(mix(Color.red(color)), mix(Color.green(color)), mix(Color.blue(color)))
    }
}
