package com.steamtracker.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Liquid glass, ported from Agricompte's native module (GlassRenderer.kt): a thick glass plate with
 * rounded edges. Near the edge the surface slopes, so light bends (Snell's law, index [ior]) and the
 * page behind is read a little further inside. Then a slight colour split on the edge, vibrance
 * (saturation, brightness) and a thin light rim that follows [lightAngle].
 *
 * Android 13+ only (RuntimeShader). Callers keep their frosted blur for older versions.
 */
data class GlassLook(
    val refraction: Dp,
    val bezel: Dp,
    val blur: Dp,
    val specular: Float,
    val zoom: Float,
    val ior: Float,
    val chroma: Float,
    val saturation: Float,
    val brightness: Float,
    val sharpness: Float,
    /** Light direction in degrees: 0 = from the top, negative = towards the left. */
    val lightAngle: Float,
) {
    companion object {
        /** Lahcen's dark-mode glass (same as NavTune.DarkDefault, 29/11/2026). */
        val Dark = GlassLook(
            refraction = 50.dp, bezel = 40.dp, blur = 1.dp, specular = 0.2f, zoom = 1f,
            ior = 3f, chroma = 0.1f, saturation = 1.4f, brightness = 0f, sharpness = 12f, lightAngle = -180f,
        )

        /** Lahcen's light-mode values from Agricompte (22/11/2026). */
        val Light = GlassLook(
            refraction = 30.dp, bezel = 16.dp, blur = 2.dp, specular = 0.5f, zoom = 1f,
            ior = 1.5f, chroma = 0.4f, saturation = 1.35f, brightness = 0.04f, sharpness = 4f, lightAngle = -35f,
        )
    }
}

val liquidGlassSupported: Boolean get() = Build.VERSION.SDK_INT >= 33

/**
 * The page the glass bends. The content is recorded once per frame into [layer]; glass surfaces draw
 * that same layer through their lens, so they follow scrolling without being redrawn themselves.
 */
@Stable
class GlassBackdrop(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
}

val LocalGlassBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }

@Composable
fun rememberGlassBackdrop(): GlassBackdrop? {
    val layer = rememberGraphicsLayer()
    return remember(layer) { if (liquidGlassSupported) GlassBackdrop(layer) else null }
}

/** Records this content as the backdrop for liquid glass drawn elsewhere (a sibling, never a child). */
fun Modifier.glassBackdropSource(backdrop: GlassBackdrop?): Modifier =
    if (backdrop == null) this else this
        .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
        .drawWithContent {
            backdrop.layer.record { this@drawWithContent.drawContent() }
            drawLayer(backdrop.layer)
        }

/**
 * Draws [backdrop] behind this element through the liquid glass lens, clipped to a rounded rect of
 * [cornerRadius]. Does nothing (draws only the content) when the backdrop is missing or on Android 12.
 */
@Composable
fun Modifier.liquidGlass(backdrop: GlassBackdrop?, cornerRadius: Dp, look: GlassLook): Modifier {
    if (backdrop == null || !liquidGlassSupported) return this
    val lens = rememberGraphicsLayer()
    val shader = remember { GlassShader.create() } ?: return this
    val density = LocalDensity.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    // The clip path is rebuilt only when the size or corner changes (not on every frame).
    val clip = remember { Path() }
    val clipKey = remember { FloatArray(3) }
    return this
        .onGloballyPositioned { origin = it.positionInRoot() }
        .drawWithContent {
            val w = size.width
            val h = size.height
            if (w > 0f && h > 0f) {
                val radius = with(density) { cornerRadius.toPx() }
                shader.configure(w, h, radius, look, density.density)
                lens.renderEffect = shader.effect(with(density) { look.blur.toPx() }).asComposeRenderEffect()
                val shift = backdrop.origin - origin
                lens.record { translate(shift.x, shift.y) { drawLayer(backdrop.layer) } }
                if (clipKey[0] != w || clipKey[1] != h || clipKey[2] != radius) {
                    clip.reset()
                    clip.addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, CornerRadius(radius, radius)))
                    clipKey[0] = w; clipKey[1] = h; clipKey[2] = radius
                }
                clipPath(clip) { drawLayer(lens) }
            }
            drawContent()
        }
}

