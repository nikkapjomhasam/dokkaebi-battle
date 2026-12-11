package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.audio.GameAudio
import kr.ac.lecture.mobilegame.game.battle.audio.Sfx
import kr.ac.lecture.mobilegame.game.battle.data.AllyDef
import kr.ac.lecture.mobilegame.game.battle.rules.OwnedUnit
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi

/**
 * 출격 편성. 스크롤 없이 한 화면:
 * 왼쪽은 어두운 나무판 위 출격 칸 10개(5칸 × 2줄, 칸 번호 = 전투 소환 버튼 순서), 오른쪽은 가진 도깨비 목록(세로 스크롤).
 * 칸은 등급 색 바탕에 얼굴, 아래 빨간 엽전 표. 목록에서 누르면 편성 맨 뒤에 들어가고, 다시 누르면 빠집니다.
 */
class LineupTab : HubTab {
    override val title = R.string.hub_tab_lineup
    override val icon = "icon_tab_lineup"
    override val scrolls = false
    /** 편성에 넣고 뺄 때 화면을 다시 만들어도 가진 도깨비 목록의 스크롤 위치를 지킵니다. */
    private var poolScrollY = 0

    override fun build(host: HubHost): View {
        val context = host.activity
        val size = host.data.rules.lineupSize
        val lineup = host.progress.lineup
        val screen = BattleUi.row(context, Gravity.TOP).apply { setPadding(context.dp(12), context.dp(10), context.dp(12), context.dp(10)) }

        val board = BattleUi.column(context).apply {
            setPadding(context.dp(12), context.dp(8), context.dp(12), context.dp(12))
            background = BattleUi.rounded(context, Color.rgb(74, 46, 28), 12, BattleUi.GOLD, 3)
        }
        board.addView(BattleUi.label(context, 16f, BattleUi.GOLD, bold = true, context.getString(R.string.hub_lineup_slots, lineup.size, size)), BattleUi.wrap())
        (0 until size).chunked(PER_ROW).forEach { indices ->
            val row = BattleUi.row(context, Gravity.CENTER)
            indices.forEach { index ->
                val tile = lineup.getOrNull(index)?.let { id -> card(host, host.data.ally(id), slotNumber = index + 1) { host.rules.toggleLineup(host.progress, id)?.let(host::commit) } }
                    ?: emptySlot(host, index + 1)
                row.addView(tile, LinearLayout.LayoutParams(0, context.dp(SLOT_HEIGHT), 1f).apply { setMargins(context.dp(4), context.dp(8), context.dp(4), 0) })
            }
            board.addView(row, BattleUi.fillWidth())
        }
        screen.addView(board, LinearLayout.LayoutParams(0, -2, 1.45f))

        val owned = host.data.allies.filter { it.id in host.progress.units }
        val full = lineup.size >= size
        val pool = BattleUi.column(context).apply { setPadding(context.dp(10), context.dp(8), context.dp(10), context.dp(10)) }
        pool.addView(BattleUi.label(context, 16f, BattleUi.INK, bold = true, context.getString(R.string.hub_lineup_owned, owned.size)), BattleUi.wrap())
        owned.chunked(POOL_PER_ROW).forEach { chunk ->
            val row = BattleUi.row(context, Gravity.TOP)
            repeat(POOL_PER_ROW) { i ->
                val ally = chunk.getOrNull(i)
                val tile = ally?.let {
                    val inLineup = it.id in lineup
                    card(host, it, inLineup = inLineup) { host.rules.toggleLineup(host.progress, it.id)?.let(host::commit) }
                        .apply { alpha = if (!inLineup && full) 0.45f else 1f }
                } ?: View(context)
                row.addView(tile, LinearLayout.LayoutParams(0, context.dp(POOL_HEIGHT), 1f).apply { setMargins(context.dp(3), context.dp(6), context.dp(3), 0) })
            }
            pool.addView(row, BattleUi.fillWidth())
        }
        val poolBox = FrameLayout(context).apply { background = BattleUi.rounded(context, Color.argb(235, 244, 234, 214), 12, Color.argb(200, 150, 120, 90), 2) }
        val poolScroll = ScrollView(context).apply {
            addView(pool)
            setOnScrollChangeListener { _, _, y, _, _ -> poolScrollY = y }
        }
        BattleUi.scrollBeforeDraw(poolScroll, 0, poolScrollY)
        poolBox.addView(poolScroll, FrameLayout.LayoutParams(-1, -1))
        screen.addView(poolBox, LinearLayout.LayoutParams(0, -1, 1f).apply { leftMargin = context.dp(12) })
        return screen
    }

    /**
     * 도깨비 카드: 등급 색이 은은하게 번지는 바탕 위에 얼굴, 아래 빨간 엽전 표.
     * slotNumber가 있으면 왼쪽 위에 칸 번호, inLineup이면 「출격」 띠와 금테를 붙입니다.
     */
    private fun card(host: HubHost, ally: AllyDef, slotNumber: Int? = null, inLineup: Boolean = false, onClick: () -> Unit): View {
        val context = host.activity
        val stats = host.rules.battleStats(ally, host.progress.units[ally.id] ?: OwnedUnit())
        val color = BattleUi.gradeColor(ally.grade)
        val gold = slotNumber != null || inLineup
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
            bottom.addView(BattleUi.label(context, 12f, Color.WHITE, bold = true, context.getString(R.string.hub_lineup_cost, stats.cost)).apply {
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
            if (inLineup) {
                addView(BattleUi.label(context, 10f, Color.WHITE, bold = true, context.getString(R.string.hub_lineup_in_short)).apply {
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

    private fun emptySlot(host: HubHost, number: Int): View {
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

    companion object {
        private const val PER_ROW = 5
        private const val POOL_PER_ROW = 3
        private const val SLOT_HEIGHT = 104
        private const val POOL_HEIGHT = 112
    }
}
