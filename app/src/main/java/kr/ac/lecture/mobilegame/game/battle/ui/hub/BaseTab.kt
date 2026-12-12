package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.data.BaseUpgradeDef
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi
import kotlin.math.roundToInt

/** 장승 강화: 기지 체력 · 엽전 생산 속도 · 시작 엽전 · 엽전 항아리 최대 레벨 · 호통 충전 속도 · 호통 거리. 경험치를 씁니다. */
class BaseTab : HubTab {
    override val title = R.string.hub_tab_base
    override val icon = "icon_tab_base"

    override fun build(host: HubHost): View {
        val context = host.activity
        val list = BattleUi.column(context)
        for (def in host.data.rules.baseUpgrades) {
            val level = host.progress.baseLevel(def.id)
            val cost = host.rules.baseUpgradeCost(def, level)
            val card = BattleUi.card(context)
            val row = BattleUi.row(context)
            row.addView(BattleUi.namedImage(context, "icon_up_${def.id}"), LinearLayout.LayoutParams(context.dp(56), context.dp(56)).apply { rightMargin = context.dp(10) })
            val info = BattleUi.column(context)
            info.addView(BattleUi.label(context, 16f, BattleUi.INK, bold = true, context.getString(R.string.hub_base_name, def.name, level, def.maxLevel)), BattleUi.wrap())
            info.addView(BattleUi.label(context, 14f, BattleUi.MUTED, text = effectText(context, def, level)), BattleUi.wrap())
            info.addView(BattleUi.levelBar(context, level, def.maxLevel), LinearLayout.LayoutParams(context.dp(260), -2).apply { topMargin = context.dp(4) })
            row.addView(info, BattleUi.weighted())
            row.addView(
                BattleUi.button(context, cost?.let { context.getString(R.string.hub_level_up, it) } ?: context.getString(R.string.hub_level_max), BattleUi.RED, 13f) {
                    host.rules.upgradeBase(host.progress, def.id)?.let(host::commit)
                }.apply { isEnabled = cost != null && host.progress.xp >= cost },
                LinearLayout.LayoutParams(context.dp(UnitTab.BUTTON_WIDTH), -2),
            )
            card.addView(row, BattleUi.fillWidth())
            list.addView(card, BattleUi.fillWidth().apply { bottomMargin = context.dp(8) })
        }
        return list
    }

    /** 지금 효과 → 다음 단계 효과. 장승 강화 id마다 단위가 다릅니다. */
    private fun effectText(context: Context, def: BaseUpgradeDef, level: Int): String {
        fun format(level: Int): String {
            val value = def.step * level
            return when (def.id) {
                "start_money" -> context.getString(R.string.hub_effect_money, value.roundToInt())
                "pot_cap" -> context.getString(R.string.hub_effect_pot, value.roundToInt())
                else -> context.getString(R.string.hub_effect_percent, (value * 100f).roundToInt())
            }
        }
        return if (level >= def.maxLevel) format(level) else context.getString(R.string.hub_effect_next, format(level), format(level + 1))
    }
}
