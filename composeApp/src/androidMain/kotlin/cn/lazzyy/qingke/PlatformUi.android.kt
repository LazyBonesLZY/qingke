package cn.lazzyy.qingke

import android.app.Activity
import android.app.WallpaperManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cn.lazzyy.qingke.data.BACKGROUND_WALLPAPER
import cn.lazzyy.qingke.data.ignoreRequestFailure
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun QingkeBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

@Composable
actual fun ApplySystemBars() {
    val view = LocalView.current
    val surface = LocalQingkeOpaqueSurface.current
    val dark = LocalQingkeDark.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        window.decorView.setBackgroundColor(surface.toArgb())
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

@Composable
actual fun QingkeBackgroundPickerButton(
    label: String,
    onPicked: (String) -> Unit,
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            ignoreRequestFailure {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            onPicked(uri.toString())
        }
    }
    QingkeTextButton(text = label, onClick = { launcher.launch(arrayOf("image/*")) }, primary = true)
}

@Composable
actual fun rememberQingkeBackgroundImage(source: String): ImageBitmap? {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isForeground = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // 仅在前台可见时监控壁纸变化；切到后台立刻取消 20s 轮询，杜绝后台反复解码 16MB 壁纸位图。
    var tick by remember { mutableIntStateOf(0) }
    var lastKnownWallpaperId by remember { mutableIntStateOf(Int.MIN_VALUE) }
    LaunchedEffect(source, isForeground) {
        if (source != BACKGROUND_WALLPAPER || !isForeground) return@LaunchedEffect
        val currentId = withContext(Dispatchers.IO) { wallpaperId(context) }
        val live = withContext(Dispatchers.IO) { isLiveWallpaper(context) }
        if (lastKnownWallpaperId != Int.MIN_VALUE && (currentId < 0 || currentId != lastKnownWallpaperId || live)) {
            tick++
        }
        lastKnownWallpaperId = currentId
        while (true) {
            delay(20_000)
            val id = withContext(Dispatchers.IO) { wallpaperId(context) }
            val liveNow = withContext(Dispatchers.IO) { isLiveWallpaper(context) }
            if (id < 0 || id != lastKnownWallpaperId || liveNow) {
                lastKnownWallpaperId = id
                tick++
            }
        }
    }
    // 记录与当前 source 绑定的解码结果：同一 source 轮询刷新时保留旧图不闪烁，
    // 切换模式或更换 URI 时当帧立即返回 null，消除 1 帧旧图残留闪烁。
    var loaded by remember { mutableStateOf<Pair<String, ImageBitmap?>?>(null) }
    LaunchedEffect(source, tick) {
        if (source.isBlank()) {
            loaded = null
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.IO) { loadBackground(context, source) }
        loaded = source to decoded
    }
    return if (source.isBlank()) null else loaded?.takeIf { it.first == source }?.second
}

@Composable
actual fun rememberQingkeAvatarPicker(onPicked: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val callback by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val savedPath = withContext(Dispatchers.IO) { saveCroppedAvatar(context, uri) }
            if (!savedPath.isNullOrBlank()) callback(savedPath)
        }
    }
    return {
        ignoreRequestFailure { launcher.launch(arrayOf("image/*")) }
    }
}

@Composable
actual fun rememberQingkeAvatarImage(source: String): ImageBitmap? {
    val context = LocalContext.current
    var loaded by remember { mutableStateOf<Pair<String, ImageBitmap?>?>(null) }
    LaunchedEffect(source) {
        if (source.isBlank()) {
            loaded = null
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.IO) { loadAvatarBitmap(context, source)?.asImageBitmap() }
        loaded = source to decoded
    }
    return if (source.isBlank()) null else loaded?.takeIf { it.first == source }?.second
}

private const val MAX_BITMAP_SIDE = 2048
private const val MAX_BITMAP_PIXELS = 4_194_304L
private const val MAX_HWUI_BITMAP_BYTES = 32 * 1024 * 1024

