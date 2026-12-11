package kr.ac.lecture.mobilegame.foundation.graphics.sprite

import kr.ac.lecture.mobilegame.foundation.graphics.Texture

/**
 * Texture에서 그림 하나가 쓰는 영역입니다. UV는 그림 전체를 0..1로 나타낸 좌표입니다.
 */
data class SpriteRegion(
    val texture: Texture,
    val uLeft: Float,
    val vTop: Float,
    val uRight: Float,
    val vBottom: Float,
    val widthPixels: Float = texture.width * (uRight - uLeft),
    val heightPixels: Float = texture.height * (vBottom - vTop),
) {
    /** 영역 안의 0..1 범위만 잘라 낸 새 영역을 돌려줍니다. Texture는 그대로 함께 씁니다. */
    fun crop(left: Float, top: Float, right: Float, bottom: Float): SpriteRegion {
        require(left >= 0f && top >= 0f && right <= 1f && bottom <= 1f && left < right && top < bottom)
        val width = uRight - uLeft
        val height = vBottom - vTop
        return copy(uLeft = uLeft + left * width, uRight = uLeft + right * width, vTop = vTop + top * height, vBottom = vTop + bottom * height, widthPixels = widthPixels * (right - left), heightPixels = heightPixels * (bottom - top))
    }
}
