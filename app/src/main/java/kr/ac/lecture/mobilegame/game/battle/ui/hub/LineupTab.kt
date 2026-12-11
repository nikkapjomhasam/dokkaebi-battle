package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi

/**
 * 출격 편성. 스크롤 없이 한 화면:
 * 왼쪽은 어두운 나무판 위 출격 칸 10개(5칸 × 2줄, 칸 번호 = 전투 소환 버튼 순서), 오른쪽은 가진 도깨비 목록(세로 스크롤).
 * 칸은 등급 색 바탕에 얼굴, 아래 빨간 엽전 표. 목록에서 누르면 편성 맨 뒤에 들어가고, 다시 누르면 빠집니다.
 * 카드를 끌어 원하는 칸에 놓으면 그 자리로 들어가거나 자리를 바꾸고, 편성 칸의 카드를 목록으로 끌어다 놓으면 빠집니다.
 */
class LineupTab : HubTab {
    override val title = R.string.hub_tab_lineup
    override val icon = "icon_tab_lineup"
    override val scrolls = false
    /** 편성에 넣고 뺄 때 화면을 다시 만들어도 가진 도깨비 목록의 스크롤 위치를 지킵니다. */
    private var poolScrollY = 0
    private val filter = UnitFilter { poolScrollY = 0 }
    /** 지금 끄는 카드가 편성 칸에서 나온 것이면 true. 목록에 놓았을 때 편성에서 뺄지 정합니다. */
    private var draggingFromSlot = false

    override fun onOpen() = filter.reset()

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
                val tile = lineup.getOrNull(index)?.let { id -> UnitCard.card(host, host.data.ally(id), slotNumber = index + 1) { host.rules.toggleLineup(host.progress, id)?.let(host::commit) } }
                    ?: UnitCard.emptySlot(host, index + 1)
                lineup.getOrNull(index)?.let { UnitCard.draggable(tile, it, sidewaysOnly = false) { draggingFromSlot = true } }
                UnitCard.dropTarget(tile) { id -> host.rules.placeInLineup(host.progress, id, index)?.let(host::commit) }
                row.addView(tile, LinearLayout.LayoutParams(0, context.dp(SLOT_HEIGHT), 1f).apply { setMargins(context.dp(4), 0, context.dp(4), 0) })
            }
            board.addView(row, BattleUi.fillWidth().apply { topMargin = context.dp(8) })
        }
        screen.addView(board, LinearLayout.LayoutParams(0, -2, 1.45f))

        val owned = host.data.allies.filter { it.id in host.progress.units }
        val shown = filter.apply(host, owned)
        val full = lineup.size >= size
        val pool = BattleUi.column(context).apply { setPadding(context.dp(10), context.dp(8), context.dp(10), context.dp(10)) }
        val poolHead = BattleUi.row(context)
        poolHead.addView(BattleUi.label(context, 16f, BattleUi.INK, bold = true, context.getString(R.string.hub_lineup_owned, owned.size)), BattleUi.weighted())
        poolHead.addView(filter.sortButton(host), BattleUi.wrap())
        pool.addView(poolHead, BattleUi.fillWidth())
        pool.addView(filter.gradeChips(host), BattleUi.wrap().apply { topMargin = context.dp(6) })
        if (shown.isEmpty()) pool.addView(UnitFilter.emptyNote(host))
        shown.chunked(POOL_PER_ROW).forEach { chunk ->
            val row = BattleUi.row(context, Gravity.TOP)
            repeat(POOL_PER_ROW) { i ->
                val ally = chunk.getOrNull(i)
                val tile = ally?.let {
                    val inLineup = it.id in lineup
                    UnitCard.card(host, it, mark = if (inLineup) context.getString(R.string.hub_lineup_in_short) else null) { host.rules.toggleLineup(host.progress, it.id)?.let(host::commit) }
                        .apply { alpha = if (!inLineup && full) 0.45f else 1f }
                        .also { card -> UnitCard.draggable(card, it.id, sidewaysOnly = true) { draggingFromSlot = false } }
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
        UnitCard.dropTarget(poolBox, grow = false) { id -> if (draggingFromSlot && id in host.progress.lineup) host.rules.toggleLineup(host.progress, id)?.let(host::commit) }
        screen.addView(poolBox, LinearLayout.LayoutParams(0, -1, 1f).apply { leftMargin = context.dp(12) })
        return screen
    }

    companion object {
        private const val PER_ROW = 5
        private const val POOL_PER_ROW = 3
        private const val SLOT_HEIGHT = 104
        private const val POOL_HEIGHT = 112
    }
}