private fun saveCroppedAvatar(context: android.content.Context, uri: Uri): String? = runCatching {
    val raw = decodeSampled(context, uri, maxSide = 640) ?: return@runCatching null
    val side = minOf(raw.width, raw.height).coerceAtLeast(1)
    val left = (raw.width - side) / 2
    val top = (raw.height - side) / 2
    val square = Bitmap.createBitmap(raw, left, top, side, side)
    val targetSide = minOf(side, 320)
    val scaled = if (side > targetSide) {
        Bitmap.createScaledBitmap(square, targetSide, targetSide, true)
    } else {
        square
    }
    if (square !== raw && square !== scaled) square.recycle()
    if (raw !== scaled) raw.recycle()
    val dir = File(context.filesDir, "avatars").apply { mkdirs() }
    val outFile = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
    outFile.outputStream().use { out ->
        scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
    }
    scaled.recycle()
    // 清理旧头像文件，避免私有目录堆积
    dir.listFiles()?.filter { it.name != outFile.name }?.forEach { ignoreRequestFailure { it.delete() } }
    outFile.absolutePath
}.getOrNull()

private fun loadAvatarBitmap(context: android.content.Context, source: String): Bitmap? = runCatching {
    val file = File(source)
    if (file.isFile) {
        decodeSampledFile(file, maxSide = 384)
    } else {
        decodeSampled(context, Uri.parse(source), maxSide = 384)
    }
}.getOrNull()

private fun loadBackground(context: android.content.Context, source: String): ImageBitmap? =
    try {
        val bitmap = when (source) {
            BACKGROUND_WALLPAPER -> wallpaperBitmap(context)
            else -> decodeSampled(context, Uri.parse(source))
        }
        bitmap?.takeIf { isSafeHardwareBitmap(it) }?.asImageBitmap()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        // 捕获包含 OutOfMemoryError 在内的解码异常，回退纯色表面避免启动死循环
        null
    }

private fun isSafeHardwareBitmap(bitmap: Bitmap): Boolean =
    !bitmap.isRecycled &&
        bitmap.width in 1..MAX_BITMAP_SIDE &&
        bitmap.height in 1..MAX_BITMAP_SIDE &&
        bitmap.width.toLong() * bitmap.height.toLong() <= MAX_BITMAP_PIXELS &&
        bitmap.byteCount <= MAX_HWUI_BITMAP_BYTES

private fun computeInitialSampleSize(
    outWidth: Int,
    outHeight: Int,
    needShort: Int,
    needLong: Int,
    maxSide: Int,
    maxPixels: Long,
): Int {
    val haveShort = minOf(outWidth, outHeight).coerceAtLeast(1)
    val haveLong = maxOf(outWidth, outHeight).coerceAtLeast(1)
    var sample = 1
    while (haveShort / (sample * 2) >= needShort && haveLong / (sample * 2) >= needLong) {
        sample *= 2
    }
    // 同时约束单边上限与总像素上限（||），彻底根除长截图（如 1080×25000）短边短路致 inSampleSize=1 触发 HWUI/OOM 崩溃。
    // 预解码放宽至 2× 再做精确二次缩放，兼顾普通高分屏壁纸清晰度与峰值内存安全。
    val preMaxSide = maxSide * 2
    val preMaxPixels = maxPixels * 2
    while (
        (haveLong / sample) > preMaxSide ||
        (haveShort.toLong() / sample) * (haveLong.toLong() / sample) > preMaxPixels
    ) {
        if (sample >= 1024) break
        sample *= 2
    }
    return sample
}

