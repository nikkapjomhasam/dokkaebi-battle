package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Color
import android.graphics.PorterDuff
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.audio.GameAudio
import kr.ac.lecture.mobilegame.game.battle.audio.Sfx
import kr.ac.lecture.mobilegame.game.battle.data.Grade
import kr.ac.lecture.mobilegame.game.battle.rules.GachaResult
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi

/**
 * 뽑기 연출. 화면 전체를 덮고 [가마솥 흔들림 → 번쩍 → 빛 터짐과 함께 도깨비 등장] 순서로 한 명씩 보여 줍니다.
 * 등급이 높을수록 흔들림이 길고 세며, 빛 색이 등급 색으로 바뀌고, 슈퍼레어 이상은 화면이 흔들리고 빛이 계속 돕니다.
 * 화면을 누르면 다음 결과로 넘어가고, 여러 번 뽑았으면 마지막에 전체 결과를 한 번에 보여 줍니다.
 * 여러 번 뽑았을 때는 「건너뛰기」로 남은 연출을 넘기고 바로 전체 결과로 갈 수 있습니다.
 */
class GachaShow(private val activity: Activity, private val results: List<GachaResult>, private val onClosed: () -> Unit) {
    private val root = FrameLayout(activity).apply {
        setBackgroundColor(Color.argb(235, 16, 12, 22))
        isClickable = true
    }
    private val running = mutableListOf<Animator>()
    private var index = 0
    /** 지금 단계 연출이 끝나 다음으로 넘어갈 수 있으면 true */
    private var ready = false

    fun start() {
        activity.findViewById<FrameLayout>(android.R.id.content).addView(root, FrameLayout.LayoutParams(-1, -1))
        root.setOnClickListener { if (ready) next() }
        showPot(results[index])
    }

    private fun next() {
        index++
        when {
            index < results.size -> showPot(results[index])
            index == results.size && results.size > 1 -> showSummary()
            else -> close()
        }
    }

    private fun clear() {
        // 목록을 먼저 비워, 취소될 때 불리는 onAnimationEnd가 다음 단계로 넘어가지 않게 합니다.
        val stopping = running.toList()
        running.clear()
        stopping.forEach { it.cancel() }
        root.removeAllViews()
        root.translationX = 0f
        ready = false
    }

    private fun Animator.track() = apply { running += this; start() }

