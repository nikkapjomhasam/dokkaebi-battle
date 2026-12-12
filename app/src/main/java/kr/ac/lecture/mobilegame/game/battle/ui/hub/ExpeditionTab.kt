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
import kr.ac.lecture.mobilegame.game.battle.net.ExpeditionServer
import kr.ac.lecture.mobilegame.game.battle.net.ServerClock
import kr.ac.lecture.mobilegame.game.battle.rules.Expedition
import kr.ac.lecture.mobilegame.game.battle.rules.ExpeditionReward
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi
import kotlin.random.Random

/**
 * 토벌. 도깨비를 정해진 수까지 골라 보내 두면 정해진 시간 뒤에 경험치를, 운이 좋으면 메밀묵도 받습니다.
 * 왼쪽 나무판에 토벌대 칸·남은 시간·버튼, 오른쪽에 가진 도깨비 목록. 토벌 중에도 그 도깨비로 전투에 나갈 수 있습니다.
 * 출발할 때 서버에 닿으면 출발 시각을 서버에 적고 보상도 서버가 시간을 확인한 뒤에 줍니다([ExpeditionServer]).
 * 서버에 닿지 못한 채 출발한 토벌은 기기 시계로 잽니다.
 */
class ExpeditionTab(private val random: Random = Random.Default) : HubTab {
    override val title = R.string.hub_tab_expedition
    override val icon = "unit_reaper"
    override val scrolls = false
    /** 출발 전에 고른 도깨비(누른 순서) */
    private val picked = mutableListOf<String>()
    private var poolScrollY = 0
    private val filter = UnitFilter { poolScrollY = 0 }
    /** 서버 답을 기다리는 중 */
    private var busy = false
    /** 서버에 적힌 토벌의 보상을 받으려 했지만 서버에 닿지 못함 */
    private var offline = false

    override fun onOpen() {
        filter.reset()
        offline = false
    }

    override fun hasNews(host: HubHost) = host.progress.expedition?.let { host.rules.expeditionReady(host.progress, clock(it)) } ?: false

    /** 서버에 적힌 토벌은 서버 시간(아직 못 받았으면 기기 시간), 아니면 기기 시간 */
    private fun clock(sent: Expedition) = (if (sent.onServer) ServerClock.now() else null) ?: System.currentTimeMillis()

    override fun build(host: HubHost): View {
        val context = host.activity
        val rule = host.data.rules.expedition
        val sent = host.progress.expedition
        picked.retainAll { it in host.progress.units }
        val shown = sent?.units ?: picked
        val ready = sent != null && host.rules.expeditionReady(host.progress, clock(sent))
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
                start(host)
            }.apply { isEnabled = !busy && picked.isNotEmpty() }
            else -> BattleUi.button(context, context.getString(R.string.expedition_collect), BattleUi.RED, 17f) {
                collect(host, sent)
            }.apply { isEnabled = !busy && ready }
        }
        action.gravity = Gravity.CENTER
        board.addView(action, LinearLayout.LayoutParams(-1, -2).apply { setMargins(context.dp(5), context.dp(10), context.dp(5), 0) })
        when {
            busy -> status.text = context.getString(R.string.expedition_checking)
            sent == null -> status.text = if (picked.isEmpty()) context.getString(R.string.expedition_pick) else context.getString(R.string.expedition_expected, host.rules.expeditionXp(host.progress, picked))
            offline -> status.text = context.getString(R.string.expedition_offline)
            ready -> status.text = context.getString(R.string.expedition_ready)
            else -> countDown(host, status, sent)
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

    /** 서버에 닿으면 서버가 적은 출발 시각으로, 닿지 못하면 기기 시각으로 출발합니다. */
    private fun start(host: HubHost) {
        val ids = picked.toList()
        busy = true
        host.commit(host.progress)
        ExpeditionServer.start(host.activity) { startedAt ->
            busy = false
            if (host.activity.isDestroyed) return@start
            val next = host.rules.startExpedition(host.progress, ids, startedAt ?: System.currentTimeMillis(), onServer = startedAt != null)
            if (next != null) {
                picked.clear()
                GameAudio.play(Sfx.SUMMON)
            }
            host.commit(next ?: host.progress)
        }
    }

    /**
     * 서버에 적힌 토벌은 서버가 시간이 다 됐다고 답해야 보상을 받습니다. 아직이면 저장된 출발 시각을 서버 기록으로 맞추고,
     * 서버에 기록이 없으면 저장된 출발 시각과 서버 시간으로 확인합니다.
     */
    private fun collect(host: HubHost, sent: Expedition) {
        if (!sent.onServer) return reward(host, System.currentTimeMillis())
        busy = true
        host.commit(host.progress)
        ExpeditionServer.collect(host.activity, host.data.rules.expedition.hours) { check ->
            busy = false
            if (host.activity.isDestroyed) return@collect
            offline = check == null
            when {
                check == null -> host.commit(host.progress)
                check.ok -> reward(host, maxOf(check.now, host.rules.expeditionEndsAt(sent)))
                check.startedAt == null -> reward(host, check.now)
                else -> ServerClock.sync { host.commit(host.progress.copy(expedition = sent.copy(startedAt = check.startedAt))) }
            }
        }
    }

    private fun reward(host: HubHost, now: Long) {
        val collected = host.rules.collectExpedition(host.progress, now, random) ?: return host.commit(host.progress)
        GameAudio.play(Sfx.POT)
        host.commit(collected.first)
        host.openPopup { close -> rewardPopup(host, collected.second, close) }
    }

    /** 남은 시간을 1초마다 고쳐 쓰고, 다 되면 화면을 다시 그려 「보상 받기」를 켭니다. 화면에서 떨어지면 멈춥니다. */
    private fun countDown(host: HubHost, label: TextView, sent: Expedition) {
        val endsAt = host.rules.expeditionEndsAt(sent)
        val tick = object : Runnable {
            override fun run() {
                val left = endsAt - clock(sent)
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
