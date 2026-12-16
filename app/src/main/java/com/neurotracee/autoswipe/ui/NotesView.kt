package com.neurotracee.autoswipe.ui

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.neurotracee.autoswipe.ReleaseNotes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 更新弹窗里的「图文说明」渲染层。
 *
 * 发布正文里的图片 / 动图（GIF）在这里真正加载出来并播放，而不是只留一个链接：
 * - 下载：HttpURLConnection 直连发布页里写的图片地址（我们自己仓库的 raw 图），
 *   只接受 http(s)，限 8 MB，超时 8 / 15 秒；
 * - 解码：Android 9+ 走 ImageDecoder，GIF 解成 AnimatedImageDrawable 自动循环播放；
 *   Android 8 退化成静态首帧；
 * - 缓存：内存里留最近 8 张，左右翻版本再翻回来不重复下载；
 * - 加载失败或不是图片：显示一块占位说明，点一下用浏览器打开原链接，绝不留白。
 */
private class DecodedNoteImage(
    val drawable: Drawable,
    val width: Int,
    val height: Int,
    val animated: Boolean
)

private object NoteImageCache {
    private val map = object : LinkedHashMap<String, DecodedNoteImage>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DecodedNoteImage>?): Boolean =
            size > 8
    }

    @Synchronized
    fun get(url: String): DecodedNoteImage? = map[url]

    @Synchronized
    fun put(url: String, img: DecodedNoteImage) {
        map[url] = img
    }
}

private sealed interface NoteImgState {
    data object Loading : NoteImgState
    data object Failed : NoteImgState
    data class Ok(val image: DecodedNoteImage) : NoteImgState
}

private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024

private fun fetchImageBytes(url: String): ByteArray {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 8000
    conn.readTimeout = 15000
    conn.instanceFollowRedirects = true
    conn.setRequestProperty("User-Agent", "AutoSwipe-Android")
    conn.setRequestProperty("Accept", "image/*,*/*;q=0.8")
    try {
        val code = conn.responseCode
        if (code !in 200..299) throw RuntimeException("HTTP $code")
        conn.inputStream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > MAX_IMAGE_BYTES) throw RuntimeException("image too large")
                out.write(buf, 0, n)
            }
            return out.toByteArray()
        }
    } finally {
        conn.disconnect()
    }
}

private fun decodeImage(ctx: android.content.Context, bytes: ByteArray): DecodedNoteImage? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val d = ImageDecoder.decodeDrawable(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes)))
        val w = d.intrinsicWidth.takeIf { it > 0 } ?: 1
        val h = d.intrinsicHeight.takeIf { it > 0 } ?: 1
        return DecodedNoteImage(d, w, h, d is AnimatedImageDrawable)
    }
    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val d = BitmapDrawable(ctx.resources, bmp)
    return DecodedNoteImage(d, bmp.width.coerceAtLeast(1), bmp.height.coerceAtLeast(1), false)
}

/** 行内格式：`**粗体**` 与 `` `代码` ``，其余原样 */
@Composable
private fun inlineMd(src: String, color: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < src.length) {
        when {
            src.startsWith("**", i) -> {
                val end = src.indexOf("**", i + 2)
                if (end > i) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = color)) {
                        append(src.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(src[i]); i++
                }
            }
            src[i] == '`' -> {
                val end = src.indexOf('`', i + 1)
                if (end > i) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            color = BrandBlue
                        )
                    ) { append(src.substring(i + 1, end)) }
                    i = end + 1
                } else {
                    append(src[i]); i++
                }
            }
            else -> { append(src[i]); i++ }
        }
    }
}

/**
 * 把解析好的正文块画出来。标题分级、条目带圆点、小字居中、图片按 width% 缩放居中。
 */