private fun finalizeBoundedBitmap(
    decoded: Bitmap,
    orientation: Int,
    maxSide: Int,
    maxPixels: Long,
): Bitmap? {
    val w = decoded.width
    val h = decoded.height
    if (w <= 0 || h <= 0) {
        decoded.recycle()
        return null
    }
    val pixels = w.toLong() * h.toLong()
    val needsScale = maxOf(w, h) > maxSide || pixels > maxPixels
    val needsTransform = orientation != ExifInterface.ORIENTATION_NORMAL &&
        orientation != ExifInterface.ORIENTATION_UNDEFINED
    if (!needsScale && !needsTransform) {
        if (isSafeHardwareBitmap(decoded)) return decoded
        decoded.recycle()
        return null
    }
    var working = decoded
    if (needsScale) {
        val scaleBySide = if (maxOf(w, h) > maxSide) maxSide.toDouble() / maxOf(w, h).toDouble() else 1.0
        val scaleByPixels = if (pixels > maxPixels) sqrt(maxPixels.toDouble() / pixels.toDouble()) else 1.0
        val scale = minOf(scaleBySide, scaleByPixels, 1.0)
        val targetW = floor(w * scale).toInt().coerceIn(1, maxSide)
        val targetH = floor(h * scale).toInt().coerceIn(1, maxSide)
        val scaled = try {
            Bitmap.createScaledBitmap(working, targetW, targetH, true)
        } catch (_: Throwable) {
            working.recycle()
            return null
        }
        if (scaled !== working) working.recycle()
        working = scaled
    }
    if (!needsTransform) {
        if (isSafeHardwareBitmap(working)) return working
        working.recycle()
        return null
    }
    val matrix = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
        }
    }
    return try {
        val transformed = Bitmap.createBitmap(working, 0, 0, working.width, working.height, matrix, true)
        if (transformed !== working) working.recycle()
        if (isSafeHardwareBitmap(transformed)) {
            transformed
        } else {
            transformed.recycle()
            null
        }
    } catch (_: Throwable) {
        if (isSafeHardwareBitmap(working)) {
            working
        } else {
            working.recycle()
            null
        }
    }
}

private fun decodeSampledFile(file: File, maxSide: Int): Bitmap? {
    val limitSide = maxSide.coerceIn(1, MAX_BITMAP_SIDE)
    val limitPixels = minOf(MAX_BITMAP_PIXELS, limitSide.toLong() * limitSide.toLong())
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val sample = computeInitialSampleSize(
        outWidth = bounds.outWidth,
        outHeight = bounds.outHeight,
        needShort = limitSide,
        needLong = limitSide,
        maxSide = limitSide,
        maxPixels = limitPixels,
    )
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = try {
        BitmapFactory.decodeFile(file.absolutePath, options)
    } catch (_: OutOfMemoryError) {
        options.inSampleSize = (sample * 2).coerceAtMost(1024)
        runCatching { BitmapFactory.decodeFile(file.absolutePath, options) }.getOrNull()
    } ?: return null
    val orientation = runCatching {
        ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    return finalizeBoundedBitmap(decoded, orientation, limitSide, limitPixels)
}

/**
 * 相册原图/长截图常有千万级像素或超长单边，原样解码会触发 OOM 或 HWUI 纹理超限崩溃死循环。
 * 先按屏幕尺寸与单边/总像素双重上限降采样（2 的幂），再在 EXIF 旋转的同时精确二次缩放封顶。
 */
private fun decodeSampled(context: android.content.Context, uri: Uri, maxSide: Int? = null): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val limitSide = (maxSide ?: MAX_BITMAP_SIDE).coerceIn(1, MAX_BITMAP_SIDE)
    val limitPixels = minOf(MAX_BITMAP_PIXELS, limitSide.toLong() * limitSide.toLong())
    val metrics = context.resources.displayMetrics
    val needShort = (maxSide ?: minOf(metrics.widthPixels, metrics.heightPixels)).coerceIn(1, limitSide)
    val needLong = (maxSide ?: maxOf(metrics.widthPixels, metrics.heightPixels)).coerceIn(1, limitSide)
    val sample = computeInitialSampleSize(
        outWidth = bounds.outWidth,
        outHeight = bounds.outHeight,
        needShort = needShort,
        needLong = needLong,
        maxSide = limitSide,
        maxPixels = limitPixels,
    )
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = try {
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    } catch (_: OutOfMemoryError) {
        options.inSampleSize = (sample * 2).coerceAtMost(1024)
        runCatching {
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }.getOrNull()
    } ?: return null

    val orientation = runCatching {
        resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
    return finalizeBoundedBitmap(decoded, orientation, limitSide, limitPixels)
}

private fun wallpaperId(context: android.content.Context): Int =
    runCatching {
        WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_SYSTEM)
    }.getOrDefault(-1)

