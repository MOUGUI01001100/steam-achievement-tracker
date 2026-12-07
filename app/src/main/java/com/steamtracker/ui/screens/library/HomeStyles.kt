package com.steamtracker.ui.screens.library

import com.steamtracker.ui.components.pressable
import com.steamtracker.ui.i18n.tr
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.imageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.steamtracker.data.local.Game
import com.steamtracker.data.local.LibraryTotals
import com.steamtracker.data.local.headerUrl
import com.steamtracker.data.local.heroUrl
import com.steamtracker.data.local.isPerfect
import com.steamtracker.data.local.progress
import com.steamtracker.data.settings.ListTune
import com.steamtracker.ui.appContainer
import com.steamtracker.ui.components.GlassBackdrop
import com.steamtracker.ui.components.GlassLook
import com.steamtracker.ui.components.ProgressRing
import com.steamtracker.ui.components.glassBackdropSource
import com.steamtracker.ui.components.glassLook
import com.steamtracker.ui.components.liquidGlass
import com.steamtracker.ui.components.rememberGlassBackdrop
import com.steamtracker.ui.components.squishy
import com.steamtracker.ui.formatPlaytime
import com.steamtracker.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/** Settings › Game list › Home style. */
object HomeStyle {
    const val CLASSIC = 0
    /** iOS 26 · Glass hero: the game's art fills the top, a glass card floats on it. */
    const val GLASS_HERO = 1
    /** iOS 27 · Art-tinted: the whole page takes its colour from the current game. */
    const val ART_TINT = 2
    /** HarmonyOS 7 · Service cards: big continue card and two number cards. */
    const val CARDS = 3
}

private val PlayingRed = Color(0xFFFF6B6B)
private val Green = Color(0xFF30D158)

private fun Game.leftCount() = (totalAchievements - unlockedAchievements).coerceAtLeast(0)

// ---------------------------------------------------------------- iOS 26 · Glass hero

/**
 * The art behind the top of the page, recorded into [backdrop] so the glass card bends it (like the
 * tab bar). Settings › Home style › "When you scroll": the image scrolls with the page (default),
 * stays (the card glides over it), moves slower than the list (parallax), or scrolls away and fades.
 */
@Composable
fun GlassHeroBackdrop(game: Game?, list: LazyListState, tune: ListTune, backdrop: GlassBackdrop?) {
    if (game == null) return
    val bg = AppTheme.colors.bg
    val height = tune["heroH"].dp
    val mode = tune.index("heroScroll") // 0 scrolls with the page · 1 stays · 2 parallax · 3 scrolls away and fades
    // How far the page has scrolled. The title is only the first, short item, so the sizes of the items
    // above the first visible one are remembered and added up (the picture used to vanish as soon as
    // the title left the screen).
    val sizes = remember { HashMap<Int, Int>() }
    val scroll by remember {
        derivedStateOf {
            list.layoutInfo.visibleItemsInfo.forEach { sizes[it.index] = it.size }
            val first = list.firstVisibleItemIndex
            if (first > 6) Float.MAX_VALUE
            else ((0 until first).sumOf { sizes[it] ?: 0 } + list.firstVisibleItemScrollOffset).toFloat()
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            // Offset (layout) rather than a graphics layer, so the glass knows where the art is.
            .offset {
                val past = minOf(scroll, 10_000f)
                IntOffset(0, when (mode) { 0 -> -past.roundToInt(); 2 -> -(past * 0.35f).roundToInt(); else -> 0 })
            }
            .then(
                if (mode == 3) Modifier.graphicsLayer {
                    translationY = if (scroll == Float.MAX_VALUE) -size.height else -scroll * 0.5f
                    alpha = if (scroll == Float.MAX_VALUE) 0f else (1f - scroll / size.height).coerceIn(0f, 1f)
                } else Modifier,
            )
            .glassBackdropSource(backdrop),
    ) {
        AsyncImage(
            model = game.heroUrl, contentDescription = null, contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0f, tune["heroFocus"] * 2f - 1f),
            modifier = Modifier.fillMaxSize(),
        )
        if (AppTheme.colors.isDark) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(tune["heroFadeFrom"] to Color.Transparent, 1f to bg)))
        } else {
            // Light mode: fading the art into the white page washed it out to grey right where the card
            // sits. The art now deepens towards the bottom (so the card and white text read), and only
            // the last strip blends into the page.
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 0.82f to Color.Black.copy(alpha = 0.55f), 0.9f to Color.Black.copy(alpha = 0.35f), 1f to bg)))
        }
        // A dark shade behind the title so it stays readable on bright art.
        val shade = tune["heroShade"]
        if (shade > 0f) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = shade), 0.42f to Color.Black.copy(alpha = shade * 0.6f), 0.7f to Color.Transparent)))
        }
    }
}

