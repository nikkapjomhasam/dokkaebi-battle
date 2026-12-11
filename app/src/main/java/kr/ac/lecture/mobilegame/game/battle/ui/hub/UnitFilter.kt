package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.audio.GameAudio
import kr.ac.lecture.mobilegame.game.battle.audio.Sfx
import kr.ac.lecture.mobilegame.game.battle.data.AllyDef
import kr.ac.lecture.mobilegame.game.battle.data.Grade
import kr.ac.lecture.mobilegame.game.battle.rules.OwnedUnit
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi

/**
 * 도깨비 목록의 등급 필터와 정렬. 화면마다 하나씩 두고, 고른 값은 화면을 다시 그려도 남습니다.
 * 가진 도깨비가 늘 앞에 오고, 그 안에서 고른 기준으로 줄을 세웁니다. 기준이 같으면 units.json 순서입니다.
 * 한번 세운 줄은 [reset]을 부르거나 필터·정렬·보유 도깨비가 바뀔 때까지 그대로 둡니다. 강화로 레벨이 바뀌어도 누르던 줄이 자리를 옮기지 않습니다.
 * 값이 바뀌면 onChange를 부른 뒤 화면을 다시 그립니다.
 */
internal class UnitFilter(private val onChange: () -> Unit = {}) {
    private enum class Sort(val label: Int) { GRADE(R.string.unit_sort_grade), LEVEL(R.string.unit_sort_level), COST(R.string.unit_sort_cost) }

    /** null이면 모든 등급 */
    private var grade: Grade? = null
    private var sort = Sort.GRADE
    /** 지금 보여 주는 순서(id)와 그때 가진 도깨비. null이면 다음에 새로 줄을 세웁니다. */
    private var order: List<String>? = null
    private var ownedThen: Set<String> = emptySet()

    /** 다음에 그릴 때 줄을 새로 세웁니다. */
    fun reset() {
        order = null
    }

    fun apply(host: HubHost, allies: List<AllyDef>): List<AllyDef> {
        fun level(ally: AllyDef) = host.progress.units[ally.id]?.level ?: 0
        fun cost(ally: AllyDef) = host.rules.battleStats(ally, host.progress.units[ally.id] ?: OwnedUnit()).cost
        val owned = host.progress.units.keys.toSet()
        val listed = allies.filter { grade == null || it.grade == grade }
        order?.takeIf { owned == ownedThen && it.toSet() == listed.map(AllyDef::id).toSet() }?.let { kept ->
            return listed.sortedBy { kept.indexOf(it.id) }
        }
        val by = when (sort) {
            Sort.GRADE -> compareByDescending<AllyDef> { it.grade.ordinal }.thenByDescending(::level)
            Sort.LEVEL -> compareByDescending<AllyDef>(::level).thenByDescending { it.grade.ordinal }
            Sort.COST -> compareBy<AllyDef>(::cost)
        }
        return listed.sortedWith(compareByDescending<AllyDef> { it.id in owned }.then(by)).also { sorted ->
            order = sorted.map(AllyDef::id)
            ownedThen = owned
        }
    }

    /** 등급 칩 줄: 전체 + 등급마다 하나. 고른 칩은 등급 색으로 칠합니다. */
    fun gradeChips(host: HubHost): View {
        val context = host.activity
        val row = BattleUi.row(context)
        val choices: List<Grade?> = listOf(null) + Grade.entries
        choices.forEach { choice ->
            val on = choice == grade
            val color = choice?.let(BattleUi::gradeColor) ?: BattleUi.INK
            row.addView(
                chip(host, choice?.short ?: context.getString(R.string.unit_filter_all), if (on) Color.WHITE else color, if (on) color else Color.argb(150, 255, 252, 244), color) { grade = choice },
                BattleUi.wrap().apply { rightMargin = context.dp(4) },
            )
        }
        return row
    }

    /** 정렬 버튼: 누를 때마다 다음 기준으로 바뀝니다. */
    fun sortButton(host: HubHost): View =
        chip(host, host.activity.getString(R.string.unit_sort, host.activity.getString(sort.label)), Color.WHITE, Color.rgb(120, 100, 85), Color.rgb(120, 100, 85)) {
            sort = Sort.entries[(sort.ordinal + 1) % Sort.entries.size]
        }

    /** 등급 칩과 정렬 버튼을 한 줄에 놓습니다. */
    fun bar(host: HubHost): View = BattleUi.row(host.activity).apply {
        addView(gradeChips(host), BattleUi.wrap())
        addView(sortButton(host), BattleUi.wrap().apply { leftMargin = host.activity.dp(6) })
    }

    private fun chip(host: HubHost, text: String, textColor: Int, fill: Int, stroke: Int, change: () -> Unit): View {
        val context = host.activity
        return BattleUi.label(context, 12f, textColor, bold = true, text).apply {
            gravity = Gravity.CENTER
            minWidth = context.dp(40)
            setPadding(context.dp(9), context.dp(5), context.dp(9), context.dp(5))
            background = BattleUi.rounded(context, fill, 14, stroke, 2)
            isClickable = true
            setOnClickListener {
                GameAudio.play(Sfx.TAP)
                change()
                reset()
                onChange()
                host.commit(host.progress)
            }
        }
    }

    companion object {
        /** 필터에 걸리는 도깨비가 없을 때 목록 자리에 두는 글 */
        fun emptyNote(host: HubHost): View = BattleUi.label(host.activity, 13f, BattleUi.MUTED, text = host.activity.getString(R.string.unit_filter_empty)).apply {
            gravity = Gravity.CENTER
            setPadding(0, host.activity.dp(24), 0, host.activity.dp(24))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
    }
}
