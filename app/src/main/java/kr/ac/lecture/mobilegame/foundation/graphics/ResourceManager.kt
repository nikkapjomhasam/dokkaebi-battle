package kr.ac.lecture.mobilegame.foundation.graphics

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLUtils

/**
 * 그림 크기와 GPU에 등록된 번호(handle)입니다.
 * GL 컨텍스트가 다시 생기면 ResourceManager가 번호만 바꿔 기존 참조를 유지합니다.
 */
class Texture(handle: Int, val width: Int, val height: Int) {
    var handle: Int = handle
        internal set
}

/** 그림을 읽어 GPU에 올리고 캐시합니다. GL 스레드에서 사용합니다. */
class ResourceManager(private val context: Context, private val nearestFiltering: Boolean = false) {
    private val textures = mutableMapOf<Int, Texture>()

    fun texture(resourceId: Int): Texture = textures.getOrPut(resourceId) { upload(resourceId) }

    /** GL 컨텍스트가 새로 생겼을 때 캐시한 그림을 모두 다시 올립니다. */
    fun reloadTextures() {
        for ((id, texture) in textures) {
            val next = upload(id)
            check(next.width == texture.width && next.height == texture.height)
            texture.handle = next.handle
        }
    }

    private fun upload(resourceId: Int): Texture {
        // 기기 밀도에 따라 그림 크기가 달라지지 않게 자동 확대를 끕니다.
        val bitmap = requireNotNull(BitmapFactory.decodeResource(context.resources, resourceId, BitmapFactory.Options().apply { inScaled = false }))
        val handles = IntArray(1)
        try {
            GLES30.glGenTextures(1, handles, 0)
            check(handles[0] != 0) { "Cannot allocate texture: $resourceId" }
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, handles[0])
            val filter = if (nearestFiltering) GLES30.GL_NEAREST else GLES30.GL_LINEAR
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, filter)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, filter)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
            return Texture(handles[0], bitmap.width, bitmap.height)
        } catch (error: RuntimeException) {
            if (handles[0] != 0) GLES30.glDeleteTextures(1, handles, 0)
            throw error
        } finally {
            bitmap.recycle()
        }
    }
}
