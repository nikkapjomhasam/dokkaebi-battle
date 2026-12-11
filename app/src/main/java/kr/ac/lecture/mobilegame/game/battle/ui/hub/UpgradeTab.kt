package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.graphics.Color
import android.view.Gravity
import android.view.View
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi

/** 도깨비 강화와 장승(기지) 강화를 한 화면에 두고 위쪽 버튼으로 바꿔 봅니다. */
class UpgradeTab : HubTab {
    override val title = R.string.hub_tab_upgrade
    override val icon = "icon_tab_units"
    private val sections = listOf(R.string.hub_upgrade_units to UnitTab(), R.string.hub_upgrade_base to BaseTab())
    private var selected = 0

    override fun onOpen() = sections.forEach { it.second.onOpen() }

    override fun build(host: HubHost): View {
        val context = host.activity
        val column = BattleUi.column(context)
        val switch = BattleUi.row(context, Gravity.START or Gravity.CENTER_VERTICAL)
        sections.forEachIndexed { index, (name, section) ->
            val on = index == selected
            switch.addView(
                BattleUi.button(context, context.getString(name), if (on) BattleUi.RED else Color.rgb(120, 100, 85), 15f) {
                    if (selected != index) {
                        selected = index
                        host.commit(host.progress)
                    }
                }.apply { BattleUi.addIcon(this, section.icon, 26) },
                BattleUi.wrap().apply { rightMargin = context.dp(8) },
            )
        }
        (sections[selected].second as? UnitTab)?.let { units ->
            switch.addView(View(context), BattleUi.weighted())
            switch.addView(units.filterBar(host), BattleUi.wrap())
        }
        column.addView(switch, BattleUi.fillWidth().apply { bottomMargin = context.dp(8) })
        column.addView(sections[selected].second.build(host), BattleUi.fillWidth())
        return column
    }
}
