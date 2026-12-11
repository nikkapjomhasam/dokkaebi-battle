package kr.ac.lecture.mobilegame.foundation.scene

import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D

/** 한 게임 화면의 계산과 그리기입니다. */
interface Scene {
    fun onEnter() = Unit
    fun resize(width: Int, height: Int) = Unit
    fun update(deltaTime: Float)
    fun draw(renderer: Renderer2D)
}

/** Scene을 갱신하고 그립니다. */
class SceneManager(initialScene: Scene) {
    private val current: Scene = initialScene.also { it.onEnter() }

    fun update(deltaTime: Float) = current.update(deltaTime)
    fun resize(width: Int, height: Int) {
        current.resize(width, height)
    }

    fun draw(renderer: Renderer2D) = current.draw(renderer)
}
