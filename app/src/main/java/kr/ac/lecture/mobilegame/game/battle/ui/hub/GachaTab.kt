package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.data.AllyDef
import kr.ac.lecture.mobilegame.game.battle.data.BattleRepository
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi
import kotlin.random.Random

/**
 * 메밀묵 뽑기. 스크롤 없이 한 화면에 다 보입니다.
 * 배경은 가마솥 배너 그림, 위쪽에 이번 뽑기 이름, 가운데에 나올 수 있는 도깨비 얼굴 줄(가진 건 「보유」 표시),
 * 아래에 큰 「1번 뽑기」「10번 뽑기」 버튼과 「확률 보기」. 확률표는 누르면 종이 창으로 뜹니다.
 * 뽑으면 [GachaShow] 연출로 결과를 보여 줍니다. 이미 가진 도깨비는 경험치로 바뀝니다.
 */
class GachaTab(private val random: Random = Random.Default) : HubTab {
    override val title = R.string.hub_tab_gacha
    override val icon = "icon_tab_gacha"
    override val scrolls = false
    private var showRates = false

    override fun build(host: HubHost): View {
        val context = host.activity
        val gacha = host.data.rules.gacha
        val screen = FrameLayout(context)
        screen.addView(BattleUi.namedImage(context, "gacha_banner").apply { scaleType = ImageView.ScaleType.CENTER_CROP }, FrameLayout.LayoutParams(-1, -1))
        // 아래쪽을 어둡게 깔아 버튼·글자가 그림 위에서도 읽히게 합니다.
        screen.addView(View(context).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.TRANSPARENT, Color.argb(120, 10, 8, 20), Color.argb(225, 10, 8, 20)),
            )
        }, FrameLayout.LayoutParams(-1, -1))

        // 그림이 복잡한 곳이라 제목 뒤에 어두운 띠를 깔아 읽히게 합니다.
        val head = BattleUi.column(context).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(context.dp(22), context.dp(6), context.dp(22), context.dp(8))
            background = BattleUi.rounded(context, BattleUi.NIGHT, 14)
        }
        head.addView(BattleUi.shadowed(BattleUi.label(context, 26f, BattleUi.GOLD, bold = true, context.getString(R.string.hub_gacha_title))), BattleUi.wrap())
        screen.addView(head, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = context.dp(10) })

        val bottom = BattleUi.column(context).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(context.dp(16), 0, context.dp(16), context.dp(14))
        }
        val faces = BattleUi.row(context)
        host.rules.gachaPool().sortedByDescending { it.grade.ordinal }.forEach { faces.addView(poolFace(host, it), LinearLayout.LayoutParams(context.dp(70), context.dp(84)).apply { setMargins(context.dp(3), 0, context.dp(3), 0) }) }
        bottom.addView(HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false; addView(faces) }, BattleUi.wrap())

        val buttons = BattleUi.row(context, Gravity.CENTER)
        buttons.addView(
            BattleUi.button(context, context.getString(R.string.hub_gacha_show_rates), Color.argb(220, 70, 60, 80), 14f) {
                showRates = true
                host.commit(host.progress)
            },
            BattleUi.wrap().apply { rightMargin = context.dp(16) },
        )
        for (count in ROLL_COUNTS) {
            val cost = gacha.cost * count
            val enough = host.progress.buckwheat >= cost && host.rules.gachaRates().isNotEmpty()
            val button = BattleUi.button(context, context.getString(R.string.hub_gacha_roll_n, count, cost), if (count == 1) BattleUi.RED else Color.rgb(176, 110, 20), 18f) {
                host.rules.rollMany(host.progress, count, random)?.let { (next, rolled) ->
                    // 결과를 먼저 저장해 연출 중 앱을 꺼도 뽑은 도깨비가 남습니다.
                    host.commit(next)
                    GachaShow(host.activity, rolled) {}.start()
                }
            }.apply {
                isEnabled = enough
                BattleUi.addIcon(this, "icon_buckwheat", 30)
                setPadding(context.dp(22), context.dp(10), context.dp(26), context.dp(10))
            }
            buttons.addView(button, LinearLayout.LayoutParams(context.dp(230), -2).apply { setMargins(context.dp(6), 0, context.dp(6), 0) })
        }
        bottom.addView(buttons, BattleUi.wrap().apply { topMargin = context.dp(10) })
        screen.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

        if (showRates) screen.addView(ratesPopup(host), FrameLayout.LayoutParams(-1, -1))
        return screen
    }

    /** 나올 수 있는 도깨비 한 칸: 얼굴 + 등급 띠. 가진 도깨비는 「보유」, 없는 도깨비는 실루엣입니다. */
    private fun poolFace(host: HubHost, ally: AllyDef): View {
        val context = host.activity
        val owned = ally.id in host.progress.units
        val color = BattleUi.gradeColor(ally.grade)
        return BattleUi.column(context).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            background = BattleUi.rounded(context, Color.argb(235, 248, 238, 216), 8, color, 3)
            setPadding(context.dp(3), context.dp(3), context.dp(3), context.dp(2))
            addView(FrameLayout(context).apply {
                addView(BattleUi.faceImage(context, ally.forms.first().look.image).apply {
                    if (!owned) setColorFilter(Color.argb(200, 30, 24, 36), android.graphics.PorterDuff.Mode.SRC_ATOP)
                }, FrameLayout.LayoutParams(-1, -1))
            }, LinearLayout.LayoutParams(context.dp(58), context.dp(54)))
            addView(BattleUi.label(context, 10f, Color.WHITE, bold = true, if (owned) context.getString(R.string.hub_gacha_owned) else ally.grade.short).apply {
                gravity = Gravity.CENTER
                background = BattleUi.rounded(context, color, 4)
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = context.dp(2) })
        }
    }

    /** 확률 보기 창: 등급별 확률·나오는 도깨비·중복 보상. 창 밖이나 닫기를 누르면 닫힙니다. */
    private fun ratesPopup(host: HubHost): View {
        val context = host.activity
        val gacha = host.data.rules.gacha
        val close = { showRates = false; host.commit(host.progress) }
        val dim = FrameLayout(context).apply {
            setBackgroundColor(Color.argb(170, 0, 0, 0))
            isClickable = true
            setOnClickListener { close() }
        }
        val paper = BattleUi.column(context).apply {
            setPadding(context.dp(70), context.dp(34), context.dp(70), context.dp(28))
            setBackgroundResource(BattleRepository.drawableId(context, "panel_paper"))
            isClickable = true
        }
        // 제목은 가운데에 두어 종이 귀퉁이 구름무늬와 겹치지 않게 합니다.
        paper.addView(BattleUi.label(context, 20f, BattleUi.RED, bold = true, context.getString(R.string.hub_gacha_rates)), BattleUi.wrap().apply { gravity = Gravity.CENTER_HORIZONTAL })
        val pool = host.rules.gachaPool().groupBy { it.grade }
        for ((grade, rate) in host.rules.gachaRates()) {
            val names = pool[grade].orEmpty().joinToString(", ") { it.forms.first().name }
            paper.addView(BattleUi.label(context, 15f, BattleUi.gradeColor(grade), bold = true, context.getString(R.string.hub_gacha_rate_line, grade.label, rate * 100f)), BattleUi.wrap().apply { topMargin = context.dp(6) })
            paper.addView(BattleUi.label(context, 13f, BattleUi.INK, text = context.getString(R.string.hub_gacha_pool_line, names, gacha.duplicateXp[grade] ?: 0)), BattleUi.wrap())
        }
        paper.addView(BattleUi.button(context, context.getString(R.string.hub_gacha_close), BattleUi.RED, 15f) { close() }, BattleUi.wrap().apply { topMargin = context.dp(12); gravity = Gravity.CENTER_HORIZONTAL })
        dim.addView(paper, FrameLayout.LayoutParams(context.dp(620), -2, Gravity.CENTER))
        return dim
    }

    companion object {
        private val ROLL_COUNTS = listOf(1, 10)
    }
}
