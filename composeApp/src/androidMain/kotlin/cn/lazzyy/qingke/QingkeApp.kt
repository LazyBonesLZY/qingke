package cn.lazzyy.qingke

import android.app.Application
import android.app.WallpaperManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import cn.lazzyy.qingke.data.ignoreRequestFailure
import cn.lazzyy.qingke.data.readSnapshotStore
import cn.lazzyy.qingke.widget.QingkeWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class QingkeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        app = this
        registerWallpaperColorObserver()
    }

    private fun registerWallpaperColorObserver() {
        if (Build.VERSION.SDK_INT < 31) return
        ignoreRequestFailure {
            val wm = WallpaperManager.getInstance(this)
            wm.addOnColorsChangedListener(
                { _, which ->
                    if ((which and WallpaperManager.FLAG_SYSTEM) == 0) return@addOnColorsChangedListener
                    if (readSnapshotStore()?.settings?.useMonet == true) {
                        CoroutineScope(Dispatchers.Default).launch {
                            ignoreRequestFailure { QingkeWidgets.refreshAll(applicationContext) }
                        }
                    }
                },
                Handler(Looper.getMainLooper()),
            )
        }
    }

    companion object {
        lateinit var app: QingkeApp
            private set

        fun ready(): Boolean = this::app.isInitialized
    }
}
