package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.audio.GameAudio
import kr.ac.lecture.mobilegame.game.battle.audio.Sfx
import kr.ac.lecture.mobilegame.game.battle.data.StageData
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi
import kotlin.math.sin

/**
 * 출격 화면. 가로로 긴 지도(map_world) 위에 다섯 구역이 왼쪽부터 이어지고,
 * 스테이지가 점선 길을 따라 동그란 표시로 놓입니다. 깬 판은 ✓ 도장, 도전할 판은 빨간 표시, 잠긴 판은 자물쇠, 보스 판은 보스 얼굴.
 * 고른 판 위에는 꼬마 도깨비가 통통 뛰고, 아래 막대에서 보상·편성을 확인하고 「출격!」을 누릅니다.
 */
class StageTab : HubTab {
    override val title = R.string.hub_tab_stage
    override val icon = "icon_tab_stage"
    override val scrolls = false
    private var stageId: String? = null
    /** 지난번에 그릴 때 도전할 차례였던 판. 깨서 다음 판이 열리면 그 판으로 자동으로 옮깁니다. */
    private var lastFrontier: String? = null
    /** 다시 그릴 때(다른 판 고르기) 지도가 처음으로 돌아가지 않도록 스크롤 위치를 기억합니다. */
    private var scrollX: Int? = null
    private val animators = mutableListOf<ValueAnimator>()

