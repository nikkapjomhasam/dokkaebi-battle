package kr.ac.lecture.mobilegame.game.battle.ui

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import android.widget.ImageView

/**
 * 가운데 창 뒤에 까는 흐린 배경. 창을 띄우는 순간의 전장(surface)을 작게 복사하고 그 위에 위아래 막대(onTop)를 겹쳐
 * 흐리게 만든 뒤 화면 전체에 늘려 보여 줍니다. 복사에 실패하면 배경 없이 터치만 막습니다.
 */
class BattleBackdrop(activity: Activity, private val surface: SurfaceView, private val onTop: View) {
    val view = ImageView(activity).apply {
        scaleType = ImageView.ScaleType.FIT_XY
        visibility = View.GONE
        // 뒤 전장과 버튼이 눌리지 않게 터치를 받아 둡니다.
        isClickable = true
    }
    private val handler = Handler(Looper.getMainLooper())
    /** 복사가 끝나기 전에 창이 닫히면 늦게 온 결과를 버리기 위한 번호 */
    private var request = 0

    /** 화면을 복사해 흐린 배경을 깐 다음 onReady를 부릅니다. */
    fun show(onReady: () -> Unit) {
        val token = ++request
        val width = (surface.width / SCALE).coerceAtLeast(1)
        val height = (surface.height / SCALE).coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val done = { ok: Boolean ->
            if (token == request) {
                if (ok) {
                    drawOnTop(bitmap)
                    view.setImageBitmap(blur(bitmap))
                } else {
                    view.setImageDrawable(null)
                }
                view.visibility = View.VISIBLE
                onReady()
            }
        }
        try {
            PixelCopy.request(surface, bitmap, { done(it == PixelCopy.SUCCESS) }, handler)
        } catch (_: IllegalArgumentException) {
            done(false)
        }
    }

    /** 전장 복사본 위에 막대 화면을 같은 비율로 줄여 그립니다. */
    private fun drawOnTop(bitmap: Bitmap) {
        val canvas = Canvas(bitmap)
        canvas.scale(bitmap.width.toFloat() / surface.width, bitmap.height.toFloat() / surface.height)
        canvas.translate((onTop.left - surface.left).toFloat(), (onTop.top - surface.top).toFloat())
        try {
            onTop.draw(canvas)
        } catch (_: IllegalArgumentException) {
            // 하드웨어 전용 그림이 섞여 있으면 막대 없이 전장만 씁니다.
        }
    }

    fun hide() {
        request++
        view.visibility = View.GONE
        view.setImageDrawable(null)
    }

    companion object {
        /** 가로·세로로 상자 흐리기를 여러 번 합니다. */
        private fun blur(source: Bitmap): Bitmap {
            val w = source.width
            val h = source.height
            val pixels = IntArray(w * h)
            source.getPixels(pixels, 0, w, 0, 0, w, h)
            val buffer = IntArray(w * h)
            repeat(PASSES) {
                boxBlur(pixels, buffer, w, h, horizontal = true)
                boxBlur(buffer, pixels, w, h, horizontal = false)
            }
            source.setPixels(pixels, 0, w, 0, 0, w, h)
            return source
        }

        private fun boxBlur(src: IntArray, dst: IntArray, w: Int, h: Int, horizontal: Boolean) {
            val lines = if (horizontal) h else w
            val length = if (horizontal) w else h
            for (line in 0 until lines) {
                var r = 0
                var g = 0
                var b = 0
                fun at(i: Int): Int {
                    val p = i.coerceIn(0, length - 1)
                    return if (horizontal) src[line * w + p] else src[p * w + line]
                }
                for (i in -RADIUS..RADIUS) {
                    val c = at(i)
                    r += Color.red(c); g += Color.green(c); b += Color.blue(c)
                }
                val size = RADIUS * 2 + 1
                for (i in 0 until length) {
                    val index = if (horizontal) line * w + i else i * w + line
                    dst[index] = Color.rgb(r / size, g / size, b / size)
                    val out = at(i - RADIUS)
                    val add = at(i + RADIUS + 1)
                    r += Color.red(add) - Color.red(out)
                    g += Color.green(add) - Color.green(out)
                    b += Color.blue(add) - Color.blue(out)
                }
            }
        }

        /** 화면(view)을 작게 그려 흐리게 만든 그림. 그릴 수 없으면 null */
        fun blurred(view: View): Bitmap? {
            if (view.width <= 0 || view.height <= 0) return null
            val bitmap = Bitmap.createBitmap((view.width / SCALE).coerceAtLeast(1), (view.height / SCALE).coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.scale(bitmap.width.toFloat() / view.width, bitmap.height.toFloat() / view.height)
            return try {
                view.draw(canvas)
                blur(bitmap)
            } catch (_: IllegalArgumentException) {
                null
            }
        }

        private const val SCALE = 6
        private const val RADIUS = 3
        private const val PASSES = 2
    }
}
