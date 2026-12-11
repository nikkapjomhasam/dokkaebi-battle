package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.data.AllyDef
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi

/** 도깨비 목록. 가진 도깨비는 경험치로 강화(레벨)·진화(최대 3단계)하고, 없는 도깨비는 얻는 방법을 보여 줍니다. */
class UnitTab : HubTab {
    override val title = R.string.hub_tab_units
    override val icon = "icon_tab_units"
    private val filter = UnitFilter()

    override fun onOpen() = filter.reset()

    /** 목록 위에 놓을 등급 필터·정렬 줄 */
    fun filterBar(host: HubHost): View = filter.bar(host)

    override fun build(host: HubHost): View {
        val context = host.activity
        val list = BattleUi.column(context)
        val shown = filter.apply(host, host.data.allies)
        shown.forEach { list.addView(unitRow(host, it), BattleUi.fillWidth().apply { bottomMargin = context.dp(8) }) }
        if (shown.isEmpty()) list.addView(UnitFilter.emptyNote(host))
        return list
    }

    private fun unitRow(host: HubHost, ally: AllyDef): View {
        val context = host.activity
        val owned = host.progress.units[ally.id]
        val card = BattleUi.card(context)
        val row = BattleUi.row(context)
        val form = ally.forms[(owned?.form ?: 0).coerceIn(0, ally.forms.lastIndex)]
        // 얼굴만 보여 줍니다. 없는 도깨비는 실루엣으로 가립니다.
        row.addView(BattleUi.faceImage(context, form.look.image).apply {
            background = BattleUi.rounded(context, Color.rgb(252, 244, 226), 8, BattleUi.gradeColor(ally.grade), 2)
            setPadding(context.dp(2), context.dp(2), context.dp(2), context.dp(2))
            if (owned == null) setColorFilter(Color.argb(220, 30, 24, 36), android.graphics.PorterDuff.Mode.SRC_ATOP)
        }, LinearLayout.LayoutParams(context.dp(64), context.dp(64)))

        val info = BattleUi.column(context)
        val nameRow = BattleUi.row(context)
        nameRow.addView(BattleUi.label(context, 16f, BattleUi.INK, bold = true, if (owned != null) form.name else context.getString(R.string.hub_unit_unknown)), BattleUi.wrap())
        nameRow.addView(
            BattleUi.label(context, 11f, Color.WHITE, bold = true, ally.grade.label).apply {
                setPadding(context.dp(6), context.dp(1), context.dp(6), context.dp(1))
                background = BattleUi.rounded(context, BattleUi.gradeColor(ally.grade), 6)
            },
            BattleUi.wrap().apply { leftMargin = context.dp(8) },
        )
        info.addView(nameRow, BattleUi.wrap())
        val detail = if (owned != null) {
            val stats = host.rules.battleStats(ally, owned)
            context.getString(R.string.hub_unit_stats, owned.level, stats.maxHp, stats.damageMin, stats.damageMax, stats.cost, stats.maxTargets)
        } else {
            when (val unlock = ally.unlock) {
                null -> context.getString(R.string.hub_unit_from_gacha)
                "start" -> ""
                else -> context.getString(R.string.hub_unit_from_stage, unlock)
            }
        }
        info.addView(BattleUi.label(context, 14f, BattleUi.MUTED, text = detail), BattleUi.wrap())
        if (owned != null) info.addView(BattleUi.levelBar(context, owned.level, host.data.rules.unitLevel.maxLevel), LinearLayout.LayoutParams(context.dp(280), -2).apply { topMargin = context.dp(4) })
        row.addView(info, BattleUi.weighted().apply { leftMargin = context.dp(10) })

        if (owned != null) {
            val buttons = BattleUi.row(context, Gravity.CENTER_VERTICAL or Gravity.END)
            val levelCost = host.rules.levelUpCost(ally, owned)
            buttons.addView(
                BattleUi.button(
                    context,
                    levelCost?.let { context.getString(R.string.hub_level_up, it) }
                        ?: context.getString(if (owned.level >= host.data.rules.unitLevel.maxLevel) R.string.hub_level_max else R.string.hub_level_need_evolve),
                    BattleUi.RED, 13f,
                ) { host.rules.levelUp(host.progress, ally.id)?.let(host::commit) }.apply { isEnabled = levelCost != null && host.progress.xp >= levelCost },
                LinearLayout.LayoutParams(context.dp(BUTTON_WIDTH), -2),
            )
            if (owned.form + 1 < ally.forms.size) {
                val evolveCost = host.rules.evolveCost(ally, owned)
                // 진화하면 바뀔 모습을 미리 보여 줍니다. 아직 진화할 수 없으면 흐리게 둡니다.
                buttons.addView(BattleUi.faceImage(context, ally.forms[owned.form + 1].look.image).apply { alpha = if (evolveCost != null) 1f else 0.6f },
                    LinearLayout.LayoutParams(context.dp(60), context.dp(56)).apply { leftMargin = context.dp(10) })
                val text = evolveCost?.let { context.getString(R.string.hub_evolve, ally.forms[owned.form + 1].name, it) }
                    ?: context.getString(R.string.hub_evolve_need_level, host.rules.evolveLevelFor(owned))
                buttons.addView(
                    BattleUi.button(context, text, Color.rgb(150, 105, 30), 13f) { host.rules.evolve(host.progress, ally.id)?.let(host::commit) }
                        .apply { isEnabled = evolveCost != null && host.progress.xp >= evolveCost; minWidth = context.dp(BUTTON_WIDTH) },
                    BattleUi.wrap().apply { leftMargin = context.dp(6) },
                )
            }
            row.addView(buttons, BattleUi.wrap())
        }
        card.addView(row, BattleUi.fillWidth())
        return card
    }

    companion object {
        /** 강화 버튼 폭: 숫자 자릿수가 달라도 줄마다 버튼 크기가 같게 고정합니다. */
        const val BUTTON_WIDTH = 132
    }
}
