package com.xenoorigin.xenion.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.cloud.Look
import com.xenoorigin.xenion.cloud.Profiles
import com.xenoorigin.xenion.ui.skin.PlayerSkin
import com.xenoorigin.xenion.ui.skin.SkinFace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** The pictures of its own a profile needs: whichever of them it uses. */
internal class ProfilePictures(val face: ImageBitmap? = null, val avatar: ImageBitmap? = null, val banner: ImageBitmap? = null)

internal val AVATAR_NAMES = mapOf("skin" to "Skin", "fenix" to "Fenix", "ember" to "Ember", "night" to "Night", "forest" to "Forest", "frost" to "Frost", "blossom" to "Blossom", Look.CUSTOM to "Your picture")
internal val FRAME_NAMES = mapOf("none" to "None", "line" to "Line", "ember" to "Ember", "petals" to "Petals", "frost" to "Frost", "gold" to "Gold")
internal fun lookColour(l: Look) = Color(Look.ACCENTS[l.accent] ?: Look.ACCENTS.getValue("red"))
private fun avatarArt(id: String): Int? = when (id) {
    "fenix" -> R.drawable.avatar_fenix; "ember" -> R.drawable.avatar_ember; "night" -> R.drawable.avatar_night
    "forest" -> R.drawable.avatar_forest; "frost" -> R.drawable.avatar_frost; "blossom" -> R.drawable.avatar_blossom; else -> null
}

/** Yours, read from the phone. */
@Composable
internal fun myPictures(vm: LauncherViewModel): ProfilePictures {
    val ctx = LocalContext.current
    val acc = vm.accounts.activeAccount
    val p by produceState(ProfilePictures(), acc?.uuid, acc?.skinUrl, vm.skinRev, vm.installedRev, vm.me.pictures) {
        value = withContext(Dispatchers.IO) {
            fun file(f: File) = if (f.isFile) android.graphics.BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null
            ProfilePictures(
                runCatching { PlayerSkin.load(ctx, vm.gameDir, com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl), acc?.uuid)?.let { SkinFace.bitmap(it.bitmap) }?.asImageBitmap() }.getOrNull(),
                file(vm.me.avatarFile), file(vm.me.bannerFile),
            )
        }
    }
    return p
}

/** A friend's: the face of their skin, and pictures of their own when they have them. */
@Composable
internal fun friendPictures(id: String, look: Look, skin: String?): ProfilePictures {
    val ctx = LocalContext.current
    val p by produceState(ProfilePictures(), id, look.avatar, look.banner, skin) {
        value = withContext(Dispatchers.IO) {
            fun pic(place: String) = runCatching { Profiles.friends(ctx.filesDir, ctx.cacheDir, place, id)?.asImageBitmap() }.getOrNull()
            ProfilePictures(
                runCatching { (skin?.let { com.xenoorigin.xenion.ui.skin.SkinRepository.load(ctx, it) } ?: android.graphics.BitmapFactory.decodeResource(ctx.resources, com.xenoorigin.xenion.R.drawable.skin_fenix, android.graphics.BitmapFactory.Options().apply { inScaled = false }))?.let(SkinFace::bitmap)?.asImageBitmap() }.getOrNull(),
                if (look.avatar == Look.CUSTOM) pic(Profiles.AVATAR) else null,
                if (look.banner == Profiles.CUSTOM) pic(Profiles.BANNER) else null,
            )
        }
    }
    return p
}

/** A profile picture with its frame. */
@Composable
internal fun Avatar(look: Look, pics: ProfilePictures, size: Dp, modifier: Modifier = Modifier) {
    val colour = lookColour(look); val shape = soft(size * 0.2f)
    Box(modifier.size(size).drawWithContent { drawContent(); frame(look.frame, colour, shape.topStart.toPx(this.size, this)) }) {
        Box(Modifier.fillMaxSize().clip(shape).background(Color(0xFF1B0D11)), contentAlignment = Alignment.Center) {
            val art = avatarArt(look.avatar)
            val own = if (look.avatar == Look.CUSTOM) pics.avatar else null
            when {
                art != null -> ArtImage(art, Modifier.fillMaxSize())
                own != null -> Image(own, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else -> pics.face?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.None) }
            }
        }
    }
}

// little pictures of blocks, one character a block, set on the corners of the frame
private val FLAME = listOf("..r..", "..ro.", ".roo.", "royor", ".oyo.")
private val PETAL = listOf(".p.p.", "ppkpp", ".kyk.", "ppkpp", ".p.p.")
private val FLAKE = listOf("w.b.w", ".bwb.", "bwwwb", ".bwb.", "w.b.w")
private val GEM = listOf(".gg.", "gyyg", "gyog", ".oo.")
private val INK = mapOf('r' to Color(0xFFE23A4D), 'o' to Color(0xFFF08A3C), 'y' to Color(0xFFFFDC7A), 'p' to Color(0xFFF7A8C4), 'k' to Color(0xFFE2719B), 'w' to Color(0xFFF2FAFF), 'b' to Color(0xFF8FD3F2), 'g' to Color(0xFFE6B84A))

