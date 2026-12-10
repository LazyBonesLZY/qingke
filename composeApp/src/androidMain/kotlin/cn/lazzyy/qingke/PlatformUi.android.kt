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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import cn.lazzyy.qingke.data.BACKGROUND_WALLPAPER
import cn.lazzyy.qingke.data.ignoreRequestFailure
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import androidx.core.view.WindowCompat
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
actual fun QingkeBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

@Composable
actual fun ApplySystemBars() {
    val view = LocalView.current
    val surface = MiuixTheme.colorScheme.surface.copy(alpha = 1f)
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
    Button(onClick = { launcher.launch(arrayOf("image/*")) }) {
        Text(label)
    }
}

@Composable
actual fun rememberQingkeBackgroundImage(source: String): ImageBitmap? {
    val context = LocalContext.current
    // source 变了要重读；壁纸还得盯着换没换（换壁纸/深潜/live wallpaper 都可能滞后）。
    // 静态壁纸只在 id 变了时重读，以前每 20s 在主线程把整张壁纸重画一遍。
    // 动态壁纸 id 不变但画面会变，拿不到 id 的机型也一样，这两种仍按 20s 重读。
    var tick by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(source) {
        if (source != BACKGROUND_WALLPAPER) return@LaunchedEffect
        var lastId = wallpaperId(context)
        while (true) {
            kotlinx.coroutines.delay(20_000)
            val id = wallpaperId(context)
            if (id < 0 || id != lastId || isLiveWallpaper(context)) {
                lastId = id
                tick++
            }
        }
    }
    // 解码放到 IO 线程：相册原图、整屏壁纸在主线程解要卡好几帧。重读期间先留着旧图。
    val image by androidx.compose.runtime.produceState<ImageBitmap?>(null, source, tick) {
        value = if (source.isBlank()) {
            null
        } else {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadBackground(context, source) }
        }
    }
    return image
}

@Composable
actual fun rememberQingkeAvatarPicker(onPicked: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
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
    val image by androidx.compose.runtime.produceState<ImageBitmap?>(null, source) {
        value = if (source.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) { loadAvatarBitmap(context, source)?.asImageBitmap() }
        }
    }
    return image
}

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
    val dir = java.io.File(context.filesDir, "avatars").apply { mkdirs() }
    val outFile = java.io.File(dir, "avatar_${System.currentTimeMillis()}.jpg")
    outFile.outputStream().use { out ->
        scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
    }
    scaled.recycle()
    // 清理旧头像文件，避免私有目录堆积
    dir.listFiles()?.filter { it.name != outFile.name }?.forEach { ignoreRequestFailure { it.delete() } }
    outFile.absolutePath
}.getOrNull()

private fun loadAvatarBitmap(context: android.content.Context, source: String): Bitmap? = runCatching {
    val file = java.io.File(source)
    if (file.isFile) {
        BitmapFactory.decodeFile(file.absolutePath)
    } else {
        decodeSampled(context, Uri.parse(source), maxSide = 384)
    }
}.getOrNull()

private fun loadBackground(context: android.content.Context, source: String): ImageBitmap? =
    runCatching {
        val bitmap = when (source) {
            BACKGROUND_WALLPAPER -> wallpaperBitmap(context)
            else -> decodeSampled(context, Uri.parse(source))
        } ?: return@runCatching null
        bitmap.asImageBitmap()
    }.getOrNull()

/**
 * 相册原图常有一两千万像素，原样解出来是几十 MB 的位图，老机器直接 OOM。
 * 按屏幕降采样（2 的幂），解出来仍然盖得满整屏，横竖屏都够。
 */
private fun decodeSampled(context: android.content.Context, uri: Uri, maxSide: Int? = null): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val metrics = context.resources.displayMetrics
    val needShort = (maxSide ?: minOf(metrics.widthPixels, metrics.heightPixels)).coerceAtLeast(1)
    val needLong = (maxSide ?: maxOf(metrics.widthPixels, metrics.heightPixels)).coerceAtLeast(1)
    val haveShort = minOf(bounds.outWidth, bounds.outHeight)
    val haveLong = maxOf(bounds.outWidth, bounds.outHeight)
    var sample = 1
    while (haveShort / (sample * 2) >= needShort && haveLong / (sample * 2) >= needLong) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: return null
    val orientation = runCatching {
        resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
    val matrix = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
            else -> return decoded
        }
    }
    return runCatching {
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) decoded.recycle()
        rotated
    }.getOrDefault(decoded)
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
    }
    // getBitmap() 不在公开 SDK 里（@SystemApi），编译期解析不到，只能反射调；失败就当没有。
    return runCatching {
        WallpaperManager::class.java.getMethod("getBitmap").invoke(manager) as? Bitmap
    }.getOrNull()
}

private fun drawableToBitmap(drawable: android.graphics.drawable.Drawable): Bitmap? {
    val w = drawable.intrinsicWidth.coerceAtLeast(1)
    val h = drawable.intrinsicHeight.coerceAtLeast(1)
    if (w <= 1 && h <= 1) return null
    val max = 2048f
    val scale = if (w > max || h > max) (max / maxOf(w, h)) else 1f
    val dw = (w * scale).toInt().coerceAtLeast(1)
    val dh = (h * scale).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, dw, dh)
    drawable.draw(canvas)
    return bitmap
}

private fun bitmapHasPixels(bitmap: Bitmap): Boolean {
    // 采一个点看是不是全透明——有些 live wallpaper 会画出一帧全透明的 drawable。
    val x = bitmap.width / 2
    val y = bitmap.height / 2
    return bitmap.getPixel(x, y) ushr 24 != 0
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

@Composable
actual fun rememberTextFileExporter(
    mimeType: String,
    extension: String,
    onResult: (Boolean, String) -> Unit,
): (suggestedFileName: String, content: String) -> Unit {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val callback by rememberUpdatedState(onResult)
    var pendingContent by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(mimeType),
    ) { uri: Uri? ->
        val data = pendingContent
        pendingContent = null
        if (uri == null || data == null) return@rememberLauncherForActivityResult
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openOutputStream(uri, "wt")
                        ?: error("无法写入所选文件")
                    stream.use { it.write(data.toByteArray(Charsets.UTF_8)) }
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
        pendingContent = content
        try {
            launcher.launch(cleanName)
        } catch (_: Throwable) {
            pendingContent = null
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
    val scope = androidx.compose.runtime.rememberCoroutineScope()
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

