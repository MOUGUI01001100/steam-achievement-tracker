package com.steamtracker.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.Locale

/**
 * Settings of the glass tab bar, editable in Settings › Navigation bar (as in Agricompte).
 * Lengths are in dp. Dark and light mode keep separate values.
 */
data class NavTune(
    // Liquid glass (Android 13+)
    val refraction: Float,
    val bezel: Float,
    val ior: Float,
    val chroma: Float,
    val saturation: Float,
    val brightness: Float,
    val specular: Float,
    val sharpness: Float,
    val lightAngle: Float,
    val glassBlur: Float,
    val restZoom: Float,
    // Bar
    val tint: Float,
    val sheen: Float,
    val rim: Float,
    val shadow: Float,
    val width: Float,
    val height: Float,
    val bottom: Float,
    val icon: Float,
    val label: Float,
    // Pill
    val pill: Float,
    val lens: Float,
    val magnify: Float,
    val slide: Float,
    // Top blur (iOS 26 scroll edge), shown once the page has scrolled
    val topHeight: Float = 74f,
    val topLevels: Float = 6f,
    val topBlur: Float = 18f,
    val topReach: Float = 0.4f,
    val tintTop: Float = 0.72f,
    val tintMid: Float = 0.6f,
    val tintEnd: Float = 0.78f,
    val showAt: Float = 28f,
    // Next up card (C1: glass panel + ring)
    val cardHeight: Float = 236f,
    val cardRadius: Float = 30f,
    val panelRadius: Float = 24f,
    val panelTint: Float = 0.42f,
    val panelRefraction: Float = 20f,
    val panelBezel: Float = 16f,
    val panelBlur: Float = 10f,
    val ringSize: Float = 58f,
    val ringStroke: Float = 5f,
    val titleSize: Float = 20f,
    val showTag: Float = 1f,
    // Buttons: round glass buttons, pill buttons, pop-up menus
    val roundSize: Float = 44f,
    val roundIcon: Float = 22f,
    val roundFill: Float = 0.11f,
    val roundBorder: Float = 0.1f,
    val roundShadow: Float = 1f,
    val roundPress: Float = 1.12f,
    val pillHeight: Float = 52f,
    val pillCorner: Float = 32f,
    val pillText: Float = 17f,
    val pillPress: Float = 0.96f,
    val menuRadius: Float = 14f,
    val menuOpacity: Float = 1f,
    val menuBorder: Float = 0.1f,
    val menuShadow: Float = 8f,
    val subtitleSize: Float = 13f,
    val ringTrack: Float = 0.18f,
    val ringText: Float = 13f,
    val panelPad: Float = 12f,
    val panelMargin: Float = 12f,
    val artDim: Float = 0.4f,
    val artFocus: Float = 0.5f,
    val tagGlass: Float = 1f,
    val roundGlass: Float = 1f,
    val roundRefraction: Float = 12f,
    val roundBezel: Float = 14f,
    val roundBlur: Float = 1f,
    // Liquid glass menus and alerts
    val menuGlass: Float = 1f,
    val menuTint: Float = 0.35f,
    val menuRefraction: Float = 16f,
    val menuBezel: Float = 14f,
    val menuBlur: Float = 8f,
    val alertGlass: Float = 1f,
    val alertTint: Float = 0.45f,
    val alertRefraction: Float = 22f,
    val alertBezel: Float = 20f,
    val alertBlur: Float = 10f,
    val alertRadius: Float = 32f,
    val alertDim: Float = 0.4f,
    // Tab bar item colours
    val tabColor: Float = 0f,
    val tabDim: Float = 0.7f,
    // Menus and alerts: the tab bar's sheen and light rim (multipliers)
    val menuSheen: Float = 1f,
    val menuRim: Float = 1f,
    val alertSheen: Float = 1f,
    val alertRim: Float = 1f,
) {
    fun get(key: String): Float = values()[key] ?: 0f

    fun values(): Map<String, Float> = linkedMapOf(
        "refraction" to refraction, "bezel" to bezel, "ior" to ior, "chroma" to chroma, "saturation" to saturation,
        "brightness" to brightness, "specular" to specular, "sharpness" to sharpness, "lightAngle" to lightAngle,
        "glassBlur" to glassBlur, "restZoom" to restZoom, "tint" to tint, "sheen" to sheen, "rim" to rim,
        "shadow" to shadow, "width" to width, "height" to height, "bottom" to bottom, "icon" to icon, "label" to label,
        "pill" to pill, "lens" to lens, "magnify" to magnify, "slide" to slide,
        "topHeight" to topHeight, "topLevels" to topLevels, "topBlur" to topBlur, "topReach" to topReach,
        "tintTop" to tintTop, "tintMid" to tintMid, "tintEnd" to tintEnd, "showAt" to showAt,
        "cardHeight" to cardHeight,
        "cardRadius" to cardRadius,
        "panelRadius" to panelRadius,
        "panelTint" to panelTint,
        "panelRefraction" to panelRefraction,
        "panelBezel" to panelBezel,
        "panelBlur" to panelBlur,
        "ringSize" to ringSize,
        "ringStroke" to ringStroke,
        "titleSize" to titleSize,
        "showTag" to showTag,
        "roundSize" to roundSize,
        "roundIcon" to roundIcon,
        "roundFill" to roundFill,
        "roundBorder" to roundBorder,
        "roundShadow" to roundShadow,
        "roundPress" to roundPress,
        "pillHeight" to pillHeight,
        "pillCorner" to pillCorner,
        "pillText" to pillText,
        "pillPress" to pillPress,
        "menuRadius" to menuRadius,
        "menuOpacity" to menuOpacity,
        "menuBorder" to menuBorder,
        "menuShadow" to menuShadow,
        "subtitleSize" to subtitleSize,
        "ringTrack" to ringTrack,
        "ringText" to ringText,
        "panelPad" to panelPad,
        "panelMargin" to panelMargin,
        "artDim" to artDim,
        "artFocus" to artFocus,
        "tagGlass" to tagGlass,
        "roundGlass" to roundGlass,
        "roundRefraction" to roundRefraction,
        "roundBezel" to roundBezel,
        "roundBlur" to roundBlur,
        "menuGlass" to menuGlass,
        "menuTint" to menuTint,
        "menuRefraction" to menuRefraction,
        "menuBezel" to menuBezel,
        "menuBlur" to menuBlur,
        "alertGlass" to alertGlass,
        "alertTint" to alertTint,
        "alertRefraction" to alertRefraction,
        "alertBezel" to alertBezel,
        "alertBlur" to alertBlur,
        "alertRadius" to alertRadius,
        "alertDim" to alertDim,
        "tabColor" to tabColor,
        "tabDim" to tabDim,
        "menuSheen" to menuSheen,
        "menuRim" to menuRim,
        "alertSheen" to alertSheen,
        "alertRim" to alertRim,
    )

    /** Returns a copy with [changes] applied; unknown keys and non-finite values are ignored. */
    fun with(changes: Map<String, Float>): NavTune {
        val v = values().toMutableMap()
        changes.forEach { (k, x) -> if (k in v && x.isFinite()) v[k] = x }
        return NavTune(
            v.getValue("refraction"), v.getValue("bezel"), v.getValue("ior"), v.getValue("chroma"), v.getValue("saturation"),
            v.getValue("brightness"), v.getValue("specular"), v.getValue("sharpness"), v.getValue("lightAngle"),
            v.getValue("glassBlur"), v.getValue("restZoom"), v.getValue("tint"), v.getValue("sheen"), v.getValue("rim"),
            v.getValue("shadow"), v.getValue("width"), v.getValue("height"), v.getValue("bottom"), v.getValue("icon"),
            v.getValue("label"), v.getValue("pill"), v.getValue("lens"), v.getValue("magnify"), v.getValue("slide"),
            v.getValue("topHeight"), v.getValue("topLevels"), v.getValue("topBlur"), v.getValue("topReach"),
            v.getValue("tintTop"), v.getValue("tintMid"), v.getValue("tintEnd"), v.getValue("showAt"),
            v.getValue("cardHeight"),
            v.getValue("cardRadius"),
            v.getValue("panelRadius"),
            v.getValue("panelTint"),
            v.getValue("panelRefraction"),
            v.getValue("panelBezel"),
            v.getValue("panelBlur"),
            v.getValue("ringSize"),
            v.getValue("ringStroke"),
            v.getValue("titleSize"),
            v.getValue("showTag"),
            v.getValue("roundSize"),
            v.getValue("roundIcon"),
            v.getValue("roundFill"),
            v.getValue("roundBorder"),
            v.getValue("roundShadow"),
            v.getValue("roundPress"),
            v.getValue("pillHeight"),
            v.getValue("pillCorner"),
            v.getValue("pillText"),
            v.getValue("pillPress"),
            v.getValue("menuRadius"),
            v.getValue("menuOpacity"),
            v.getValue("menuBorder"),
            v.getValue("menuShadow"),
            v.getValue("subtitleSize"),
            v.getValue("ringTrack"),
            v.getValue("ringText"),
            v.getValue("panelPad"),
            v.getValue("panelMargin"),
            v.getValue("artDim"),
            v.getValue("artFocus"),
            v.getValue("tagGlass"),
            v.getValue("roundGlass"),
            v.getValue("roundRefraction"),
            v.getValue("roundBezel"),
            v.getValue("roundBlur"),
            v.getValue("menuGlass"),
            v.getValue("menuTint"),
            v.getValue("menuRefraction"),
            v.getValue("menuBezel"),
            v.getValue("menuBlur"),
            v.getValue("alertGlass"),
            v.getValue("alertTint"),
            v.getValue("alertRefraction"),
            v.getValue("alertBezel"),
            v.getValue("alertBlur"),
            v.getValue("alertRadius"),
            v.getValue("alertDim"),
            v.getValue("tabColor"),
            v.getValue("tabDim"),
            v["menuSheen"] ?: 1f,
            v["menuRim"] ?: 1f,
            v["alertSheen"] ?: 1f,
            v["alertRim"] ?: 1f,
        )
    }

    companion object {
        /** Lahcen's dark-mode values, tuned in Settings › Glass & blur (29/11/2026). Same as config/remote.json. */
        val DarkDefault = NavTune(
            refraction = 50.0f,
            bezel = 40.0f,
            ior = 3.0f,
            chroma = 0.1f,
            saturation = 1.4f,
            brightness = 0.0f,
            specular = 0.2f,
            sharpness = 12.0f,
            lightAngle = -180.0f,
            glassBlur = 1.0f,
            restZoom = 1.0f,
            tint = 0.2f,
            sheen = 0.0f,
            rim = 2.0f,
            shadow = 0.6f,
            width = 284.0f,
            height = 70.0f,
            bottom = 20.0f,
            icon = 25.0f,
            label = 12.0f,
            pill = 0.11f,
            lens = 1.2f,
            magnify = 1.5f,
            slide = 600.0f,
            topHeight = 25.0f,
            topLevels = 6.0f,
            topBlur = 18.0f,
            topReach = 0.4f,
            tintTop = 0.6f,
            tintMid = 0.33f,
            tintEnd = 0.67f,
            showAt = 28.0f,
            cardHeight = 236.0f,
            cardRadius = 30.0f,
            panelRadius = 24.0f,
            panelTint = 0.2f,
            panelRefraction = 30.0f,
            panelBezel = 30.5f,
            panelBlur = 1.0f,
            ringSize = 56.0f,
            ringStroke = 10.0f,
            titleSize = 17.0f,
            showTag = 1.0f,
            roundSize = 45.0f,
            roundIcon = 23.0f,
            roundFill = 0.06f,
            roundBorder = 0.1f,
            roundShadow = 1.6f,
            roundPress = 1.12f,
            pillHeight = 53.0f,
            pillCorner = 32.0f,
            pillText = 17.0f,
            pillPress = 0.92f,
            menuRadius = 14.0f,
            menuOpacity = 0.84f,
            menuBorder = 0.1f,
            menuShadow = 8.0f,
            subtitleSize = 13.5f,
            ringTrack = 0.18f,
            ringText = 14.0f,
            panelPad = 8.0f,
            panelMargin = 14.0f,
            artDim = 0.3f,
            artFocus = 0.5f,
            tagGlass = 1.0f,
            roundGlass = 1.0f,
            roundRefraction = 20.0f,
            roundBezel = 19.0f,
            roundBlur = 1.0f,
            menuGlass = 1.0f,
            menuTint = 0.2f,
            menuRefraction = 30.0f,
            menuBezel = 20.0f,
            menuBlur = 1.0f,
            alertGlass = 1.0f,
            alertTint = 0.2f,
            alertRefraction = 35.5f,
            alertBezel = 24.0f,
            alertBlur = 1.0f,
            alertRadius = 32.0f,
            alertDim = 0.4f,
        )

        /** Lahcen's light-mode values from Agricompte (22/11/2026). */
        val LightDefault = NavTune(
            refraction = 30f, bezel = 16f, ior = 1.5f, chroma = 0.4f, saturation = 1.35f, brightness = 0.04f, specular = 0.5f,
            sharpness = 4f, lightAngle = -35f, glassBlur = 2f, restZoom = 1f,
            tint = 0f, sheen = 1f, rim = 1f, shadow = 1.05f, width = 266f, height = 72f, bottom = 19f, icon = 27f, label = 12f,
            pill = 0.31f, lens = 1.21f, magnify = 1.3f, slide = 510f,
            topHeight = 87f, topLevels = 6f, topBlur = 19f, topReach = 0.26f, tintTop = 1f, tintMid = 0.5f, tintEnd = 0.6f, showAt = 28f,
            roundFill = 0.86f, roundBorder = 0.05f, menuBorder = 0.06f,
            menuTint = 0.55f, alertTint = 0.6f, alertDim = 0.25f,
        )

        /** Glass-only presets (sizes and colours unchanged), as in Agricompte. */
        val Presets: Map<String, Map<String, Float>> = linkedMapOf(
            "Subtle" to mapOf("refraction" to 10f, "bezel" to 12f, "ior" to 1.35f, "chroma" to 0.2f, "saturation" to 1.15f, "specular" to 0.3f, "sharpness" to 6f, "glassBlur" to 3f, "restZoom" to 1f, "magnify" to 1.2f),
            "Apple" to mapOf("refraction" to 22f, "bezel" to 18f, "ior" to 1.5f, "chroma" to 0.45f, "saturation" to 1.4f, "specular" to 0.55f, "sharpness" to 4f, "glassBlur" to 1.5f, "restZoom" to 1.03f, "magnify" to 1.35f),
            "Strong" to mapOf("refraction" to 34f, "bezel" to 24f, "ior" to 1.8f, "chroma" to 0.8f, "saturation" to 1.6f, "specular" to 0.8f, "sharpness" to 3f, "glassBlur" to 0f, "restZoom" to 1.06f, "magnify" to 1.5f),
        )
    }
}