    private fun showPot(result: GachaResult) {
        clear()
        GameAudio.play(Sfx.GACHA_SHAKE)
        val grade = result.unit.grade
        val pot = image("gacha_pot")
        root.addView(pot, FrameLayout.LayoutParams(activity.dp(220), activity.dp(220), Gravity.CENTER))
        root.addView(
            BattleUi.label(activity, 16f, BattleUi.GOLD, bold = true, activity.getString(R.string.gacha_show_counter, index + 1, results.size)),
            FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = activity.dp(20) },
        )
        // 등급이 높을수록 오래, 크게 흔들립니다. 높은 등급은 끝에 솥이 등급 색으로 물듭니다.
        addSkip()
        val level = grade.ordinal
        val shakes = 4 + level * 2
        val angle = 6f + level * 3f
        val wobble = ObjectAnimator.ofFloat(pot, View.ROTATION, 0f, angle, -angle, 0f).apply {
            duration = 260
            repeatCount = shakes / 2
            interpolator = LinearInterpolator()
        }
        val hop = ObjectAnimator.ofFloat(pot, View.TRANSLATION_Y, 0f, -activity.dp(10).toFloat(), 0f).apply {
            duration = 260
            repeatCount = shakes / 2
        }
        AnimatorSet().apply {
            playTogether(wobble, hop)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (running.contains(animation)) flash(result)
                }
            })
        }.track()
        if (level >= Grade.SUPER_RARE.ordinal) {
            ValueAnimator.ofArgb(Color.TRANSPARENT, withAlpha(BattleUi.gradeColor(grade), 150)).apply {
                duration = 260L * (shakes / 2 + 1)
                addUpdateListener { pot.setColorFilter(it.animatedValue as Int, PorterDuff.Mode.SRC_ATOP) }
            }.track()
        }
    }

    private fun flash(result: GachaResult) {
        GameAudio.play(Sfx.GACHA_FLASH)
        val white = View(activity).apply { setBackgroundColor(Color.WHITE); alpha = 0f }
        root.addView(white, FrameLayout.LayoutParams(-1, -1))
        ObjectAnimator.ofFloat(white, View.ALPHA, 0f, 1f).apply {
            duration = 180
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (running.contains(animation)) reveal(result)
                }
            })
        }.track()
    }

    private fun reveal(result: GachaResult) {
        clear()
        val unit = result.unit
        val grade = unit.grade
        val color = BattleUi.gradeColor(grade)
        val high = grade.ordinal >= Grade.SUPER_RARE.ordinal
        GameAudio.play(if (high) Sfx.GACHA_RARE else Sfx.GACHA_REVEAL)

        val burst = image("fx_burst")
        burst.setColorFilter(withAlpha(color, 170), PorterDuff.Mode.SRC_ATOP)
        root.addView(burst, FrameLayout.LayoutParams(activity.dp(420), activity.dp(420), Gravity.CENTER))
        ObjectAnimator.ofFloat(burst, View.ROTATION, 0f, 360f).apply {
            duration = if (high) 4000 else 9000
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
        }.track()
        pop(burst, 0.3f, 1f, 420)

        val column = BattleUi.column(activity).apply { gravity = Gravity.CENTER_HORIZONTAL }
        val picture = BattleUi.unitImage(activity, unit.forms.first().look.image)
        column.addView(picture, LinearLayout.LayoutParams(activity.dp(180), activity.dp(170)))
        column.addView(
            BattleUi.label(activity, if (high) 26f else 20f, Color.WHITE, bold = true, grade.label).apply {
                setPadding(activity.dp(12), activity.dp(2), activity.dp(12), activity.dp(2))
                background = BattleUi.rounded(activity, color, 8, BattleUi.GOLD)
            },
            BattleUi.wrap().apply { topMargin = activity.dp(6) },
        )
        column.addView(BattleUi.shadowed(BattleUi.label(activity, 22f, Color.WHITE, bold = true, unit.forms.first().name)), BattleUi.wrap())
        val note = if (result.duplicateXp > 0) activity.getString(R.string.hub_gacha_duplicate, result.duplicateXp) else activity.getString(R.string.hub_gacha_new)
        column.addView(BattleUi.shadowed(BattleUi.label(activity, 15f, if (result.duplicateXp > 0) Color.LTGRAY else BattleUi.GOLD, bold = true, note)), BattleUi.wrap())
        root.addView(column, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        pop(picture, 0.2f, 1f, 520)

        root.addView(
            BattleUi.label(activity, 13f, Color.LTGRAY, text = activity.getString(R.string.gacha_show_tap)),
            FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = activity.dp(16) },
        )

        if (high) {
            ObjectAnimator.ofFloat(root, View.TRANSLATION_X, 0f, 18f, -18f, 12f, -12f, 6f, 0f).apply { duration = 500 }.track()
            val glow = View(activity).apply { setBackgroundColor(color) }
            root.addView(glow, 0, FrameLayout.LayoutParams(-1, -1))
            ObjectAnimator.ofFloat(glow, View.ALPHA, 0.8f, 0.15f).apply { duration = 900 }.track()
        }
        if (grade == Grade.ULTRA_SUPER_RARE) {
            ObjectAnimator.ofFloat(picture, View.TRANSLATION_Y, 0f, -activity.dp(8).toFloat()).apply {
                duration = 700
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
            }.track()
        }
        addSkip()
        // 등장하자마자 눌러 넘기지 않도록 잠깐 기다립니다.
        root.postDelayed({ ready = true }, 450)
    }

    /** 여러 번 뽑았을 때만 오른쪽 위에 「건너뛰기」를 붙입니다. */
    private fun addSkip() {
        if (results.size <= 1) return
        val skip = BattleUi.button(activity, activity.getString(R.string.gacha_show_skip), Color.argb(220, 70, 60, 80), 14f) {
            index = results.size
            showSummary()
        }
        root.addView(skip, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { setMargins(0, activity.dp(14), activity.dp(18), 0) })
    }

    private fun showSummary() {
        clear()
        val column = BattleUi.column(activity).apply { gravity = Gravity.CENTER_HORIZONTAL }
        column.addView(BattleUi.label(activity, 20f, BattleUi.GOLD, bold = true, activity.getString(R.string.gacha_show_summary, results.size)), BattleUi.wrap())
        results.chunked(5).forEachIndexed { row, chunk ->
            val line = BattleUi.row(activity, Gravity.CENTER)
            chunk.forEachIndexed { i, result ->
                val tile = BattleUi.column(activity).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(activity.dp(4), activity.dp(4), activity.dp(4), activity.dp(4))
                    background = BattleUi.rounded(activity, BattleUi.PAPER, 8, BattleUi.gradeColor(result.unit.grade), 3)
                    addView(BattleUi.unitImage(activity, result.unit.forms.first().look.image), LinearLayout.LayoutParams(activity.dp(84), activity.dp(64)))
                    addView(BattleUi.label(activity, 11f, BattleUi.gradeColor(result.unit.grade), bold = true, result.unit.grade.label).apply { gravity = Gravity.CENTER }, BattleUi.fillWidth())
                    addView(BattleUi.label(activity, 12f, BattleUi.INK, bold = true, result.unit.forms.first().name).apply { gravity = Gravity.CENTER; maxLines = 1 }, BattleUi.fillWidth())
                    val tag = if (result.duplicateXp > 0) activity.getString(R.string.gacha_show_xp, result.duplicateXp) else activity.getString(R.string.gacha_show_new_tag)
                    addView(BattleUi.label(activity, 11f, if (result.duplicateXp > 0) BattleUi.MUTED else BattleUi.RED, bold = true, tag).apply { gravity = Gravity.CENTER }, BattleUi.fillWidth())
                }
                line.addView(tile, LinearLayout.LayoutParams(activity.dp(110), -2).apply { setMargins(activity.dp(4), 0, activity.dp(4), 0) })
                tile.alpha = 0f
                ObjectAnimator.ofFloat(tile, View.ALPHA, 0f, 1f).apply { startDelay = 60L * (row * 5 + i); duration = 200 }.track()
            }
            column.addView(line, BattleUi.wrap().apply { topMargin = activity.dp(6) })
        }
        column.addView(BattleUi.label(activity, 13f, Color.LTGRAY, text = activity.getString(R.string.gacha_show_tap_close)), BattleUi.wrap().apply { topMargin = activity.dp(10) })
        root.addView(column, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        root.postDelayed({ ready = true }, 400)
    }

    private fun close() {
        clear()
        (root.parent as? FrameLayout)?.removeView(root)
        onClosed()
    }

    private fun image(name: String) = BattleUi.namedImage(activity, name)

    private fun pop(view: View, from: Float, to: Float, millis: Long) {
        val x = ObjectAnimator.ofFloat(view, View.SCALE_X, from, to)
        val y = ObjectAnimator.ofFloat(view, View.SCALE_Y, from, to)
        AnimatorSet().apply {
            playTogether(x, y)
            duration = millis
            interpolator = OvershootInterpolator(2f)
        }.track()
    }

    private fun withAlpha(color: Int, alpha: Int) = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
}
