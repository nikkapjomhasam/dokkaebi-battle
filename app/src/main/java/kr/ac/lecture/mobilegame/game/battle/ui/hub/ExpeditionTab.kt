package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.audio.GameAudio
import kr.ac.lecture.mobilegame.game.battle.audio.Sfx
import kr.ac.lecture.mobilegame.game.battle.data.BattleRepository
import kr.ac.lecture.mobilegame.game.battle.rules.ExpeditionReward
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi
import kotlin.random.Random

/**
 * 토벌. 도깨비를 정해진 수까지 골라 보내 두면 정해진 시간 뒤에 경험치를, 운이 좋으면 메밀묵도 받습니다.
 * 왼쪽 나무판에 토벌대 칸·남은 시간·버튼, 오른쪽에 가진 도깨비 목록. 토벌 중에도 그 도깨비로 전투에 나갈 수 있습니다.
 */
class ExpeditionTab(private val random: Random = Random.Default) : HubTab {
    override val title = R.string.hub_tab_expedition
    override val icon = "unit_reaper"
    override val scrolls = false
    /** 출발 전에 고른 도깨비(누른 순서) */
    private val picked = mutableListOf<String>()
    private var poolScrollY = 0
    private val filter = UnitFilter { poolScrollY = 0 }

    override fun onOpen() = filter.reset()

    override fun hasNews(host: HubHost) = host.rules.expeditionReady(host.progress, System.currentTimeMillis())