enum class TuneSection(val title: String) { Glass("Liquid glass"), Bar("Bar"), Pill("Active tab pill"), Top("Top blur"), Card("Next up card"), Buttons("Buttons"), Popups("Menus & alerts") }

/** Range, step, decimals and label of each setting (same ranges as Agricompte). */
data class TuneSpec(val key: String, val label: String, val min: Float, val max: Float, val step: Float, val digits: Int, val section: TuneSection) {
    fun format(v: Float): String = String.format(Locale.US, "%.${digits}f", v)
}

val TuneSpecs = listOf(
    TuneSpec("refraction", "Edge bending (dp)", 0f, 50f, 0.5f, 1, TuneSection.Glass),
    TuneSpec("bezel", "Curved edge width (dp)", 2f, 40f, 0.5f, 1, TuneSection.Glass),
    TuneSpec("ior", "Refractive index", 1f, 3f, 0.05f, 2, TuneSection.Glass),
    TuneSpec("chroma", "Rainbow edge", 0f, 1.5f, 0.05f, 2, TuneSection.Glass),
    TuneSpec("saturation", "Saturation", 0f, 2f, 0.05f, 2, TuneSection.Glass),
    TuneSpec("brightness", "Brightness", -0.3f, 0.3f, 0.01f, 2, TuneSection.Glass),
    TuneSpec("specular", "Light rim", 0f, 1.5f, 0.05f, 2, TuneSection.Glass),
    TuneSpec("sharpness", "Rim sharpness", 0.5f, 12f, 0.5f, 1, TuneSection.Glass),
    TuneSpec("lightAngle", "Light angle (°)", -180f, 180f, 5f, 0, TuneSection.Glass),
    TuneSpec("glassBlur", "Blur in the glass (dp)", 0f, 20f, 0.5f, 1, TuneSection.Glass),
    TuneSpec("restZoom", "Zoom at rest", 1f, 1.2f, 0.01f, 2, TuneSection.Glass),
    TuneSpec("tint", "Tint", 0f, 1f, 0.01f, 2, TuneSection.Bar),
    TuneSpec("sheen", "Sheen", 0f, 2f, 0.05f, 2, TuneSection.Bar),
    TuneSpec("rim", "Bright border", 0f, 2f, 0.05f, 2, TuneSection.Bar),
    TuneSpec("shadow", "Shadow", 0f, 2f, 0.05f, 2, TuneSection.Bar),
    TuneSpec("width", "Width (dp)", 220f, 380f, 2f, 0, TuneSection.Bar),
    TuneSpec("height", "Height (dp)", 52f, 90f, 1f, 0, TuneSection.Bar),
    TuneSpec("bottom", "Distance from bottom (dp)", 0f, 48f, 1f, 0, TuneSection.Bar),
    TuneSpec("icon", "Icon size (dp)", 18f, 34f, 1f, 0, TuneSection.Bar),
    TuneSpec("label", "Label size (sp)", 9f, 15f, 0.5f, 1, TuneSection.Bar),
    TuneSpec("tabColor", "Selected tab: 0 white · 1 blue · 2 green · 3 gold", 0f, 3f, 1f, 0, TuneSection.Bar),
    TuneSpec("tabDim", "Other tabs brightness", 0.3f, 1f, 0.01f, 2, TuneSection.Bar),
    TuneSpec("pill", "Pill opacity", 0f, 1f, 0.01f, 2, TuneSection.Pill),
    TuneSpec("lens", "Swell on press", 1f, 1.5f, 0.01f, 2, TuneSection.Pill),
    TuneSpec("magnify", "Magnify on press", 1f, 2f, 0.05f, 2, TuneSection.Pill),
    TuneSpec("slide", "Slide duration (ms)", 150f, 1200f, 10f, 0, TuneSection.Pill),
    TuneSpec("topHeight", "Height under status bar (dp)", 20f, 160f, 1f, 0, TuneSection.Top),
    TuneSpec("topLevels", "Blur layers", 1f, 6f, 1f, 0, TuneSection.Top),
    TuneSpec("topBlur", "Blur at the top (dp)", 0f, 40f, 0.5f, 1, TuneSection.Top),
    TuneSpec("topReach", "Strong blur reach", 0f, 0.95f, 0.01f, 2, TuneSection.Top),
    TuneSpec("tintTop", "Veil at the top", 0f, 1f, 0.01f, 2, TuneSection.Top),
    TuneSpec("tintMid", "Veil in the middle", 0f, 1f, 0.01f, 2, TuneSection.Top),
    TuneSpec("tintEnd", "Where the veil ends", 0.1f, 1f, 0.01f, 2, TuneSection.Top),
    TuneSpec("showAt", "Show after scrolling (dp, 0 = always)", 0f, 120f, 1f, 0, TuneSection.Top),
    TuneSpec("cardHeight", "Card height (dp)", 160f, 340f, 2f, 0, TuneSection.Card),
    TuneSpec("cardRadius", "Card corners (dp)", 0f, 44f, 1f, 0, TuneSection.Card),
    TuneSpec("panelRadius", "Panel corners (dp)", 0f, 40f, 1f, 0, TuneSection.Card),
    TuneSpec("panelTint", "Panel darkness", 0f, 1f, 0.01f, 2, TuneSection.Card),
    TuneSpec("panelRefraction", "Panel edge bending (dp)", 0f, 50f, 0.5f, 1, TuneSection.Card),
    TuneSpec("panelBezel", "Panel curved edge (dp)", 2f, 40f, 0.5f, 1, TuneSection.Card),
    TuneSpec("panelBlur", "Panel blur (dp)", 0f, 30f, 0.5f, 1, TuneSection.Card),
    TuneSpec("ringSize", "Ring size (dp)", 40f, 84f, 1f, 0, TuneSection.Card),
    TuneSpec("ringStroke", "Ring thickness (dp)", 2f, 10f, 0.5f, 1, TuneSection.Card),
    TuneSpec("titleSize", "Title size (sp)", 14f, 28f, 0.5f, 1, TuneSection.Card),
    TuneSpec("showTag", "Show NEXT UP tag (0/1)", 0f, 1f, 1f, 0, TuneSection.Card),
    TuneSpec("tagGlass", "NEXT UP tag is liquid glass (0/1)", 0f, 1f, 1f, 0, TuneSection.Card),
    TuneSpec("subtitleSize", "Subtitle size (sp)", 10f, 18f, 0.5f, 1, TuneSection.Card),
    TuneSpec("ringTrack", "Ring track", 0f, 0.6f, 0.01f, 2, TuneSection.Card),
    TuneSpec("ringText", "Ring number size (sp)", 9f, 22f, 0.5f, 1, TuneSection.Card),
    TuneSpec("panelPad", "Panel inner padding (dp)", 4f, 24f, 1f, 0, TuneSection.Card),
    TuneSpec("panelMargin", "Panel distance from edge (dp)", 0f, 28f, 1f, 0, TuneSection.Card),
    TuneSpec("artDim", "Art darkening at bottom", 0f, 1f, 0.01f, 2, TuneSection.Card),
    TuneSpec("artFocus", "Art position (top ↔ bottom)", 0f, 1f, 0.01f, 2, TuneSection.Card),
    TuneSpec("roundSize", "Round button size (dp)", 32f, 60f, 1f, 0, TuneSection.Buttons),
    TuneSpec("roundIcon", "Round button icon (dp)", 16f, 30f, 1f, 0, TuneSection.Buttons),
    TuneSpec("roundFill", "Round button glass fill", 0f, 1f, 0.01f, 2, TuneSection.Buttons),
    TuneSpec("roundBorder", "Round button border", 0f, 0.6f, 0.01f, 2, TuneSection.Buttons),
    TuneSpec("roundShadow", "Round button shadow", 0f, 2f, 0.05f, 2, TuneSection.Buttons),
    TuneSpec("roundPress", "Round button swell on press", 1f, 1.3f, 0.01f, 2, TuneSection.Buttons),
    TuneSpec("roundGlass", "Round buttons are liquid glass (0/1)", 0f, 1f, 1f, 0, TuneSection.Buttons),
    TuneSpec("roundRefraction", "Round button edge bending (dp)", 0f, 30f, 0.5f, 1, TuneSection.Buttons),
    TuneSpec("roundBezel", "Round button curved edge (dp)", 2f, 30f, 0.5f, 1, TuneSection.Buttons),
    TuneSpec("roundBlur", "Round button blur (dp)", 0f, 20f, 0.5f, 1, TuneSection.Buttons),
    TuneSpec("pillHeight", "Pill button height (dp)", 40f, 64f, 1f, 0, TuneSection.Buttons),
    TuneSpec("pillCorner", "Pill button corners (dp)", 0f, 32f, 1f, 0, TuneSection.Buttons),
    TuneSpec("pillText", "Pill button text (sp)", 13f, 20f, 0.5f, 1, TuneSection.Buttons),
    TuneSpec("pillPress", "Pill button squeeze on press", 0.85f, 1f, 0.01f, 2, TuneSection.Buttons),
    TuneSpec("menuGlass", "Menus are liquid glass (0/1)", 0f, 1f, 1f, 0, TuneSection.Popups),
    TuneSpec("menuTint", "Menu glass darkness", 0f, 1f, 0.01f, 2, TuneSection.Popups),
    TuneSpec("menuRefraction", "Menu edge bending (dp)", 0f, 40f, 0.5f, 1, TuneSection.Popups),
    TuneSpec("menuBezel", "Menu curved edge (dp)", 2f, 30f, 0.5f, 1, TuneSection.Popups),
    TuneSpec("menuBlur", "Menu blur (dp)", 0f, 30f, 0.5f, 1, TuneSection.Popups),
    TuneSpec("alertGlass", "Alerts are liquid glass (0/1)", 0f, 1f, 1f, 0, TuneSection.Popups),
    TuneSpec("alertTint", "Alert glass darkness", 0f, 1f, 0.01f, 2, TuneSection.Popups),
    TuneSpec("alertRefraction", "Alert edge bending (dp)", 0f, 50f, 0.5f, 1, TuneSection.Popups),
    TuneSpec("alertBezel", "Alert curved edge (dp)", 2f, 40f, 0.5f, 1, TuneSection.Popups),
    TuneSpec("alertBlur", "Alert blur (dp)", 0f, 30f, 0.5f, 1, TuneSection.Popups),
    TuneSpec("alertRadius", "Alert corners (dp)", 8f, 44f, 1f, 0, TuneSection.Popups),
    TuneSpec("alertDim", "Page dimming behind alerts", 0f, 0.8f, 0.01f, 2, TuneSection.Popups),
    TuneSpec("menuSheen", "Menu sheen", 0f, 3f, 0.05f, 2, TuneSection.Popups),
    TuneSpec("menuRim", "Menu light rim", 0f, 3f, 0.05f, 2, TuneSection.Popups),
    TuneSpec("alertSheen", "Alert sheen", 0f, 3f, 0.05f, 2, TuneSection.Popups),
    TuneSpec("alertRim", "Alert light rim", 0f, 3f, 0.05f, 2, TuneSection.Popups),
    TuneSpec("menuRadius", "Menu corners (dp)", 0f, 28f, 1f, 0, TuneSection.Popups),
    TuneSpec("menuOpacity", "Menu opacity (without glass)", 0.5f, 1f, 0.01f, 2, TuneSection.Popups),
    TuneSpec("menuBorder", "Menu border", 0f, 0.5f, 0.01f, 2, TuneSection.Popups),
    TuneSpec("menuShadow", "Menu shadow (dp)", 0f, 24f, 1f, 0, TuneSection.Popups),
)

