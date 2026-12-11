package kr.ac.lecture.mobilegame.foundation.core

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import kr.ac.lecture.mobilegame.foundation.graphics.ResourceManager
import kr.ac.lecture.mobilegame.foundation.scene.Scene

/** Scene의 계산·그리기를 Android 화면(GLSurfaceView)에 연결합니다. */
@SuppressLint("ViewConstructor")
open class SceneSurfaceView(
    context: Context,
    contentAspectRatio: Float? = null,
    nearestFiltering: Boolean = true,
    createScene: (ResourceManager) -> Scene,
) : GLSurfaceView(context) {
    private val driver = GameRenderer(context, contentAspectRatio, nearestFiltering, createScene)

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(driver)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    open fun onHostResume() {
        driver.resume(); super.onResume()
    }

    open fun onHostPause() {
        driver.pause(); super.onPause()
    }

    fun runOnGameThread(action: () -> Unit) = queueEvent { action() }
}