@Composable
internal fun RichNotesBody(blocks: List<ReleaseNotes.Block>, accent: Color) {
    val body = MaterialTheme.colorScheme.onSurfaceVariant
    val strong = MaterialTheme.colorScheme.onSurface
    Column(Modifier.fillMaxWidth()) {
        blocks.forEachIndexed { idx, b ->
            when (b) {
                is ReleaseNotes.Block.Heading -> {
                    if (idx > 0) Spacer(Modifier.height(7.dp))
                    Text(
                        inlineMd(b.text, strong),
                        fontSize = when (b.level) {
                            1 -> 13.5.sp
                            2 -> 12.5.sp
                            else -> 12.sp
                        },
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = strong
                    )
                }
                is ReleaseNotes.Block.Para -> {
                    if (b.quote) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Box(
                                Modifier
                                    .width(3.dp)
                                    .height(20.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accent.copy(alpha = 0.55f))
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                inlineMd(b.text, strong),
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = strong
                            )
                        }
                    } else {
                        Text(
                            inlineMd(b.text, body),
                            fontSize = 11.5.sp,
                            lineHeight = 17.5.sp,
                            color = body,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
                is ReleaseNotes.Block.Bullet -> {
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text("•", fontSize = 11.5.sp, lineHeight = 17.5.sp, color = accent)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            inlineMd(b.text, body),
                            fontSize = 11.5.sp,
                            lineHeight = 17.5.sp,
                            color = body
                        )
                    }
                }
                is ReleaseNotes.Block.Caption -> {
                    Text(
                        inlineMd(b.text, body),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        color = body.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                }
                is ReleaseNotes.Block.Image -> {
                    Spacer(Modifier.height(3.dp))
                    NoteImage(url = b.url, alt = b.alt, widthPct = b.widthPct, accent = accent)
                }
            }
        }
    }
}

@Composable
private fun NoteImage(url: String, alt: String, widthPct: Int, accent: Color) {
    val ctx = LocalContext.current
    var state by remember(url) { mutableStateOf<NoteImgState>(NoteImgState.Loading) }
    LaunchedEffect(url) {
        val cached = NoteImageCache.get(url)
        if (cached != null) {
            state = NoteImgState.Ok(cached)
            return@LaunchedEffect
        }
        state = withContext(Dispatchers.IO) {
            try {
                val decoded = decodeImage(ctx, fetchImageBytes(url))
                if (decoded != null) {
                    NoteImageCache.put(url, decoded)
                    NoteImgState.Ok(decoded)
                } else {
                    NoteImgState.Failed
                }
            } catch (e: Exception) {
                NoteImgState.Failed
            }
        }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        when (val s = state) {
            is NoteImgState.Loading -> NoteImagePlaceholder(
                text = tr("图片加载中…", "Loading image…"),
                accent = accent,
                onClick = { openUrlInBrowser(ctx, url) }
            )
            is NoteImgState.Failed -> NoteImagePlaceholder(
                text = tr("图片没加载出来，点这里在浏览器里看", "Image did not load — tap to open it in a browser"),
                accent = accent,
                onClick = { openUrlInBrowser(ctx, url) }
            )
            is NoteImgState.Ok -> {
                // 宽高比封在 0.3–4 之间：再瘦再长的图也不至于把弹窗撑变形
                val ratio = (s.image.width.toFloat() / s.image.height.toFloat()).coerceIn(0.3f, 4f)
                AndroidView(
                    factory = { c ->
                        ImageView(c).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            adjustViewBounds = true
                        }
                    },
                    update = { iv ->
                        iv.setImageDrawable(s.image.drawable)
                        iv.contentDescription = alt.ifBlank { "release note image" }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                            s.image.drawable is AnimatedImageDrawable
                        ) {
                            (s.image.drawable as AnimatedImageDrawable).start()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth(widthPct / 100f)
                        .aspectRatio(ratio)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { openUrlInBrowser(ctx, url) }
                )
            }
        }
    }
}

@Composable
private fun NoteImagePlaceholder(text: String, accent: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.06f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 10.5.sp,
            lineHeight = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}