private fun isLiveWallpaper(context: android.content.Context): Boolean =
    runCatching { WallpaperManager.getInstance(context).wallpaperInfo != null }.getOrDefault(false)

private fun wallpaperBitmap(context: android.content.Context): Bitmap? {
    val manager = WallpaperManager.getInstance(context)
    // 1) 常规 drawable（静态壁纸走这里最快）。
    // 2) live wallpaper 的 drawable 往往取不到或画出来是空的，退到 peekDrawable / fastDrawable。
    // 3) 再不行用 getBitmap() —— WallpaperService 会把当前帧缓存下来。
    val candidates = sequenceOf(
        { runCatching { manager.drawable }.getOrNull() },
        { runCatching { manager.peekDrawable() }.getOrNull() },
        { runCatching { manager.fastDrawable }.getOrNull() },
        { runCatching { manager.builtInDrawable }.getOrNull() },
    )
    for (fetch in candidates) {
        val drawable = fetch() ?: continue
        val bitmap = runCatching { drawableToBitmap(drawable) }.getOrNull() ?: continue
        if (bitmapHasPixels(bitmap)) return bitmap
        // 丢弃的全透明临时位图立刻回收，避免每轮泄露高达 16MB 原生内存。
        bitmap.recycle()
    }
    // getBitmap() 不在公开 SDK 里（@SystemApi），编译期解析不到，只能反射调；失败就当没有。
    val raw = runCatching {
        WallpaperManager::class.java.getMethod("getBitmap").invoke(manager) as? Bitmap
    }.getOrNull() ?: return null
    if (isSafeHardwareBitmap(raw)) return raw
    val scale = minOf(
        MAX_BITMAP_SIDE.toDouble() / maxOf(raw.width, raw.height).coerceAtLeast(1).toDouble(),
        sqrt(MAX_BITMAP_PIXELS.toDouble() / (raw.width.toLong() * raw.height.toLong()).coerceAtLeast(1L).toDouble()),
        1.0,
    )
    val dw = floor(raw.width * scale).toInt().coerceIn(1, MAX_BITMAP_SIDE)
    val dh = floor(raw.height * scale).toInt().coerceIn(1, MAX_BITMAP_SIDE)
    return runCatching { Bitmap.createScaledBitmap(raw, dw, dh, true) }.getOrNull()
}

private fun drawableToBitmap(drawable: android.graphics.drawable.Drawable): Bitmap? {
    val w = drawable.intrinsicWidth.coerceAtLeast(1)
    val h = drawable.intrinsicHeight.coerceAtLeast(1)
    if (w <= 1 && h <= 1) return null
    val scaleBySide = if (maxOf(w, h) > MAX_BITMAP_SIDE) MAX_BITMAP_SIDE.toDouble() / maxOf(w, h).toDouble() else 1.0
    val pixels = w.toLong() * h.toLong()
    val scaleByPixels = if (pixels > MAX_BITMAP_PIXELS) sqrt(MAX_BITMAP_PIXELS.toDouble() / pixels.toDouble()) else 1.0
    val scale = minOf(scaleBySide, scaleByPixels, 1.0)
    val dw = floor(w * scale).toInt().coerceIn(1, MAX_BITMAP_SIDE)
    val dh = floor(h * scale).toInt().coerceIn(1, MAX_BITMAP_SIDE)
    val bitmap = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, dw, dh)
    drawable.draw(canvas)
    return bitmap
}

private fun bitmapHasPixels(bitmap: Bitmap): Boolean {
    // 采样中心与四象限，避免单点透明误判同时快速剔除全透明动态壁纸帧。
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return false
    val xs = intArrayOf(w / 2, w / 4, (w * 3) / 4, w / 4, (w * 3) / 4)
    val ys = intArrayOf(h / 2, h / 4, h / 4, (h * 3) / 4, (h * 3) / 4)
    for (i in xs.indices) {
        if (bitmap.getPixel(xs[i].coerceIn(0, w - 1), ys[i].coerceIn(0, h - 1)) ushr 24 != 0) {
            return true
        }
    }
    return false
}

