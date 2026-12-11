package kr.ac.lecture.mobilegame.game.battle.ui

import android.content.Context
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.audio.GameAudio
import kr.ac.lecture.mobilegame.game.battle.audio.Sfx
import kr.ac.lecture.mobilegame.game.battle.data.BattleRepository
import kr.ac.lecture.mobilegame.game.battle.data.Grade

/** 허브·전투 화면이 함께 쓰는 색과 Android View 부품입니다. 화면 배치는 각 Activity가 정합니다. */
object BattleUi {
    /**
     * 다시 만든 스크롤 화면을 첫 프레임부터 [x]·[y] 위치로 보여 줍니다.
     * post로 옮기면 0 위치가 한 번 그려진 뒤 이동해 깜빡이므로, 배치가 끝나고 그리기 직전에 한 번만 옮깁니다.
     */
    fun scrollBeforeDraw(view: View, x: Int, y: Int) {
        view.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                view.viewTreeObserver.removeOnPreDrawListener(this)
                view.scrollTo(x, y)
                return true
            }
        })
    }

    val INK = Color.rgb(34, 26, 22)
    val PAPER = Color.rgb(244, 234, 214)
    val PAPER_DARK = Color.rgb(222, 205, 176)
    val RED = Color.rgb(176, 48, 40)
    val GOLD = Color.rgb(255, 215, 90)
    val NIGHT = Color.argb(205, 16, 12, 22)
    val DISABLED = Color.argb(170, 90, 84, 96)
    val MUTED = Color.rgb(96, 82, 70)

    fun gradeColor(grade: Grade): Int = when (grade) {
        Grade.COMMON -> Color.rgb(120, 110, 100)
        Grade.EPIC -> Color.rgb(60, 120, 70)
        Grade.RARE -> Color.rgb(50, 95, 170)
        Grade.SUPER_RARE -> Color.rgb(140, 70, 160)
        Grade.ULTRA_SUPER_RARE -> Color.rgb(200, 120, 20)
    }

    fun rounded(context: Context, color: Int, radiusDp: Int = 10, strokeColor: Int? = null, strokeDp: Int = 2): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = context.dp(radiusDp).toFloat()
            setColor(color)
            strokeColor?.let { setStroke(context.dp(strokeDp), it) }
        }

    /** 누름·사용 불가 상태를 미리 만들어 두어, 상태가 바뀔 때마다 배경을 새로 만들지 않습니다. */
    fun buttonBackground(context: Context, color: Int, radiusDp: Int = 10): Drawable = StateListDrawable().apply {
        addState(intArrayOf(-android.R.attr.state_enabled), rounded(context, DISABLED, radiusDp, Color.argb(90, 255, 255, 255)))
        addState(intArrayOf(android.R.attr.state_pressed), rounded(context, darker(color), radiusDp, GOLD))
        addState(intArrayOf(), rounded(context, color, radiusDp, GOLD))
    }

    private fun darker(color: Int) = Color.rgb(Color.red(color) * 3 / 4, Color.green(color) * 3 / 4, Color.blue(color) * 3 / 4)

    fun label(context: Context, sizeSp: Float, color: Int = INK, bold: Boolean = false, text: CharSequence? = null) = TextView(context).apply {
        textSize = sizeSp
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        text?.let { this.text = it }
    }

    /** 밤하늘 전장 위에 올리는 글자는 그림자를 넣어 읽기 쉽게 합니다. */
    fun shadowed(view: TextView) = view.apply { setShadowLayer(context.dp(2).toFloat(), 0f, context.dp(1).toFloat(), Color.BLACK) }

    fun button(context: Context, text: CharSequence, color: Int = RED, sizeSp: Float = 15f, onClick: () -> Unit) = TextView(context).apply {
        this.text = text
        textSize = sizeSp
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setTypeface(typeface, Typeface.BOLD)
        setPadding(context.dp(14), context.dp(8), context.dp(14), context.dp(8))
        background = buttonBackground(context, color)
        isClickable = true
        isFocusable = true
        setOnClickListener {
            GameAudio.play(Sfx.TAP)
            onClick()
        }
    }

    /** units.json 의 image 이름으로 그림을 보여 줍니다. locked면 실루엣으로 가립니다. */
    fun unitImage(context: Context, image: String, locked: Boolean = false) = ImageView(context).apply {
        scaleType = ImageView.ScaleType.FIT_CENTER
        setImageResource(BattleRepository.imageId(context, image))
        if (locked) colorFilter = SILHOUETTE
    }

    private val SILHOUETTE = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(0f, 0f, 0f, 0f, 40f, 0f, 0f, 0f, 0f, 30f, 0f, 0f, 0f, 0f, 30f, 0f, 0f, 0f, 1f, 0f)))

    fun row(context: Context, gravity: Int = Gravity.CENTER_VERTICAL) = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        this.gravity = gravity
        // 기본값(글자 기준선 맞춤)이면 줄 수가 다른 칸이 아래로 밀리고 잘립니다.
        isBaselineAligned = false
    }

    fun column(context: Context) = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    fun wrap() = LinearLayout.LayoutParams(-2, -2)
    fun fillWidth() = LinearLayout.LayoutParams(-1, -2)
    fun weighted(weight: Float = 1f) = LinearLayout.LayoutParams(0, -2, weight)

    fun LinearLayout.LayoutParams.margins(context: Context, left: Int = 0, top: Int = 0, right: Int = 0, bottom: Int = 0) =
        apply { setMargins(context.dp(left), context.dp(top), context.dp(right), context.dp(bottom)) }

    /** 재화 아이콘 + 글자 한 줄. 글자는 [label]을 그대로 써서 나중에 내용만 바꿉니다. */
    fun withIcon(label: TextView, iconRes: Int, iconDp: Int): LinearLayout {
        val context = label.context
        return row(context).apply {
            addView(ImageView(context).apply { setImageResource(iconRes) }, LinearLayout.LayoutParams(context.dp(iconDp), context.dp(iconDp)))
            addView(label, wrap().margins(context, left = 4))
        }
    }

    /** 허브 탭의 종이 카드 한 장. 한지 배경이 살짝 비치도록 약간 투명합니다. */
    fun card(context: Context) = column(context).apply {
        setPadding(context.dp(12), context.dp(10), context.dp(12), context.dp(10))
        background = rounded(context, Color.argb(232, 244, 234, 214), 10, Color.argb(200, 150, 120, 90))
    }

    /** 아이콘용으로 잘라 둔 face_<image> 그림 */
    fun faceImage(context: Context, image: String) = namedImage(context, "face_$image")

    /** 레벨 막대: max칸 중 level칸을 금색으로 채웁니다. */
    fun levelBar(context: Context, level: Int, max: Int): LinearLayout = row(context).apply {
        background = rounded(context, Color.argb(120, 60, 40, 30), 4)
        setPadding(context.dp(2), context.dp(2), context.dp(2), context.dp(2))
        repeat(max) { i ->
            addView(android.view.View(context).apply {
                background = rounded(context, if (i < level) GOLD else Color.argb(90, 255, 255, 255), 2)
            }, LinearLayout.LayoutParams(0, context.dp(7), 1f).apply { setMargins(context.dp(1), 0, context.dp(1), 0) })
        }
    }

    /** 이름(res/drawable-nodpi 파일 이름)으로 그림 칸을 만듭니다. */
    fun namedImage(context: Context, name: String) = ImageView(context).apply {
        setImageResource(BattleRepository.drawableId(context, name))
        scaleType = ImageView.ScaleType.FIT_CENTER
    }

    /** 이름으로 찾은 그림을 버튼 글자 왼쪽에 붙입니다. */
    fun addIcon(view: TextView, name: String, sizeDp: Int) {
        val context = view.context
        val icon = checkNotNull(context.getDrawable(BattleRepository.drawableId(context, name)))
        icon.setBounds(0, 0, context.dp(sizeDp), context.dp(sizeDp))
        view.setCompoundDrawablesRelative(icon, null, null, null)
        view.compoundDrawablePadding = context.dp(6)
    }
}
