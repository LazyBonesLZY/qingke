package cn.lazzyy.qingke.data

import kotlin.test.Test
import kotlin.test.assertEquals

class LiveBackendPolicyTest {
    private fun s(
        rom: LiveRom,
        sdk: Int,
        promote: Boolean = false,
        protocol: Int = 0,
        focus: Boolean = false,
        approved: Boolean = false,
        island: Boolean = true,
        magicOs: Boolean = false,
        preferredStyle: String = LIVE_STYLE_AUTO,
    ) = LiveSignals(rom, sdk, promote, protocol, focus, approved, island, magicOs, preferredStyle)

    @Test fun android36PromotesOnlyWhenGranted() {
        assertEquals(LivePresentation.AOSP_PROMOTED, chooseLivePresentation(s(LiveRom.AOSP, 36, true)))
        assertEquals(LivePresentation.STANDARD, chooseLivePresentation(s(LiveRom.AOSP, 36, false)))
        assertEquals(LivePresentation.STANDARD, chooseLivePresentation(s(LiveRom.AOSP, 35, true)))
    }

    @Test fun colorOsUsesStandardAndroidApiNotPrivateExtras() {
        assertEquals(LivePresentation.COLOROS_FLUID, chooseLivePresentation(s(LiveRom.COLOROS, 36, true)))
        assertEquals(LivePresentation.STANDARD, chooseLivePresentation(s(LiveRom.COLOROS, 35)))
    }

    @Test fun honorMagicOsSelectsYoyoCapsule() {
        assertEquals(LivePresentation.HONOR_YOYO, chooseLivePresentation(s(LiveRom.HONOR, 36, promote = true, magicOs = true)))
        assertEquals(LivePresentation.HONOR_YOYO, chooseLivePresentation(s(LiveRom.HONOR, 35, promote = false, magicOs = true)))
        assertEquals(LivePresentation.STANDARD, chooseLivePresentation(s(LiveRom.HONOR, 35, promote = false, magicOs = false)))
    }

    @Test fun xiaomiNeverClaimsIslandFromRomNameAlone() {
        assertEquals(LivePresentation.STANDARD, chooseLivePresentation(s(LiveRom.HYPEROS, 35, protocol = 3)))
        assertEquals(LivePresentation.STANDARD, chooseLivePresentation(s(LiveRom.HYPEROS, 35, protocol = 3, focus = true)))
        assertEquals(LivePresentation.HYPEROS_FOCUS, chooseLivePresentation(s(LiveRom.HYPEROS, 35, protocol = 2, focus = true, approved = true)))
        assertEquals(LivePresentation.STANDARD, chooseLivePresentation(s(LiveRom.HYPEROS, 35, protocol = 3, approved = true)))
        assertEquals(LivePresentation.HYPEROS_ISLAND, chooseLivePresentation(s(LiveRom.HYPEROS, 35, protocol = 3, focus = true, approved = true)))
        assertEquals(LivePresentation.HYPEROS_FOCUS, chooseLivePresentation(s(LiveRom.HYPEROS, 35,
            protocol = 3, focus = true, approved = true, island = false)))
    }

    @Test fun hyperOsCanStillUseAospPromotedWhenAvailable() {
        assertEquals(LivePresentation.AOSP_PROMOTED, chooseLivePresentation(s(LiveRom.HYPEROS, 36, true)))
    }

    @Test fun userPreferredStyleIsRespectedWithSafeFallback() {
        assertEquals(
            LivePresentation.STANDARD,
            chooseLivePresentation(s(LiveRom.COLOROS, 36, promote = true, preferredStyle = LIVE_STYLE_STANDARD)),
        )
        assertEquals(
            LivePresentation.AOSP_PROMOTED,
            chooseLivePresentation(s(LiveRom.COLOROS, 36, promote = true, preferredStyle = LIVE_STYLE_NATIVE)),
        )
        assertEquals(
            LivePresentation.AOSP_PROMOTED,
            chooseLivePresentation(s(LiveRom.HYPEROS, 36, promote = true, approved = false, preferredStyle = LIVE_STYLE_ISLAND)),
        )
        assertEquals(
            LivePresentation.HONOR_YOYO,
            chooseLivePresentation(s(LiveRom.HONOR, 35, magicOs = true, preferredStyle = LIVE_STYLE_YOYO)),
        )
        assertEquals(
            LivePresentation.STANDARD,
            chooseLivePresentation(s(LiveRom.AOSP, 35, preferredStyle = LIVE_STYLE_FLUID)),
        )
    }
}
