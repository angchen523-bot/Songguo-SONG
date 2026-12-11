package com.songguomusic.app.ui.components

import android.os.Build
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

/** Compile once per owner, including failures. */
internal class DemoProgressivePrograms<T : Any>(private val compile: (String) -> T) {
    private var prepared = false
    private var programs: List<T>? = null

    fun get(): List<T>? {
        if (!prepared) {
            programs = runCatching {
                List(MiniPlayerProgressiveMaterial.Levels) { compile(DemoProgressiveEffectCache.source()) }
            }.getOrNull()
            prepared = true
        }
        return programs
    }
}

/** Reference's seven partition-of-unity levels for the mini player. */
internal class DemoProgressiveEffectCache {
    private val programs = DemoProgressivePrograms<Any> { android.graphics.RuntimeShader(it) }
    private var key: List<Any>? = null
    private var cached: RenderEffect? = null
    private var cachedNative: android.graphics.RenderEffect? = null

    /** Reuse the very same prepared graph when this is a prefilter of another optical effect. */
    fun nativeEffect(size: Size, inset: Int, density: Float): android.graphics.RenderEffect? {
        if (effect(size, inset, density) == null) return null
        return cachedNative
    }

    fun effect(size: Size, inset: Int, density: Float): RenderEffect? {
        if (Build.VERSION.SDK_INT < 31 || MiniPlayerProgressiveMaterial.MaxBlurDp <= 0f ||
            MiniPlayerProgressiveMaterial.EdgeBandDp <= 0f) return null
        val next = listOf(size, inset, density)
        if (key == next) return cached
        key = next
        cachedNative = null
        if (Build.VERSION.SDK_INT < 33) {
            // Earlier GPU blur has no AGSL variable mask; use the explicit translucent fallback.
            return null.also { cached = it }
        }
        val native = runCatching {
            val preparedPrograms = programs.get() ?: return@runCatching null
            var combined: android.graphics.RenderEffect? = null
            preparedPrograms.forEachIndexed { level, shaderObject ->
                val shader = shaderObject as android.graphics.RuntimeShader
                shader.setFloatUniform("resolution", size.width, size.height)
                shader.setFloatUniform("origin", inset.toFloat(), inset.toFloat())
                shader.setFloatUniform("level", level.toFloat())
                var filter = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
                if (level > 0) {
                    val sigma = MiniPlayerProgressiveMaterial.levelBlurDp(level) * density
                    filter = android.graphics.RenderEffect.createChainEffect(filter, android.graphics.RenderEffect.createBlurEffect(
                        sigma, sigma, android.graphics.Shader.TileMode.CLAMP))
                }
                combined = if (combined == null) filter else android.graphics.RenderEffect.createBlendModeEffect(
                    checkNotNull(combined), filter, android.graphics.BlendMode.PLUS)
            }
            combined
        }.getOrNull()
        cachedNative = native
        cached = runCatching { native?.asComposeRenderEffect() }.getOrNull()
        if (cached == null) cachedNative = null
        return cached
    }

    internal companion object {
        fun source(): String = MiniPlayerMask

        private val MiniPlayerMask = """
            uniform shader content;
            uniform float2 resolution;
            uniform float2 origin;
            uniform float level;
            half4 main(float2 xy) {
                float localY = xy.y - origin.y;
                float t = clamp(1.0 - (${MiniPlayerProgressiveMaterial.GapDp}
                    + ${MiniPlayerProgressiveMaterial.ReferenceHeightDp}
                    - ${MiniPlayerProgressiveMaterial.ReferenceHeightDp} * localY / max(resolution.y, 0.001))
                    / ${MiniPlayerProgressiveMaterial.EdgeBandDp}, 0.0, 1.0);
                float depth = t*t*(3.0-2.0*t);
                float weight = max(0.0,1.0-abs(depth*6.0-level));
                return content.eval(xy)*half(weight);
            }
        """
    }
}
