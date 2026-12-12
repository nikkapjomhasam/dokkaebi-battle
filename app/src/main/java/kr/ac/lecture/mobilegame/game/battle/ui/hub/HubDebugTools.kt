package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.graphics.Color
import android.view.View
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.rules.OwnedUnit
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi

/** 시연 · 점검용: 재화 추가, 토벌 시간 넘기기, 진행 초기화. 점검용 빌드의 홈에만 보입니다. */
internal object HubDebugTools {
    fun build(host: HubHost, resetSaved: () -> Unit): View = with(host.activity) {
        BattleUi.row(this).apply {
            val gray = Color.argb(150, 60, 60, 70)
            addView(BattleUi.button(context, getString(R.string.hub_debug_resources), gray, 10f) {
                val progress = host.progress
                host.commit(progress.copy(xp = progress.xp + 5000, buckwheat = progress.buckwheat + 300))
            }, BattleUi.wrap())
            addView(BattleUi.button(context, getString(R.string.hub_debug_unlock_all), gray, 10f) {
                val progress = host.progress
                val data = host.rules.data
                host.commit(progress.copy(
                    xp = progress.xp + 100000,
                    buckwheat = progress.buckwheat + 10000,
                    cleared = data.stages.map { it.id }.toSet(),
                    units = data.allies.associate { it.id to (progress.units[it.id] ?: OwnedUnit()) },
                ))
            }, BattleUi.wrap().apply { leftMargin = dp(6) })
            addView(BattleUi.button(context, getString(R.string.hub_debug_expedition), gray, 10f) {
                val progress = host.progress
                progress.expedition?.let { host.commit(progress.copy(expedition = it.copy(startedAt = 0L, onServer = false))) }
            }, BattleUi.wrap().apply { leftMargin = dp(6) })
            addView(BattleUi.button(context, getString(R.string.hub_debug_reset), gray, 10f) {
                resetSaved()
                host.commit(host.rules.newProgress())
            }, BattleUi.wrap().apply { leftMargin = dp(6) })
        }
    }
}