/** "Library" in white over the art (with a soft shadow so it reads on bright art). */
@Composable
fun GlassHeroHeader(totals: LibraryTotals?, modifier: Modifier = Modifier) {
    val shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.85f), androidx.compose.ui.geometry.Offset(0f, 2f), 18f)
    Column(modifier.padding(horizontal = 4.dp)) {
        Text(tr("Library"), style = AppTheme.type.largeTitle.copy(shadow = shadow), color = Color.White)
        if (totals != null && totals.total > 0) {
            Text(
                "%,d of %,d achievements · %d perfect".format(Locale.getDefault(), totals.unlocked, totals.total, totals.perfectGames),
                style = AppTheme.type.subheadline.copy(shadow = shadow, fontWeight = FontWeight.Medium), color = Color.White.copy(alpha = 0.92f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The floating "Now playing" card: true liquid glass (like the tab bar) over the big art behind the
 * page ([pageArt]), so as the list scrolls the card glides across the art and bends it. Without
 * liquid glass (off, or Android 12) it shows its own blurred copy of the art instead.
 */
@Composable
fun GlassHeroCard(game: Game, nowPlaying: Boolean, tune: ListTune, onClick: () -> Unit, modifier: Modifier = Modifier, pageArt: GlassBackdrop? = null) {
    val radius = tune["heroRadius"].dp
    val look = heroLook(tune)
    val liquid = tune.on("heroLiquid") && pageArt != null
    Box(
        modifier
            .fillMaxWidth()
            .padding(top = (tune["heroH"] * tune["heroTop"]).dp)
            .clip(RoundedCornerShape(radius))
            .tap(onClick),
    ) {
        if (!liquid) {
            AsyncImage(game.heroUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize().blur(36.dp))
        }
        Row(
            Modifier.fillMaxWidth().heroGlass(if (liquid) pageArt else null, radius, tune, look).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (nowPlaying) com.steamtracker.ui.feel.liveLabel("● NOW PLAYING") else tr("LAST PLAYED"),
                    style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.3.sp),
                    color = if (nowPlaying) PlayingRed else Color.White.copy(alpha = 0.75f),
                )
                Text(game.name, style = AppTheme.type.title2.copy(fontWeight = FontWeight.ExtraBold), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                Text(subLine(game, Green), style = AppTheme.type.subheadline, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(top = 3.dp))
            }
            Ring(game, tune["heroRing"].dp)
        }
    }
}

// ---------------------------------------------------------------- iOS 27 · Art-tinted

/** A dark colour taken from the game's art, eased when the game changes. */
@Composable
fun rememberArtTint(game: Game?, strength: Float): Color {
    val context = LocalContext.current
    var picked by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(game?.appId) {
        picked = game?.let { g -> withContext(Dispatchers.IO) { gameColor(context, g.appId) } }
    }
    val base = AppTheme.colors.bg
    val light = base.luminance() > 0.5f
    val target = picked?.let { lerp(base, shade(it, light), strength) } ?: base
    return animateColorAsState(target, tween(600), label = "tint").value
}

internal suspend fun dominantColor(context: android.content.Context, url: String): Color? = runCatching {
    val result = context.imageLoader.execute(ImageRequest.Builder(context).data(url).allowHardware(false).size(96).build())
    val bmp = ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap ?: return null
    artColor(Bitmap.createScaledBitmap(bmp, 48, 48, true))
}.getOrNull()

/** The art's main colour: the hue the most colourful pixels share, averaged (not one random pixel). */
internal suspend fun gameColor(context: android.content.Context, appId: Int): Color? {
    val base = "https://shared.cloudflare.steamstatic.com/store_item_assets/steam/apps/$appId"
    // The big home picture first (what you see), then the store header.
    return dominantColor(context, "$base/library_hero.jpg") ?: dominantColor(context, "$base/header.jpg")
}

private fun artColor(bmp: Bitmap): Color? {
    val bins = 36
    val weight = FloatArray(bins)
    val r = FloatArray(bins); val g = FloatArray(bins); val b = FloatArray(bins)
    val hsv = FloatArray(3)
    var colourful = 0
    val total = bmp.width * bmp.height
    for (y in 0 until bmp.height) for (x in 0 until bmp.width) {
        val p = bmp.getPixel(x, y)
        android.graphics.Color.colorToHSV(p, hsv)
        // Skip greys, near-black and near-white: they say nothing about the art's colour.
        if (hsv[1] < 0.2f || hsv[2] < 0.2f || (hsv[2] > 0.95f && hsv[1] < 0.3f)) continue
        colourful++
        val bin = ((hsv[0] / 360f) * bins).toInt().coerceIn(0, bins - 1)
        val w = hsv[1] * hsv[2]
        weight[bin] += w
        r[bin] += android.graphics.Color.red(p) * w; g[bin] += android.graphics.Color.green(p) * w; b[bin] += android.graphics.Color.blue(p) * w
    }
    // Mostly grey art: no colour to take.
    if (colourful < total * 0.04f) return null
    // Neighbouring hues count together, so one colour split over two bins still wins.
    val best = (0 until bins).maxBy { weight[(it + bins - 1) % bins] * 0.5f + weight[it] + weight[(it + 1) % bins] * 0.5f }
    val w = weight[best].takeIf { it > 0f } ?: return null
    return Color(android.graphics.Color.rgb((r[best] / w).toInt(), (g[best] / w).toInt(), (b[best] / w).toInt()))
}

/** Dark mode: a deep shade of the colour. Light mode: a pale one. */
private fun shade(c: Color, light: Boolean): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(android.graphics.Color.rgb((c.red * 255).roundToInt(), (c.green * 255).roundToInt(), (c.blue * 255).roundToInt()), hsv)
    hsv[1] = if (light) (hsv[1] * 0.35f).coerceAtMost(0.3f) else (hsv[1] * 0.9f).coerceAtMost(0.85f)
    hsv[2] = if (light) 0.97f else 0.42f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** Background: the tint at the top fading to near black. */
@Composable
fun ArtTintBackground(tint: Color, reach: Float = 0.45f) {
    val bg = AppTheme.colors.bg
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to tint, reach to lerp(tint, bg, 0.65f), 1f to lerp(tint, bg, 0.9f))))
}

