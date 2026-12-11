package kr.ac.lecture.mobilegame.foundation.graphics

import android.opengl.GLES30
import kr.ac.lecture.mobilegame.foundation.core.Vec2
import kr.ac.lecture.mobilegame.foundation.graphics.sprite.SpriteRegion
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** 빨강·초록·파랑·불투명도(0..1)입니다. */
data class Color(val red: Float, val green: Float, val blue: Float, val alpha: Float = 1f) {
    companion object {
        val WHITE = Color(1f, 1f, 1f)
    }
}

/** 사각형과 그림을 OpenGL ES 3.0으로 그립니다. */
class Renderer2D {
    private val viewport = Viewport2D()
    fun setViewport(width: Int, height: Int) {
        viewport.resize(width, height)
    }

    private var program = 0
    private var colorLocation = -1
    private var useTextureLocation = -1
    private var textureLocation = -1

    // 사각형의 정점 6개 × (위치 2 + UV 2)
    private val vertices = ByteBuffer.allocateDirect(6 * 4 * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val vertexShader = """
        #version 300 es
        layout(location = 0) in vec2 aPosition;
        layout(location = 1) in vec2 aUv;
        out vec2 vUv;
        void main() {
            gl_Position = vec4(aPosition, 0.0, 1.0);
            vUv = aUv;
        }
    """.trimIndent()
    private val fragmentShader = """
        #version 300 es
        precision mediump float;
        in vec2 vUv;
        uniform vec4 uColor;
        uniform bool uUseTexture;
        uniform sampler2D uTexture;
        out vec4 fragColor;
        void main() {
            fragColor = uUseTexture ? texture(uTexture, vUv) * uColor : uColor;
        }
    """.trimIndent()

    fun create() {
        val vertex = compile(GLES30.GL_VERTEX_SHADER, vertexShader)
        val fragment = compile(GLES30.GL_FRAGMENT_SHADER, fragmentShader)
        program = GLES30.glCreateProgram().also {
            GLES30.glAttachShader(it, vertex)
            GLES30.glAttachShader(it, fragment)
            GLES30.glLinkProgram(it)
        }
        val status = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
        check(status[0] == GLES30.GL_TRUE) { "Program link failed: ${GLES30.glGetProgramInfoLog(program)}" }
        GLES30.glDeleteShader(vertex)
        GLES30.glDeleteShader(fragment)
        colorLocation = GLES30.glGetUniformLocation(program, "uColor")
        useTextureLocation = GLES30.glGetUniformLocation(program, "uUseTexture")
        textureLocation = GLES30.glGetUniformLocation(program, "uTexture")
        GLES30.glEnable(GLES30.GL_BLEND)
        // Android Bitmap은 색에 알파가 이미 곱해져 있어 GL_ONE으로 섞습니다.
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    }

    fun beginFrame() {
        GLES30.glClearColor(0.025f, 0.035f, 0.08f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
    }

    fun drawRect(center: Vec2, size: Vec2, color: Color, rotation: Float = 0f) {
        drawQuad(center, size, 0f, 0f, 1f, 1f, color, textureHandle = 0, rotation = rotation)
    }

    fun drawSprite(
        sprite: SpriteRegion,
        center: Vec2,
        size: Vec2,
        tint: Color = Color.WHITE,
        rotation: Float = 0f,
        flipX: Boolean = false,
        additive: Boolean = false,
    ) {
        drawQuad(center, size, if (flipX) sprite.uRight else sprite.uLeft, sprite.vTop, if (flipX) sprite.uLeft else sprite.uRight, sprite.vBottom, tint, sprite.texture.handle, rotation, additive)
    }

    private fun drawQuad(
        center: Vec2,
        size: Vec2,
        uLeft: Float,
        vTop: Float,
        uRight: Float,
        vBottom: Float,
        color: Color,
        textureHandle: Int,
        rotation: Float,
        additive: Boolean = false,
    ) {
        val left = center.x - size.x / 2f
        val right = center.x + size.x / 2f
        val top = center.y + size.y / 2f
        val bottom = center.y - size.y / 2f
        vertices.position(0)
        putVertex(left, bottom, uLeft, vBottom, center, rotation)
        putVertex(right, bottom, uRight, vBottom, center, rotation)
        putVertex(right, top, uRight, vTop, center, rotation)
        putVertex(left, bottom, uLeft, vBottom, center, rotation)
        putVertex(right, top, uRight, vTop, center, rotation)
        putVertex(left, top, uLeft, vTop, center, rotation)

        GLES30.glUseProgram(program)
        // 색에 알파를 곱해 Bitmap과 같은 방식으로 맞춥니다. additive면 알파를 0으로 보내 뒤 색 위에 빛처럼 더합니다.
        GLES30.glUniform4f(colorLocation, color.red * color.alpha, color.green * color.alpha, color.blue * color.alpha, if (additive) 0f else color.alpha)
        val useTexture = textureHandle != 0
        GLES30.glUniform1i(useTextureLocation, if (useTexture) 1 else 0)
        if (useTexture) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureHandle)
            GLES30.glUniform1i(textureLocation, 0)
        }

        bindAttribute(vertices, index = 0, offsetFloats = 0)
        bindAttribute(vertices, index = 1, offsetFloats = 2)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
    }

    private fun putVertex(x: Float, y: Float, u: Float, v: Float, center: Vec2, rotation: Float) {
        if (rotation == 0f) {
            vertices.put(x).put(y)
        } else {
            val offset = viewport.rotateOffset(x - center.x, y - center.y, rotation)
            vertices.put(center.x + offset.x).put(center.y + offset.y)
        }
        vertices.put(u).put(v)
    }

    private fun bindAttribute(buffer: FloatBuffer, index: Int, offsetFloats: Int) {
        buffer.position(offsetFloats)
        GLES30.glEnableVertexAttribArray(index)
        GLES30.glVertexAttribPointer(index, 2, GLES30.GL_FLOAT, false, 4 * Float.SIZE_BYTES, buffer)
    }

    private fun compile(type: Int, source: String): Int = GLES30.glCreateShader(type).also { shader ->
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        check(status[0] == GLES30.GL_TRUE) { "Shader compile failed: ${GLES30.glGetShaderInfoLog(shader)}" }
    }
}

/** 화면 비율에 맞춰 회전을 계산합니다. 양의 각도는 화면에서 반시계 방향입니다. */
class Viewport2D {
    private var width = 1
    private var height = 1
    fun resize(width: Int, height: Int) {
        require(width > 0 && height > 0)
        this.width = width
        this.height = height
    }

    fun rotateOffset(x: Float, y: Float, degrees: Float): Vec2 {
        val radians = Math.toRadians(degrees.toDouble())
        val cos = kotlin.math.cos(radians).toFloat()
        val sin = kotlin.math.sin(radians).toFloat()
        return Vec2(x * cos - y * height / width * sin, x * width / height * sin + y * cos)
    }
}