/**
 * Stores the dark and light tunes in private SharedPreferences, as JSON. The defaults are the built-in
 * values with any remote overrides (see [RemoteConfig]) on top; values saved on the phone win over both.
 */
class NavTuneStore(context: Context) {
    private val prefs = context.getSharedPreferences("navbar_tune", Context.MODE_PRIVATE)
    private var remoteDark: Map<String, Float> = emptyMap()
    private var remoteLight: Map<String, Float> = emptyMap()
    private val _dark = MutableStateFlow(read(true))
    private val _light = MutableStateFlow(read(false))
    val dark: StateFlow<NavTune> = _dark.asStateFlow()
    val light: StateFlow<NavTune> = _light.asStateFlow()

    fun flow(isDark: Boolean): StateFlow<NavTune> = if (isDark) dark else light

    fun set(isDark: Boolean, changes: Map<String, Float>) {
        val flow = if (isDark) _dark else _light
        flow.value = flow.value.with(changes)
        val json = JSONObject().apply { flow.value.values().forEach { (k, v) -> put(k, v.toDouble()) } }
        prefs.edit().putString(key(isDark), json.toString()).apply()
    }

    fun reset(isDark: Boolean) {
        prefs.edit().remove(key(isDark)).apply()
        (if (isDark) _dark else _light).value = default(isDark)
    }