@Composable
fun ArtTintHeader(name: String?, modifier: Modifier = Modifier, greet: Boolean = true) {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val hello = when (hour) { in 5..11 -> "Good morning"; in 12..17 -> "Good afternoon"; else -> "Good evening" }
    Column(modifier.padding(horizontal = 4.dp)) {
        if (greet) Text(if (name.isNullOrBlank()) hello else "$hello, $name", style = AppTheme.type.subheadline.copy(fontWeight = FontWeight.Bold), color = AppTheme.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(tr("Your games"), style = AppTheme.type.largeTitle.copy(fontWeight = FontWeight.Black), color = AppTheme.colors.text)
    }
}

@Composable
fun ArtTintHero(game: Game, nowPlaying: Boolean, tint: Color, tune: ListTune, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val radius = tune["tintRadius"].dp
    val shape = RoundedCornerShape(radius)
    val art = rememberGlassBackdrop()
    val look = heroLook(tune)
    val glow = tune["tintGlow"]
    val onPanel = tune.index("tintPanel") == 0
    val prog = tune.index("tintProgress") // 0 bar · 1 ring · 2 both · 3 none
    Box(
        modifier
            .fillMaxWidth()
            .height(tune["tintH"].dp)
            .then(if (glow > 0f) Modifier.shadow((28 * glow).dp, shape, ambientColor = tint, spotColor = lerp(tint, Color.White, 0.2f)) else Modifier)
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .tap(onClick),
    ) {
        Box(Modifier.fillMaxSize().glassBackdropSource(art)) {
            AsyncImage(
                game.heroUrl, null, contentScale = ContentScale.Crop,
                alignment = BiasAlignment(0f, tune["tintFocus"] * 2f - 1f),
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to lerp(tint, Color.Black, 0.35f).copy(alpha = tune["tintFade"]), 0.75f to Color.Transparent)))
        }
        if (tune.on("tintTag")) {
            Text(
                if (nowPlaying) com.steamtracker.ui.feel.liveLabel("● LIVE") else "LAST PLAYED",
                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp),
                color = Color.White,
                modifier = Modifier.padding(16.dp).heroGlass(art, 14.dp, tune, look).padding(horizontal = 11.dp, vertical = 6.dp),
            )
        }
        if (prog == 1 || prog == 2) {
            Box(Modifier.align(Alignment.TopEnd).padding(14.dp)) { Ring(game, 52.dp) }
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
                .then(
                    if (onPanel) Modifier.width(tune["tintPanelW"].dp).heroGlass(art, (tune["tintRadius"] - 10f).coerceAtLeast(10f).dp, tune, look).padding(14.dp)
                    else Modifier.fillMaxWidth(0.7f).padding(6.dp),
                ),
        ) {
            val shadow = if (onPanel) null else androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(0f, 2f), 10f)
            val size = tune["tintTitle"]
            Text(
                game.name,
                style = TextStyle(fontSize = size.sp, lineHeight = (size * 1.15f).sp, fontWeight = FontWeight.Black, shadow = shadow),
                color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${game.unlockedAchievements} of ${game.totalAchievements}" + if (game.isPerfect) " · Perfect" else " · ${game.leftCount()} left",
                style = AppTheme.type.footnote.copy(shadow = shadow), color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(top = 4.dp),
            )
            if (prog == 0 || prog == 2) {
                Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.18f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(game.progress.coerceIn(0.02f, 1f)).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.9f)))
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, color: Color = AppTheme.colors.text) {
    Text(text, style = AppTheme.type.title3.copy(fontWeight = FontWeight.ExtraBold), color = color, modifier = modifier.padding(horizontal = 4.dp))
}

