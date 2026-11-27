package com.Gearworks.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.utils.viewport.Viewport

/** Zooms the actual rendered world; blur and fade stay outside the focused hero. */
class WorldTravelRenderer {
    private var buffer: FrameBuffer? = null
    private var region: TextureRegion? = null
    private var shader: ShaderProgram? = null
    fun prepare(viewport: Viewport) {
        val width = viewport.screenWidth.coerceIn(1, 720)
        val height = (viewport.screenHeight.toFloat() * width / viewport.screenWidth.coerceAtLeast(1)).toInt().coerceAtLeast(1)
        if (buffer?.width == width && buffer?.height == height) return
        buffer?.dispose()
        buffer = FrameBuffer(Pixmap.Format.RGBA8888, width, height, false)
        region = TextureRegion(buffer!!.colorBufferTexture).apply { flip(false, true) }
        if (shader == null) {
            val program = ShaderProgram("""
                attribute vec4 a_position;
                attribute vec4 a_color;
                attribute vec2 a_texCoord0;
                uniform mat4 u_projTrans;
                varying vec4 v_color;
                varying vec2 v_uv;
                void main() { v_color = a_color; v_uv = a_texCoord0; gl_Position = u_projTrans * a_position; }
            """.trimIndent(), """
                #ifdef GL_ES
                precision mediump float;
                #endif
                uniform sampler2D u_texture;
                uniform vec2 u_texel;
                uniform vec2 u_focus;
                uniform float u_strength;
                varying vec4 v_color;
                varying vec2 v_uv;
                void main() {
                    float mask = smoothstep(0.075, 0.24, distance(v_uv, u_focus));
                    vec2 d = u_texel * u_strength * mask * 8.0;
                    vec4 c = texture2D(u_texture, v_uv) * 0.30;
                    c += texture2D(u_texture, v_uv + vec2(d.x, 0.0)) * 0.12;
                    c += texture2D(u_texture, v_uv - vec2(d.x, 0.0)) * 0.12;
                    c += texture2D(u_texture, v_uv + vec2(0.0, d.y)) * 0.12;
                    c += texture2D(u_texture, v_uv - vec2(0.0, d.y)) * 0.12;
                    c += texture2D(u_texture, v_uv + d) * 0.055;
                    c += texture2D(u_texture, v_uv - d) * 0.055;
                    c += texture2D(u_texture, v_uv + vec2(d.x, -d.y)) * 0.055;
                    c += texture2D(u_texture, v_uv + vec2(-d.x, d.y)) * 0.055;
                    c.rgb = mix(c.rgb, vec3(0.08, 0.07, 0.10), u_strength * mask * 0.30);
                    gl_FragColor = c * v_color;
                }
            """.trimIndent())
            check(program.isCompiled) { program.log }
            shader = program
        }
    }
    fun begin(viewport: Viewport) {
        prepare(viewport)
        buffer!!.begin()
        Gdx.gl.glClearColor(0.15f, 0.20f, 0.16f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
    }
    fun finish(viewport: Viewport) { buffer!!.end(); viewport.apply() }
    fun draw(batch: SpriteBatch, progress: Float, focusX: Float, focusY: Float) {
        val program = shader ?: return
        val zoom = ZoneTravelMotion.zoom(progress)
        val x = focusX.coerceIn(0f, 1f)
        val y = focusY.coerceIn(0f, 1f)
        batch.shader = program
        program.setUniformf("u_texel", 1f / buffer!!.width, 1f / buffer!!.height)
        program.setUniformf("u_focus", x, 1f - y)
        program.setUniformf("u_strength", kotlin.math.sin(Math.PI.toFloat() * progress).coerceAtLeast(0f))
        batch.setColor(1f, 1f, 1f, 1f)
        batch.draw(region, x * 1354f * (1f - zoom) + ZoneTravelMotion.shakeX(progress), y * 3014f * (1f - zoom) + ZoneTravelMotion.shakeY(progress), 1354f * zoom, 3014f * zoom)
        batch.shader = null
    }
    fun dispose() { buffer?.dispose(); shader?.dispose() }
}
