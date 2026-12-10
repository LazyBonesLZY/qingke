package cn.lazzyy.qingke.data

/** Presentation is only a request: SystemUI decides whether a chip/capsule/island is shown. */
internal enum class LiveRom { AOSP, COLOROS, HONOR, HYPEROS }

internal enum class LivePresentation {
    STANDARD,
    AOSP_PROMOTED,
    COLOROS_FLUID,
    HONOR_YOYO,
    HYPEROS_FOCUS,
    HYPEROS_ISLAND,
}

internal data class LiveSignals(
    val rom: LiveRom,
    val sdk: Int,
    val canPromote: Boolean,
    val islandProtocol: Int,
    val focusGranted: Boolean,
    /** True only after a Xiaomi-approved business ID is configured in the manifest. */
    val islandApproved: Boolean,
    val islandSupported: Boolean = false,
    val magicOs: Boolean = false,
    val preferredStyle: String = LIVE_STYLE_AUTO,
)

internal fun chooseLivePresentation(v: LiveSignals): LivePresentation {
    val hyperOsReady = v.rom == LiveRom.HYPEROS && v.islandProtocol > 0 && v.focusGranted && v.islandApproved
    val hyperOsMode = if (v.islandProtocol >= 3 && v.islandSupported) {
        LivePresentation.HYPEROS_ISLAND
    } else {
        LivePresentation.HYPEROS_FOCUS
    }
    val nativePromoted = v.sdk >= 36 && v.canPromote
    val honorReady = v.rom == LiveRom.HONOR && (nativePromoted || v.magicOs)

    return when (v.preferredStyle) {
        LIVE_STYLE_STANDARD -> LivePresentation.STANDARD
        LIVE_STYLE_NATIVE -> if (nativePromoted) LivePresentation.AOSP_PROMOTED else LivePresentation.STANDARD
        LIVE_STYLE_FLUID -> if (nativePromoted) LivePresentation.COLOROS_FLUID else LivePresentation.STANDARD
        LIVE_STYLE_YOYO -> when {
            honorReady || nativePromoted -> LivePresentation.HONOR_YOYO
            else -> LivePresentation.STANDARD
        }
        LIVE_STYLE_ISLAND -> when {
            hyperOsReady -> hyperOsMode
            nativePromoted -> LivePresentation.AOSP_PROMOTED
            else -> LivePresentation.STANDARD
        }
        else -> when {
            hyperOsReady -> hyperOsMode
            nativePromoted && v.rom == LiveRom.COLOROS -> LivePresentation.COLOROS_FLUID
            honorReady -> LivePresentation.HONOR_YOYO
            nativePromoted -> LivePresentation.AOSP_PROMOTED
            else -> LivePresentation.STANDARD
        }
    }
}