// ---------------------------------------------------------------- HarmonyOS 7 · Service cards

private val CardBg @Composable get() = Brush.linearGradient(listOf(AppTheme.colors.text.copy(alpha = 0.1f), AppTheme.colors.text.copy(alpha = 0.03f)))

@Composable
fun CardsHeader(onSearch: () -> Unit, gameCount: Int, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Column(modifier) {
        Text("Games", style = AppTheme.type.title1.copy(fontWeight = FontWeight.ExtraBold), color = c.text, modifier = Modifier.padding(horizontal = 4.dp))
        Row(
            Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.l))
                .background(c.text.copy(alpha = 0.08f))
                .pressable(onClickLabel = "Search games", onClick = onSearch)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Search, null, tint = c.muted, modifier = Modifier.size(18.dp))
            Text("Search $gameCount games", style = AppTheme.type.subheadline, color = c.muted)
        }
    }
}

@Composable
fun CardsContinue(game: Game, nowPlaying: Boolean, tune: ListTune, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val radius = tune["cardsRadius"].dp
    val art = rememberGlassBackdrop()
    val look = heroLook(tune)
    Box(modifier.fillMaxWidth().height(tune["cardsH"].dp).clip(RoundedCornerShape(radius)).tap(onClick)) {
        Box(Modifier.fillMaxSize().glassBackdropSource(art)) {
            AsyncImage(game.heroUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Row(
            Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .fillMaxWidth()
                .heroGlass(art, (tune["cardsRadius"] - 8f).coerceAtLeast(8f).dp, tune, look)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                Text(if (nowPlaying) com.steamtracker.ui.feel.liveLabel("NOW PLAYING") else "CONTINUE", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp), color = Color(0xFF6FB1FF))
                Text(game.name, style = AppTheme.type.title3.copy(fontWeight = FontWeight.ExtraBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (game.isPerfect) "All ${game.totalAchievements} achievements" else "${game.leftCount()} achievements left",
                    style = AppTheme.type.footnote, color = Color.White.copy(alpha = 0.75f),
                )
            }
            val n = tune["cardsNumber"]
            Text("${(game.progress * 100).roundToInt()}", style = TextStyle(fontSize = n.sp, lineHeight = n.sp, fontWeight = FontWeight.ExtraBold), color = Color.White)
            Text("%", style = TextStyle(fontSize = (n * 0.4f).sp, fontWeight = FontWeight.ExtraBold), color = Color.White, modifier = Modifier.padding(bottom = (n * 0.1f).dp))
        }
    }
}

@Composable
fun CardsStats(totals: LibraryTotals?, modifier: Modifier = Modifier) {
    if (totals == null || totals.total <= 0) return
    val pct = (totals.unlocked * 100f / totals.total).roundToInt()
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        NumberCard("Unlocked", "%,d".format(Locale.getDefault(), totals.unlocked), "$pct% of " + "%,d".format(Locale.getDefault(), totals.total), listOf(Color(0xFF6FB1FF), Color(0xFFA57BFF)), Modifier.weight(1f))
        NumberCard("Perfect", "${totals.perfectGames}", if (totals.perfectGames == 1) "game at 100%" else "games at 100%", listOf(Color(0xFFFFC861), Color(0xFFFF7A59)), Modifier.weight(1f))
    }
}

