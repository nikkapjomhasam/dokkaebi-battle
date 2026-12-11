package kr.ac.lecture.mobilegame.game.battle.ui

import kr.ac.lecture.mobilegame.ScreenSetup
import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.audio.GameAudio
import kr.ac.lecture.mobilegame.game.battle.audio.Music
import kr.ac.lecture.mobilegame.game.battle.audio.Sfx
import kr.ac.lecture.mobilegame.game.battle.ui.hub.HubActivity

/**
 * 앱을 켜면 처음 나오는 「도깨비 대전」 메인 화면입니다.
 * 밤 마을 배경(title_scene) 양옆에 꼬마 도깨비와 저승사자를 세우고, 가운데에 붓글씨 로고(title_logo)를 둡니다.
 * 화면 아무 곳이나 누르면 홈(HubActivity)으로 갑니다.
 */
class TitleActivity : Activity() {
    private val animators = mutableListOf<Animator>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GameAudio.init(this)
        setContentView(buildContentView())
        ScreenSetup.hideSystemBars(this)
    }

    private fun buildContentView(): View {
        val root = FrameLayout(this).apply { clipChildren = true }
        root.addView(image("title_scene").apply { scaleType = ImageView.ScaleType.CENTER_CROP }, FrameLayout.LayoutParams(-1, -1))
        addCast(root)

        val title = image("title_logo").apply { adjustViewBounds = true }
        root.addView(title, FrameLayout.LayoutParams(dp(440), -2, Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(20) })
        val subtitle = BattleUi.label(this, 17f, BattleUi.GOLD, bold = true, getString(R.string.title_subtitle)).apply {
            setShadowLayer(dp(4).toFloat(), 0f, dp(1).toFloat(), Color.BLACK)
        }
        root.addView(subtitle, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(168) })

        // 화면 아무 곳이나 누르면 시작합니다. 안내 글자는 깜빡입니다.
        val start = BattleUi.label(this, 20f, Color.WHITE, bold = true, getString(R.string.title_tap)).apply {
            setShadowLayer(dp(4).toFloat(), 0f, dp(1).toFloat(), Color.BLACK)
        }
        root.addView(start, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM).apply { bottomMargin = dp(40) })
        root.setOnClickListener {
            GameAudio.play(Sfx.TAP)
            startActivity(Intent(this, HubActivity::class.java))
        }

        // 처음 한 번: 로고가 위에서 떨어지며 커지고, 부제·안내 글자가 차례로 나타납니다. 그 뒤 로고는 천천히 떠다닙니다.
        title.alpha = 0f
        subtitle.alpha = 0f
        start.alpha = 0f
        animators += AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(title, View.ALPHA, 0f, 1f).setDuration(350),
                ObjectAnimator.ofFloat(title, View.TRANSLATION_Y, -dp(60).toFloat(), 0f).setDuration(650),
                ObjectAnimator.ofFloat(title, View.SCALE_X, 0.6f, 1f).setDuration(650),
                ObjectAnimator.ofFloat(title, View.SCALE_Y, 0.6f, 1f).setDuration(650),
            )
            interpolator = OvershootInterpolator(1.6f)
        }
        animators += ObjectAnimator.ofFloat(subtitle, View.ALPHA, 0f, 1f).apply { startDelay = 500; duration = 400 }
        animators += ObjectAnimator.ofFloat(start, View.ALPHA, 0f, 1f).apply { startDelay = 750; duration = 400 }
        animators += loop(ObjectAnimator.ofFloat(title, View.ROTATION, -1.2f, 1.2f), 2400).apply { startDelay = 700 }
        animators += loop(ObjectAnimator.ofFloat(start, View.ALPHA, 1f, 0.55f), 800).apply { startDelay = 1200 }
        ScreenSetup.applyInsets(root)
        return root
    }

    /**
     * 메인 화면에 세우는 유닛 그림. 왼쪽 꼬마 도깨비와 오른쪽 저승사자가 서로 마주 봅니다.
     * x는 화면 폭 비율, 키는 dp입니다. 유닛마다 박자를 달리해 통통 뛰게 합니다.
     */
    private fun addCast(root: FrameLayout) {
        val width = resources.displayMetrics.widthPixels
        CAST.forEachIndexed { i, (name, x, heightDp) ->
            val view = image(name)
            view.adjustViewBounds = true
            root.addView(view, FrameLayout.LayoutParams(-2, dp(heightDp), Gravity.BOTTOM or Gravity.START).apply {
                leftMargin = (width * x).toInt()
                bottomMargin = dp(8)
            })
            // 폭은 그림 비율로 정해지므로, 그려진 뒤 가운데가 x에 오도록 옮깁니다.
            view.post { view.translationX = -view.width / 2f }
            animators += loop(ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, 0f, -dp(5 + i % 3 * 2).toFloat()), 420L + i * 70L)
        }
    }

    private fun image(name: String) = BattleUi.namedImage(this, name)

    private fun loop(animator: ObjectAnimator, millis: Long) = animator.apply {
        duration = millis
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        interpolator = AccelerateDecelerateInterpolator()
    }

    override fun onResume() {
        super.onResume()
        animators.forEach { if (it.isPaused) it.resume() else if (!it.isStarted) it.start() }
        GameAudio.music(Music.HOME)
    }

    override fun onPause() {
        animators.forEach { it.pause() }
        GameAudio.pauseMusic()
        super.onPause()
    }

    override fun onDestroy() {
        animators.forEach { it.cancel() }
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) ScreenSetup.hideSystemBars(this)
    }

    companion object {
        /** (그림 이름, 화면 폭 비율 위치, 키 dp). 뒤에 적힌 것이 앞에 그려집니다. */
        private val CAST = listOf(
            Triple("unit_kkoma_1", 0.16f, 150),
            Triple("unit_reaper", 0.84f, 150),
        )
    }
}