@RequiresApi(33)
private class GlassShaderImpl(private val shader: RuntimeShader) : GlassShader {
    override fun configure(w: Float, h: Float, radius: Float, look: GlassLook, density: Float) {
        val a = Math.toRadians(look.lightAngle.toDouble())
        shader.setFloatUniform("size", w, h)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("bezel", look.bezel.value * density)
        shader.setFloatUniform("refraction", look.refraction.value * density)
        shader.setFloatUniform("ior", look.ior)
        shader.setFloatUniform("chroma", look.chroma)
        shader.setFloatUniform("zoom", look.zoom)
        shader.setFloatUniform("saturation", look.saturation)
        shader.setFloatUniform("brightness", look.brightness)
        shader.setFloatUniform("specular", look.specular)
        shader.setFloatUniform("sharpness", look.sharpness)
        shader.setFloatUniform("light", sin(a).toFloat(), -cos(a).toFloat())
    }

    override fun effect(blurPx: Float): RenderEffect {
        val lens = RenderEffect.createRuntimeShaderEffect(shader, "content")
        // Blur first, then the lens.
        return if (blurPx > 0.5f) RenderEffect.createChainEffect(lens, RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)) else lens
    }
}

private interface GlassShader {
    fun configure(w: Float, h: Float, radius: Float, look: GlassLook, density: Float)
    fun effect(blurPx: Float): RenderEffect

    companion object {
        fun create(): GlassShader? =
            if (Build.VERSION.SDK_INT >= 33) runCatching { GlassShaderImpl(RuntimeShader(SKSL)) }.getOrNull() else null
    }
}

private const val SKSL = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float bezel;
uniform float refraction;
uniform float ior;
uniform float chroma;
uniform float zoom;
uniform float saturation;
uniform float brightness;
uniform float specular;
uniform float sharpness;
uniform float2 light;

float sdRound(float2 p, float2 b, float r) {
  float2 q = abs(p) - b + float2(r, r);
  return length(max(q, float2(0.0, 0.0))) + min(max(q.x, q.y), 0.0) - r;
}

float bend(float u) {
  float n = max(ior, 1.01);
  float s = 1.0 - clamp(u, 0.0, 1.0);
  float s4 = s * s * s * s;
  float slope = (s * s * s) / pow(max(1.0 - s4, 0.0001), 0.75);
  float theta = atan(slope);
  float refr = asin(clamp(sin(theta) / n, -1.0, 1.0));
  float maxBend = tan(1.5707 - asin(1.0 / n));
  return clamp(tan(theta - refr) / max(maxBend, 0.0001), 0.0, 1.0);
}

half4 main(float2 coord) {
  float2 c = size * 0.5;
  float2 p = coord - c;
  float r = min(radius, min(c.x, c.y));
  float d = sdRound(p, c, r);
  float2 g = float2(
    sdRound(p + float2(1.0, 0.0), c, r) - sdRound(p - float2(1.0, 0.0), c, r),
    sdRound(p + float2(0.0, 1.0), c, r) - sdRound(p - float2(0.0, 1.0), c, r));
  float2 n = g / max(length(g), 0.0001);
  float u = -d / max(bezel, 0.0001);

  float disp = refraction * bend(u);
  float2 src = c + p / max(zoom, 0.0001) - n * disp;

  float ca = chroma * disp * 0.35;
  half4 base = content.eval(src);
  half4 cr = content.eval(src - n * ca);
  half4 cb = content.eval(src + n * ca);
  half3 col = half3(cr.r, base.g, cb.b);

  half lum = dot(col, half3(0.2126, 0.7152, 0.0722));
  col = mix(half3(lum, lum, lum), col, half(saturation));
  col = col + half3(half(brightness), half(brightness), half(brightness));

  float edge = pow(1.0 - clamp(u, 0.0, 1.0), max(sharpness, 0.5));
  float facing = dot(n, light);
  float hi = specular * edge * (max(facing, 0.0) + 0.35 * max(-facing, 0.0));
  col = col + half3(half(hi), half(hi), half(hi));

  return half4(clamp(col, half3(0.0, 0.0, 0.0), half3(1.0, 1.0, 1.0)), base.a);
}
"""
