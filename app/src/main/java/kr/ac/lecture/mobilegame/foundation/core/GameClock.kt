package kr.ac.lecture.mobilegame.foundation.core

/** 프레임 사이 시간을 초 단위로 계산합니다. 오래 멈췄다 돌아와도 한 번에 크게 움직이지 않게 최댓값을 둡니다. */
class GameClock(private val maximumDeltaSeconds: Float = 0.05f) {
    init {
        require(maximumDeltaSeconds.isFinite() && maximumDeltaSeconds > 0f)
    }

    private var previousNanos = 0L

    fun reset() {
        previousNanos = 0L
    }

    fun tick(nowNanos: Long = System.nanoTime()): Float {
        if (previousNanos == 0L) {
            previousNanos = nowNanos
            return 0f
        }
        val delta = (nowNanos - previousNanos) / 1_000_000_000f
        previousNanos = nowNanos
        return delta.coerceIn(0f, maximumDeltaSeconds)
    }
}