private fun DrawScope.blocks(art: List<String>, x: Float, y: Float, u: Float) {
    val x0 = x - art[0].length * u / 2; val y0 = y - art.size * u / 2
    art.forEachIndexed { j, row -> row.forEachIndexed { i, c -> INK[c]?.let { drawRect(it, Offset(x0 + i * u, y0 + j * u), Size(u * 1.04f, u * 1.04f)) } } }
}

/** The frame round a profile picture, in the profile's colour. */
private fun DrawScope.frame(kind: String, c: Color, r: Float) {
    if (kind == "none") return
    val s = size.minDimension; val w = s * 0.045f
    fun ring(colour: Color, width: Float, out: Float) =
        drawRoundRect(colour, Offset(-out, -out), Size(size.width + out * 2, size.height + out * 2), CornerRadius(r + out), style = Stroke(width))
    val u = s * 0.05f
    when (kind) {
        "line" -> ring(c, w, 0f)
        "ember" -> { ring(c, w * 0.8f, 0f); blocks(FLAME, 0f, size.height * 0.92f, u * 1.15f); blocks(FLAME, size.width, size.height * 0.92f, u * 1.15f); blocks(FLAME, size.width * 0.99f, size.height * 0.56f, u * 0.7f); blocks(FLAME, size.width * 0.01f, size.height * 0.6f, u * 0.6f) }
        "petals" -> { ring(c, w * 0.8f, 0f); blocks(PETAL, size.width * 0.04f, size.height * 0.05f, u * 1.1f); blocks(PETAL, size.width * 0.3f, -size.height * 0.01f, u * 0.65f); blocks(PETAL, size.width * 0.97f, size.height * 0.95f, u * 1.1f); blocks(PETAL, size.width, size.height * 0.68f, u * 0.65f) }
        "frost" -> { ring(c, w * 0.8f, 0f); blocks(FLAKE, size.width * 0.97f, size.height * 0.04f, u * 1.1f); blocks(FLAKE, size.width * 0.02f, size.height * 0.3f, u * 0.6f); blocks(FLAKE, size.width * 0.05f, size.height * 0.96f, u * 0.85f) }
        "gold" -> { ring(Color(0xFFB9822B), w * 1.7f, w * 0.2f); ring(Color(0xFFFFDC7A), w * 0.5f, w * 0.2f); for (x in listOf(0f, size.width)) for (y in listOf(0f, size.height)) blocks(GEM, x, y, u); drawCircle(c, w * 0.9f, Offset(size.width / 2, -w * 0.2f)) }
    }
}

/** One achievement's picture; one not earned yet is a dark shape of it. */
@Composable
internal fun BadgePicture(q: Quest, got: Boolean, modifier: Modifier) =
    if (got) ArtImage(q.art, modifier, ContentScale.Fit) else ArtImage(q.art, modifier, ContentScale.Fit, alpha = 0.22f)

/**
 * The top of a profile, yours or a friend's: the banner, the picture standing over its edge, name and
 * line about them, and the achievements they put on show.
 */
@Composable
internal fun ProfileHead(name: String, look: Look, pics: ProfilePictures, bannerHeight: Dp = 88.dp, picture: Dp = 84.dp, badges: Boolean = true, corner: @Composable RowScope.() -> Unit = {}, under: @Composable () -> Unit = {}) {
    Box(Modifier.fillMaxWidth()) {
        ProfileBanner(look.banner, pics.banner, Modifier.fillMaxWidth().height(bannerHeight), soft(14.dp))
        Row(Modifier.align(Alignment.TopEnd).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), content = corner)
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = bannerHeight - picture * 0.4f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Avatar(look, pics, picture, Modifier.semantics { contentDescription = "Picture: ${AVATAR_NAMES[look.avatar]}. Frame: ${FRAME_NAMES[look.frame]}" })
            Column(Modifier.weight(1f).padding(top = picture * 0.4f + 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    BasicText(name, style = Type.Title.copy(fontSize = 22.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.size(9.dp).clip(soft(3.dp)).background(lookColour(look)))
                }
                if (look.about.isNotEmpty()) BasicText(look.about, style = Type.Body.copy(color = Xc.Muted, lineHeight = 18.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                under()
            }
            val shown = look.shown.mapNotNull(Quests::find)
            if (badges && shown.isNotEmpty()) Row(Modifier.padding(top = picture * 0.4f + 6.dp, end = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                shown.forEach { q -> BadgePicture(q, true, Modifier.size(40.dp).semantics { contentDescription = q.title }) }
            }
        }
    }
}
