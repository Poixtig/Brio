package com.poixtig.brio

import com.poixtig.brio.data.api.BiliPlayerExtras
import com.poixtig.brio.data.api.BiliSubtitleCue
import com.poixtig.brio.data.api.BiliWbiSigner
import com.poixtig.brio.diag.BrioDiagnostics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrioCoreUnitTest {
    @Test
    fun subtitleBinarySearchFindsExactCueAndGaps() {
        val cues = listOf(
            BiliSubtitleCue(1_000L, 3_000L, "第一句字幕"),
            BiliSubtitleCue(4_000L, 6_500L, "第二句字幕"),
            BiliSubtitleCue(10_000L, 12_000L, "第三句字幕")
        )
        assertNull(BiliPlayerExtras.findActiveCue(cues, 500L))
        assertEquals("第一句字幕", BiliPlayerExtras.findActiveCue(cues, 1_000L))
        assertEquals("第一句字幕", BiliPlayerExtras.findActiveCue(cues, 2_500L))
        assertNull(BiliPlayerExtras.findActiveCue(cues, 3_500L))
        assertEquals("第二句字幕", BiliPlayerExtras.findActiveCue(cues, 6_500L))
        assertEquals("第三句字幕", BiliPlayerExtras.findActiveCue(cues, 11_000L))
        assertNull(BiliPlayerExtras.findActiveCue(cues, 15_000L))
    }

    @Test
    fun wbiSignerProducesValidSignedQuery() {
        BiliWbiSigner.updateKeys(
            "https://i0.hdslb.com/bfs/wbi/7cd084941338484aae1ad9425b84077c.png",
            "https://i0.hdslb.com/bfs/wbi/4932caff0ff746eab6f01bf08b70ac45.png"
        )
        assertTrue(BiliWbiSigner.hasValidKey())
        val q = BiliWbiSigner.signQuery(mapOf("bvid" to "BV1xx411c7mD", "cid" to "12345"))
        assertTrue(q.contains("bvid=BV1xx411c7mD"))
        assertTrue(q.contains("cid=12345"))
        assertTrue(q.contains("wts="))
        assertTrue(q.contains("w_rid="))
    }

    @Test
    fun qoeSummaryAggregatesPlaybackAndMaskMetrics() {
        val logs = listOf(
            "12:00:01.000 [Player][main] Start qn=120 codec=12 durl=false",
            "12:00:02.000 [WebMask][io] Found mask cid=123 fps=15 wbi=true",
            "12:00:05.000 [SponsorBlock][io] Found 2 sponsor segs for BV123",
            "12:00:08.000 [Player][main] Error ERROR_CODE_IO_NETWORK_CONNECTION_FAILED"
        )
        val summary = BrioDiagnostics.computeQoeSummary(logs)
        assertTrue(summary.contains("starts=1"))
        assertTrue(summary.contains("errors=1"))
        assertTrue(summary.contains("webMasks=1"))
        assertTrue(summary.contains("sponsorHits=1"))
    }
}