@Composable
private fun NumberCard(label: String, value: String, sub: String, colors: List<Color>, modifier: Modifier) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(com.steamtracker.ui.components.Ui.Radius.l)
    Column(modifier.clip(shape).background(CardBg).border(1.dp, c.text.copy(alpha = 0.08f), shape).padding(14.dp)) {
        Text(label, style = AppTheme.type.footnote, color = c.muted)
        Text(value, style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, brush = Brush.horizontalGradient(colors)), modifier = Modifier.padding(top = 4.dp))
        Text(sub, style = AppTheme.type.caption, color = c.muted)
    }
}

// ---------------------------------------------------------------- shared

/** The tab bar's glass (Settings › Glass & blur) with the big card's own refraction, bezel and blur. */
@Composable
private fun heroLook(tune: ListTune): GlassLook {
    // The card always sits on the art, which stays dark: it uses the dark glass in light mode too
    // (the light glass turned it milky with yellow fringes on bright art).
    val nav by appContainer().navTune.flow(true).collectAsState()
    return nav.glassLook().copy(refraction = tune["heroRefraction"].dp, bezel = tune["heroBezel"].dp, blur = tune["heroBlur"].dp, zoom = 1f)
}

/** A glass panel: liquid glass over [art] (or a plain dark tint), tint and a light rim. */
@Composable
private fun Modifier.heroGlass(art: GlassBackdrop?, radius: Dp, tune: ListTune, look: GlassLook): Modifier {
    val shape = RoundedCornerShape(radius)
    val liquid = tune.on("heroLiquid") && art != null
    return clip(shape)
        .then(if (liquid) Modifier.liquidGlass(art, radius, look) else Modifier)
        .background(Color(0xFF16161A).copy(alpha = if (liquid) (if (AppTheme.colors.isDark) tune["heroTint"] else maxOf(tune["heroTint"], 0.38f)) else maxOf(tune["heroTint"], 0.5f)))
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.3f), Color.White.copy(alpha = 0.06f))), shape)
}

@Composable
private fun Modifier.tap(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return squishy(interaction).clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
}

private fun subLine(game: Game, green: Color) = androidx.compose.ui.text.buildAnnotatedString {
    append("${game.unlockedAchievements} of ${game.totalAchievements}")
    if (!game.isPerfect) {
        append(" · ")
        pushStyle(androidx.compose.ui.text.SpanStyle(color = green, fontWeight = FontWeight.Bold))
        append("${game.leftCount()} left")
        pop()
    } else append(" · Perfect")
    if (game.playtimeMinutes > 0) append(" · ${formatPlaytime(game.playtimeMinutes.toLong())}")
}

@Composable
private fun Ring(game: Game, size: androidx.compose.ui.unit.Dp) {
    ProgressRing(game.progress, size = size, stroke = 7.dp, color = if (game.isPerfect) BadgeBlue else Green, track = Color.White.copy(alpha = 0.18f)) {
        Text("${(game.progress * 100).roundToInt()}%", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold), color = Color.White)
    }
}