    override fun build(host: HubHost): View {
        val context = host.activity
        val rule = host.data.rules.expedition
        val sent = host.progress.expedition
        picked.retainAll { it in host.progress.units }
        val shown = sent?.units ?: picked
        val ready = host.rules.expeditionReady(host.progress, System.currentTimeMillis())
        val screen = BattleUi.row(context, Gravity.TOP).apply { setPadding(context.dp(12), context.dp(10), context.dp(12), context.dp(10)) }

        val board = BattleUi.column(context).apply {
            setPadding(context.dp(14), context.dp(8), context.dp(14), context.dp(12))
            background = BattleUi.rounded(context, Color.rgb(74, 46, 28), 12, BattleUi.GOLD, 3)
        }
        board.addView(BattleUi.label(context, 16f, BattleUi.GOLD, bold = true, context.getString(R.string.expedition_slots, shown.size, rule.slots)), BattleUi.wrap())
        val slots = BattleUi.row(context, Gravity.CENTER)
        repeat(rule.slots) { index ->
            val tile = shown.getOrNull(index)?.let { id ->
                UnitCard.card(host, host.data.ally(id), slotNumber = index + 1, tag = levelTag(host, id)) {
                    if (sent == null) {
                        picked.remove(id)
                        host.commit(host.progress)
                    }
                }
            } ?: UnitCard.emptySlot(host, index + 1)
            slots.addView(tile, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(context.dp(5), 0, context.dp(5), 0) })
        }
        board.addView(slots, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = context.dp(8) })

        val status = BattleUi.label(context, 14f, Color.rgb(240, 228, 204), bold = true).apply { gravity = Gravity.CENTER }
        board.addView(status, BattleUi.fillWidth().apply { topMargin = context.dp(12) })
        val action = when {
            sent == null -> BattleUi.button(context, context.getString(R.string.expedition_start, rule.hours.toInt()), BattleUi.RED, 17f) {
                host.rules.startExpedition(host.progress, picked.toList(), System.currentTimeMillis())?.let {
                    picked.clear()
                    GameAudio.play(Sfx.SUMMON)
                    host.commit(it)
                }
            }.apply { isEnabled = picked.isNotEmpty() }
            else -> BattleUi.button(context, context.getString(R.string.expedition_collect), BattleUi.RED, 17f) {
                host.rules.collectExpedition(host.progress, System.currentTimeMillis(), random)?.let { (next, reward) ->
                    GameAudio.play(Sfx.POT)
                    host.commit(next)
                    host.openPopup { close -> rewardPopup(host, reward, close) }
                }
            }.apply { isEnabled = ready }
        }
        action.gravity = Gravity.CENTER
        board.addView(action, LinearLayout.LayoutParams(-1, -2).apply { setMargins(context.dp(5), context.dp(10), context.dp(5), 0) })
        when {
            sent == null -> status.text = if (picked.isEmpty()) context.getString(R.string.expedition_pick) else context.getString(R.string.expedition_expected, host.rules.expeditionXp(host.progress, picked))
            ready -> status.text = context.getString(R.string.expedition_ready)
            else -> countDown(host, status, host.rules.expeditionEndsAt(sent))
        }
        screen.addView(board, LinearLayout.LayoutParams(0, -1, 1.2f))

        val owned = host.data.allies.filter { it.id in host.progress.units }
        val listed = filter.apply(host, owned)
        val full = picked.size >= rule.slots
        val pool = BattleUi.column(context).apply { setPadding(context.dp(10), context.dp(8), context.dp(10), context.dp(10)) }
        val poolHead = BattleUi.row(context)
        poolHead.addView(BattleUi.label(context, 16f, BattleUi.INK, bold = true, context.getString(R.string.hub_lineup_owned, owned.size)), BattleUi.weighted())
        poolHead.addView(filter.sortButton(host), BattleUi.wrap())
        pool.addView(poolHead, BattleUi.fillWidth())
        pool.addView(filter.gradeChips(host), BattleUi.wrap().apply { topMargin = context.dp(6) })
        if (listed.isEmpty()) pool.addView(UnitFilter.emptyNote(host))
        listed.chunked(POOL_PER_ROW).forEach { chunk ->
            val row = BattleUi.row(context, Gravity.TOP)
            repeat(POOL_PER_ROW) { i ->
                val ally = chunk.getOrNull(i)
                val tile = ally?.let {
                    val away = sent != null && it.id in sent.units
                    val chosen = sent == null && it.id in picked
                    val mark = if (away) context.getString(R.string.expedition_away) else if (chosen) context.getString(R.string.expedition_picked) else null
                    UnitCard.card(host, it, mark = mark, tag = levelTag(host, it.id)) {
                        if (sent == null && (chosen || !full)) {
                            if (chosen) picked.remove(it.id) else picked.add(it.id)
                            host.commit(host.progress)
                        }
                    }.apply { alpha = if (sent != null && !away || sent == null && !chosen && full) 0.45f else 1f }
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

    private fun levelTag(host: HubHost, id: String) = host.activity.getString(R.string.expedition_level, host.progress.units[id]?.level ?: 1)

    /** 남은 시간을 1초마다 고쳐 쓰고, 다 되면 화면을 다시 그려 「보상 받기」를 켭니다. 화면에서 떨어지면 멈춥니다. */
    private fun countDown(host: HubHost, label: TextView, endsAt: Long) {
        val tick = object : Runnable {
            override fun run() {
                val left = endsAt - System.currentTimeMillis()
                if (left <= 0) {
                    if (label.isAttachedToWindow) host.commit(host.progress)
                    return
                }
                val seconds = (left + 999) / 1000
                label.text = label.context.getString(R.string.expedition_running, "%02d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60))
                label.postDelayed(this, 1000)
            }
        }
        tick.run()
        label.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = Unit
            override fun onViewDetachedFromWindow(view: View) {
                label.removeCallbacks(tick)
            }
        })
    }

    private fun rewardPopup(host: HubHost, reward: ExpeditionReward, close: () -> Unit): View {
        val context = host.activity
        val paper = BattleUi.column(context).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(context.dp(60), context.dp(34), context.dp(60), context.dp(28))
            setBackgroundResource(BattleRepository.drawableId(context, "panel_paper"))
        }
        paper.addView(BattleUi.label(context, 24f, BattleUi.RED, bold = true, context.getString(R.string.expedition_result)), BattleUi.wrap())
        paper.addView(BattleUi.label(context, 17f, BattleUi.INK, bold = true, context.getString(R.string.reward_xp, reward.xp)), BattleUi.wrap().apply { topMargin = context.dp(10) })
        if (reward.buckwheat > 0) {
            paper.addView(BattleUi.label(context, 17f, BattleUi.INK, bold = true, context.getString(R.string.hub_stage_buckwheat_short, reward.buckwheat)), BattleUi.wrap().apply { topMargin = context.dp(4) })
        }
        paper.addView(BattleUi.button(context, context.getString(R.string.hub_gacha_close), BattleUi.RED, 15f) { close() }, BattleUi.wrap().apply { topMargin = context.dp(14) })
        return FrameLayout(context).apply { addView(paper, FrameLayout.LayoutParams(context.dp(420), -2)) }
    }

    companion object {
        private const val POOL_PER_ROW = 3
        private const val POOL_HEIGHT = 112
    }
}