@Composable
actual fun QingkeOnResume(onResume: () -> Unit) {
    val current by rememberUpdatedState(onResume)
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) current()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

private const val MAX_IMPORT_BYTES = 5 * 1024 * 1024
private val pendingExportMemory = ConcurrentHashMap<String, String>()

private fun pendingExportFile(context: android.content.Context, token: String): File =
    File(context.cacheDir, "qingke_export_$token.tmp")

private fun stagePendingExport(context: android.content.Context, token: String, content: String) {
    pendingExportMemory[token] = content
    ignoreRequestFailure {
        pendingExportFile(context, token).writeText(content, Charsets.UTF_8)
    }
}

private fun consumePendingExport(context: android.content.Context, token: String): String? {
    val file = pendingExportFile(context, token)
    val inMemory = pendingExportMemory.remove(token)
    if (inMemory != null) {
        ignoreRequestFailure { file.delete() }
        return inMemory
    }
    val fromDisk = runCatching {
        if (file.isFile) file.readText(Charsets.UTF_8) else null
    }.getOrNull()
    ignoreRequestFailure { file.delete() }
    return fromDisk
}

private fun discardPendingExport(context: android.content.Context, token: String) {
    pendingExportMemory.remove(token)
    ignoreRequestFailure { pendingExportFile(context, token).delete() }
}

@Composable
actual fun rememberTextFileExporter(
    mimeType: String,
    extension: String,
    onResult: (Boolean, String) -> Unit,
): (suggestedFileName: String, content: String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val callback by rememberUpdatedState(onResult)
    // 仅把轻量 token 放进 rememberSaveable（避开 Bundle 大小限制），正文同时缓存在进程内存与缓存临时文件，
    // 即使 SAF 选择器期间发生屏幕旋转、深浅色切换或进程重建也不会丢失正文或静默留下 0 字节空文件。
    var pendingToken by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(mimeType),
    ) { uri: Uri? ->
        val token = pendingToken
        pendingToken = null
        if (uri == null) {
            if (token != null) {
                scope.launch(Dispatchers.IO) { discardPendingExport(context, token) }
            }
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                val data = token?.let { consumePendingExport(context, it) }
                if (data == null) {
                    ignoreRequestFailure { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                    Result.failure(IllegalStateException("导出内容已失效，请重新导出"))
                } else {
                    runCatching {
                        val stream = context.contentResolver.openOutputStream(uri, "wt")
                            ?: error("无法写入所选文件")
                        stream.use { it.write(data.toByteArray(Charsets.UTF_8)) }
                    }
                }
            }
            outcome.onSuccess { callback(true, "文件已保存") }
                .onFailure { callback(false, it.message ?: "保存失败") }
        }
    }
    return { suggestedFileName, content ->
        val cleanName = if (suggestedFileName.endsWith(".$extension", ignoreCase = true)) {
            suggestedFileName
        } else {
            "$suggestedFileName.$extension"
        }
        pendingToken?.let { old -> discardPendingExport(context, old) }
        val token = UUID.randomUUID().toString()
        stagePendingExport(context, token, content)
        pendingToken = token
        try {
            launcher.launch(cleanName)
        } catch (_: Throwable) {
            pendingToken = null
            discardPendingExport(context, token)
            callback(false, "无法打开系统文件选择器")
        }
    }
}

@Composable
actual fun rememberTextFileImporter(
    mimeTypes: Array<String>,
    extensions: List<String>,
    onLoaded: (Result<String>) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val callback by rememberUpdatedState(onLoaded)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: error("无法读取所选文件")
                    stream.use { input ->
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val read = input.read(buf)
                            if (read < 0) break
                            total += read
                            require(total <= MAX_IMPORT_BYTES) { "文件过大（超过 5 MB）" }
                            out.write(buf, 0, read)
                        }
                        out.toByteArray().toString(Charsets.UTF_8)
                    }
                }
            }
            callback(outcome)
        }
    }
    return {
        try {
            launcher.launch(mimeTypes)
        } catch (error: Throwable) {
            callback(Result.failure(IllegalStateException("无法打开系统文件选择器", error)))
        }
    }
}