    override fun build(host: HubHost): View {
        val context = host.activity
        animators.forEach { it.cancel() }
        animators.clear()
        val stages = host.data.stages
        val frontier = stages.firstOrNull { host.rules.isStageOpen(host.progress, it.id) && it.id !in host.progress.cleared }
            ?: stages.last { host.rules.isStageOpen(host.progress, it.id) }
        if (stageId == null || frontier.id != lastFrontier || !host.rules.isStageOpen(host.progress, stageId!!)) {
            stageId = frontier.id
            scrollX = null
        }
        lastFrontier = frontier.id
        val stage = host.data.stage(stageId!!)

        val column = BattleUi.column(context)
        // 지도 높이: 화면 높이에서 위 막대·아래 막대를 뺀 만큼. 폭은 그림 비율을 그대로 지켜 정하고(찌그러지지 않게),
        // 그래도 화면의 MIN_SCREENS배보다 좁으면 그 폭에 맞추되 위아래를 조금 잘라 비율을 지킵니다.
        val metrics = context.resources.displayMetrics
        val mapHeight = (metrics.heightPixels - context.dp(TOP_BAR + BOTTOM_BAR)).coerceAtLeast(context.dp(240))
        val mapImage = BattleUi.namedImage(context, "map_world")
        val aspect = mapImage.drawable.intrinsicWidth.toFloat() / mapImage.drawable.intrinsicHeight
        val mapWidth = maxOf((mapHeight * aspect).toInt(), (metrics.widthPixels * MIN_SCREENS).toInt())
        val map = FrameLayout(context)
        map.addView(mapImage.apply { scaleType = ImageView.ScaleType.CENTER_CROP }, FrameLayout.LayoutParams(mapWidth, mapHeight))

        val points = stages.indices.map { nodePoint(it, stages.size, mapWidth, mapHeight) }
        val reached = stages.indexOfLast { host.rules.isStageOpen(host.progress, it.id) }
        map.addView(PathView(context, points, reached), FrameLayout.LayoutParams(mapWidth, mapHeight))

        host.data.zones.forEach { zone ->
            val first = stages.indexOfFirst { it.zoneId == zone.id }
            val x = (mapWidth * (zone.id - 0.5f) / host.data.zones.size).toInt()
            val open = host.rules.isStageOpen(host.progress, stages[first].id)
            val sign = BattleUi.label(context, 15f, Color.WHITE, bold = true, context.getString(R.string.hub_zone, zone.id, zone.name)).apply {
                setPadding(context.dp(12), context.dp(4), context.dp(12), context.dp(4))
                background = BattleUi.rounded(context, if (open) Color.argb(225, 120, 70, 35) else Color.argb(200, 70, 60, 70), 8, BattleUi.GOLD, if (open) 2 else 1)
            }
            map.addView(sign, FrameLayout.LayoutParams(-2, -2).apply { leftMargin = x - context.dp(80); topMargin = context.dp(8) })
        }

        stages.forEachIndexed { i, s -> map.addView(node(host, s, i), nodeParams(host, s, points[i])) }

        val marker = BattleUi.faceImage(context, "kkoma_1").apply {
            background = BattleUi.rounded(context, Color.WHITE, 30, BattleUi.RED, 3)
            setPadding(context.dp(3), context.dp(3), context.dp(3), context.dp(3))
            elevation = context.dp(6).toFloat()
        }
        val selected = points[stages.indexOf(stage)]
        val nodeHalf = context.dp(if (isBoss(host, stage)) BOSS_NODE else NODE) / 2
        map.addView(marker, FrameLayout.LayoutParams(context.dp(46), context.dp(46)).apply {
            leftMargin = selected.first - context.dp(23)
            topMargin = selected.second - nodeHalf - context.dp(52)
        })
        animators += ObjectAnimator.ofFloat(marker, View.TRANSLATION_Y, 0f, -context.dp(10).toFloat()).apply {
            duration = 420
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }

        val scroller = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            addView(map, FrameLayout.LayoutParams(mapWidth, mapHeight))
        }
        val keep = scrollX
        BattleUi.scrollBeforeDraw(scroller, keep ?: (selected.first - metrics.widthPixels / 2).coerceAtLeast(0), 0)
        scroller.setOnScrollChangeListener { _, x, _, _, _ -> scrollX = x }
        column.addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))
        column.addView(confirmBar(host, stage), BattleUi.fillWidth())
        return column
    }

    /** i번째 스테이지의 지도 위치. 구역마다 지도 폭의 1/5을 쓰고, 그 안에서 위아래로 굽이치게 놓습니다. */
    private fun nodePoint(i: Int, count: Int, width: Int, height: Int): Pair<Int, Int> {
        val zoneWidth = width / ZONES.toFloat()
        val perZone = (count / ZONES).coerceAtLeast(1)
        val zone = (i / perZone).coerceAtMost(ZONES - 1)
        val inZone = i - zone * perZone
        val x = zoneWidth * zone + zoneWidth * (inZone + 0.6f) / (perZone + 0.2f)
        val y = height * (0.56f + 0.2f * sin(i * 1.9f))
        return x.toInt() to y.toInt()
    }

    private fun isBoss(host: HubHost, stage: StageData) = stage.waves.any { it.baseHpBelow < 1f && host.data.enemy(it.enemyId).boss }

    private fun nodeParams(host: HubHost, stage: StageData, point: Pair<Int, Int>): FrameLayout.LayoutParams {
        val size = host.activity.dp(if (isBoss(host, stage)) BOSS_NODE else NODE)
        return FrameLayout.LayoutParams(size, size).apply { leftMargin = point.first - size / 2; topMargin = point.second - size / 2 }
    }

    /** 스테이지 표시 하나. 보스 판은 보스 얼굴, 아니면 구역 안 번호. 깬 판은 ✓, 잠긴 판은 회색에 자물쇠. */
    private fun node(host: HubHost, stage: StageData, index: Int): View {
        val context = host.activity
        val cleared = stage.id in host.progress.cleared
        val open = host.rules.isStageOpen(host.progress, stage.id)
        val selected = stage.id == stageId
        val boss = isBoss(host, stage)
        val box = FrameLayout(context).apply {
            val fill = when {
                !open -> Color.rgb(120, 114, 120)
                cleared -> Color.rgb(248, 238, 216)
                else -> BattleUi.RED
            }
            background = BattleUi.rounded(context, fill, 60, if (selected) BattleUi.GOLD else BattleUi.INK, if (selected) 5 else 3)
            elevation = context.dp(4).toFloat()
        }
        if (boss) {
            val bossFace = host.data.enemy(stage.waves.first { it.baseHpBelow < 1f && host.data.enemy(it.enemyId).boss }.enemyId)
            box.addView(BattleUi.unitImage(context, bossFace.look.image, locked = !open), FrameLayout.LayoutParams(-1, -1).apply { setMargins(context.dp(7), context.dp(7), context.dp(7), context.dp(7)) })
        } else {
            val number = index % (host.data.stages.size / ZONES).coerceAtLeast(1) + 1
            box.addView(BattleUi.label(context, 20f, if (cleared) BattleUi.INK else Color.WHITE, bold = true, number.toString()).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(-1, -1))
        }
        when {
            cleared -> box.addView(BattleUi.label(context, 12f, Color.WHITE, bold = true, "✓").apply {
                gravity = Gravity.CENTER
                background = BattleUi.rounded(context, BattleUi.RED, 20, Color.WHITE, 1)
            }, FrameLayout.LayoutParams(context.dp(22), context.dp(22), Gravity.END or Gravity.TOP))
            !open -> box.addView(BattleUi.namedImage(context, "stage_lock"), FrameLayout.LayoutParams(context.dp(28), context.dp(28), Gravity.CENTER))
        }
        box.contentDescription = context.getString(R.string.hub_stage_name, stage.id, stage.name)
        if (open) {
            box.isClickable = true
            box.setOnClickListener {
                GameAudio.play(Sfx.TAP)
                if (stageId != stage.id) {
                    stageId = stage.id
                    host.commit(host.progress)
                }
            }
        }
        return box
    }

    private fun confirmBar(host: HubHost, stage: StageData): View {
        val context = host.activity
        val bar = BattleUi.row(context).apply {
            setPadding(context.dp(12), context.dp(6), context.dp(12), context.dp(6))
            setBackgroundColor(Color.argb(235, 34, 26, 22))
        }
        val left = BattleUi.column(context)
        val cleared = stage.id in host.progress.cleared
        val title = context.getString(R.string.hub_stage_name, stage.id, stage.name) + if (isBoss(host, stage)) "  · " + context.getString(R.string.hub_stage_boss) else ""
        left.addView(BattleUi.label(context, 16f, BattleUi.GOLD, bold = true, title), BattleUi.wrap())
        val reward = buildList {
            add(context.getString(R.string.reward_xp, stage.xp))
            if (!cleared && stage.buckwheat > 0) add(context.getString(R.string.hub_stage_buckwheat_short, stage.buckwheat))
            host.data.allies.firstOrNull { it.unlock == stage.id && it.id !in host.progress.units }?.let { add(context.getString(R.string.hub_stage_unlock_unit, it.forms.first().name)) }
        }.joinToString("  ·  ")
        left.addView(BattleUi.label(context, 12f, Color.rgb(230, 220, 200), text = reward), BattleUi.wrap())
        val icons = BattleUi.row(context)
        host.rules.deck(host.progress).forEach { unit ->
            icons.addView(BattleUi.faceImage(context, unit.look.image).apply {
                background = BattleUi.rounded(context, Color.argb(230, 244, 234, 214), 6)
                setPadding(context.dp(2), context.dp(2), context.dp(2), context.dp(2))
            }, LinearLayout.LayoutParams(context.dp(36), context.dp(36)).apply { rightMargin = context.dp(3) })
        }
        left.addView(icons, BattleUi.wrap().apply { topMargin = context.dp(2) })
        bar.addView(left, BattleUi.weighted())
        bar.addView(
            BattleUi.button(context, context.getString(R.string.hub_change_lineup), Color.rgb(120, 70, 35), 15f) { host.openLineup() }
                .apply { BattleUi.addIcon(this, "icon_tab_lineup", 26) },
            BattleUi.wrap().apply { rightMargin = context.dp(10) },
        )
        bar.addView(
            BattleUi.button(context, context.getString(R.string.hub_battle_start), BattleUi.RED, 24f) { host.startStage(stage.id) }
                .apply { setPadding(context.dp(30), context.dp(10), context.dp(30), context.dp(10)) },
            BattleUi.wrap(),
        )
        return bar
    }

    /** 스테이지 사이를 잇는 점선 길. 갈 수 있는 곳까지는 진한 먹색, 그 뒤는 흐리게 그립니다. */
    @SuppressLint("ViewConstructor")
    private class PathView(context: Context, private val points: List<Pair<Int, Int>>, private val reached: Int) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = context.dp(6).toFloat()
            strokeCap = Paint.Cap.ROUND
            pathEffect = DashPathEffect(floatArrayOf(context.dp(4).toFloat(), context.dp(12).toFloat()), 0f)
        }
        private val path = Path()

        override fun onDraw(canvas: Canvas) {
            for (i in 0 until points.size - 1) {
                val (x1, y1) = points[i]
                val (x2, y2) = points[i + 1]
                paint.color = if (i < reached) Color.argb(230, 60, 30, 20) else Color.argb(110, 60, 50, 50)
                path.reset()
                path.moveTo(x1.toFloat(), y1.toFloat())
                path.quadTo((x1 + x2) / 2f, (y1 + y2) / 2f - 20f, x2.toFloat(), y2.toFloat())
                canvas.drawPath(path, paint)
            }
        }
    }

    companion object {
        private const val ZONES = 5
        /** 지도는 적어도 화면 폭의 이만큼은 되게 합니다(스테이지 25개가 겹치지 않게). */
        private const val MIN_SCREENS = 1.5f
        private const val NODE = 50
        private const val BOSS_NODE = 70
        /** 위 막대와 아래 막대 높이(dp) 어림값. 지도 높이를 정하는 데만 씁니다. */
        private const val TOP_BAR = 82
        private const val BOTTOM_BAR = 100
    }
}