    /** New remote defaults. [replaceSaved] drops the values saved on the phone so the new ones show. */
    @Synchronized
    fun setRemoteDefaults(dark: Map<String, Float>, light: Map<String, Float>, replaceSaved: Boolean) {
        remoteDark = dark
        remoteLight = light
        if (replaceSaved) prefs.edit().remove(key(true)).remove(key(false)).apply()
        _dark.value = read(true)
        _light.value = read(false)
    }

    private fun key(isDark: Boolean) = if (isDark) "dark" else "light"
    private fun default(isDark: Boolean) =
        if (isDark) NavTune.DarkDefault.with(remoteDark) else NavTune.LightDefault.with(remoteLight)

    /** Any missing or unreadable value falls back to the default. */
    private fun read(isDark: Boolean): NavTune {
        val raw = prefs.getString(key(isDark), null) ?: return default(isDark)
        return runCatching {
            val o = JSONObject(raw)
            default(isDark).with(o.keys().asSequence().associateWith { o.optDouble(it, Double.NaN).toFloat() })
        }.getOrDefault(default(isDark))
    }
}

/** One line per mode with every value, for copying into a message. */
fun NavTune.summary(isDark: Boolean): String =
    (if (isDark) "dark" else "light") + ": " + TuneSpecs.joinToString(", ") { "${it.key}=${it.format(get(it.key))}" }
