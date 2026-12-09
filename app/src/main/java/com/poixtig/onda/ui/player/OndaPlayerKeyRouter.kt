package com.poixtig.onda.ui.player
import com.poixtig.onda.data.api.*

import android.view.KeyEvent
import androidx.compose.ui.input.key.KeyEvent as ComposeKeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import com.poixtig.onda.OndaApp
import com.poixtig.onda.data.prefs.OndaSettings
import com.poixtig.onda.data.prefs.UpBingeMode
import com.poixtig.onda.player.OndaPlayerHost
import com.poixtig.onda.player.OndaPlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Decoupled TV D-Pad & remote key router for [OndaPlayerScreen] (Scheme 1A):
 *  - Normal / PGC full-screen:
 *      - DOWN  -> open semi-transparent bottom control / episodes / Up-Next bar WITHOUT pausing (5s auto-hide)
 *      - UP    -> slide out right-side comment drawer WITHOUT pausing
 *      - LEFT / RIGHT -> Unified Adaptive Linear Seek Engine (1s tap, >220ms linear ramp with 3 hard locks)
 *      - OK short -> toggle play/pause + show bottom bar (or restart from 0 when resume toast visible)
 *      - OK long  -> triple-like charge (一键三连)
 *      - MENU -> bottom-docked frosted glass settings bar
 *      - BACK -> strict single-layer dismiss + focus restore
 *  - Live room full-screen:
 *      - UP / DOWN -> switch previous / next live room
 */
internal fun handleOndaPlayerKeyEvent(
    ev: ComposeKeyEvent,
    ui: OndaPlayerUiState,
    app: OndaApp,
    settings: OndaSettings,
    playerHost: OndaPlayerHost,
    playerState: OndaPlayerState,
    fromUpSpace: Boolean,
    scope: CoroutineScope
): Boolean {
    val code = ev.nativeKeyEvent.keyCode

    // Touch-nonce refresh so interacting with bottom bar or menu resets auto-hide timer
    if (ev.type == KeyEventType.KeyDown) {
        if (ui.pausedBarVisible && playerState.isPlaying) ui.pauseBarTouchNonce++
        if (ui.menuDrawerOpen) ui.menuTouchNonce++
    }

    // Strict single-layer BACK handling on KeyDown + focus restore
    if (code == KeyEvent.KEYCODE_BACK && ev.type == KeyEventType.KeyDown) {
        when {
            ui.coinDialogOpen -> { ui.coinDialogOpen = false; return true }
            ui.favDialogOpen -> { ui.favDialogOpen = false; return true }
            ui.commentDrawerOpen -> return false // handled by OndaCommentDrawer itself
            ui.detailSheetOpen -> {
                ui.detailSheetOpen = false
                scope.launch { delay(30); runCatching { ui.rootFocus.requestFocus() } }
                return true
            }
            ui.menuDrawerOpen -> {
                ui.menuDrawerOpen = false
                scope.launch { delay(30); runCatching { ui.rootFocus.requestFocus() } }
                return true
            }
            ui.pausedBarVisible -> {
                ui.pausedBarVisible = false
                if (!playerState.isPlaying) playerHost.exoPlayer.playWhenReady = true
                scope.launch { delay(30); runCatching { ui.rootFocus.requestFocus() } }
                return true
            }
        }
    }

    // OK / ENTER: short press = pause/play (or restart on resume prompt); long press = triple-like charge
    if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
        if (ui.hasAnyOverlayOpen()) {
            if (ev.type == KeyEventType.KeyUp) ui.okDownOnRoot = false
            return false
        }
        if (ev.type == KeyEventType.KeyDown) {
            ui.cancelPendingUdTap()
            if (ev.nativeKeyEvent.repeatCount == 0) {
                ui.okDownOnRoot = true
                ui.okConsumedAsLongPress = false
                ui.okHoldJob?.cancel()
                ui.okHoldJob = scope.launch {
                    delay(320L)
                    ui.okConsumedAsLongPress = true
                    val steps = 26
                    for (i in 1..steps) {
                        ui.tripleChargeProgress = i.toFloat() / steps.toFloat()
                        delay(45L)
                    }
                    val bvid = ui.curCard?.bvid
                    if (bvid.isNullOrBlank() || ui.curCard?.isPgc == true || ui.curCard?.isLive == true) {
                        ui.tripleChargeProgress = -1f
                        ui.showToast("当前内容暂不支持一键三连")
                    } else {
                        ui.tripleBurst = true
                        ui.tripleChargeProgress = 1f
                        app.apiClient.tripleVideo(bvid)
                            .onSuccess {
                                ui.liked = true
                                ui.coinCount = 2
                                ui.favoured = true
                                ui.showToast(it)
                            }
                            .onFailure { ui.showToast(it.message ?: "一键三连失败") }
                        delay(950L)
                        ui.tripleBurst = false
                        ui.tripleChargeProgress = -1f
                    }
                }
            }
            return true
        } else if (ev.type == KeyEventType.KeyUp) {
            if (!ui.okDownOnRoot) return false
            ui.okDownOnRoot = false
            ui.okHoldJob?.cancel()
            ui.okHoldJob = null
            if (ui.tripleChargeProgress >= 0f) {
                ui.tripleChargeProgress = -1f
                ui.showToast("松手已取消一键三连")
            } else if (!ui.okConsumedAsLongPress) {
                if (ui.restartPromptVisible) {
                    ui.restartPromptJob?.cancel()
                    ui.restartPromptVisible = false
                    playerHost.seekTo(0L)
                    ui.currentPosMs = 0L
                    if (!playerState.isPlaying) playerHost.exoPlayer.playWhenReady = true
                    ui.showToast("已从头开始播放")
                } else {
                    val playing = playerHost.togglePlayPause()
                    ui.currentPosMs = playerHost.exoPlayer.currentPosition.coerceAtLeast(0L)
                    ui.bufferedPosMs = playerHost.exoPlayer.bufferedPosition.coerceAtLeast(0L)
                    ui.pausedBarVisible = !playing
                }
            }
            return true
        }
    }

    // Scheme 1A + Double-Tap (260ms window): Full-screen UP / DOWN
    if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) {
        if (ui.hasAnyOverlayOpen()) {
            ui.cancelPendingUdTap()
            return false
        }
        if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.repeatCount == 0) {
            val isLive = ui.curCard?.isLive == true
            if (isLive) {
                // Live rooms keep immediate single-tap UP/DOWN channel zapping
                ui.cancelPendingUdTap()
                if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (ui.currentIdx + 1 < ui.queue.size) {
                        ui.activeEpIdx = 0
                        ui.currentIdx++
                    } else {
                        ui.showToast("已是最后一台直播")
                    }
                } else {
                    if (ui.currentIdx > 0) {
                        ui.activeEpIdx = 0
                        ui.currentIdx--
                    } else {
                        ui.showToast("已是第一台直播")
                    }
                }
            } else if (ui.pendingUdKeyCode == code && ui.udSingleTapJob?.isActive == true) {
                // Double-tap within 260ms: switch next / previous video cleanly without flashing overlays
                ui.cancelPendingUdTap()
                if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (fromUpSpace && settings.upBingeMode == UpBingeMode.ASCENDING) {
                        if (ui.currentIdx > 0) {
                            ui.activeEpIdx = 0
                            ui.currentIdx--
                        } else ui.showToast("已是该 UP 主最新一条")
                    } else {
                        if (ui.currentIdx + 1 < ui.queue.size) {
                            ui.activeEpIdx = 0
                            ui.currentIdx++
                        } else ui.showToast(if (fromUpSpace) "已是已加载的最早投稿" else "正在加载更多推荐...")
                    }
                } else {
                    if (fromUpSpace && settings.upBingeMode == UpBingeMode.ASCENDING) {
                        if (ui.currentIdx + 1 < ui.queue.size) {
                            ui.activeEpIdx = 0
                            ui.currentIdx++
                        } else ui.showToast("已是已加载的最早投稿")
                    } else {
                        if (ui.currentIdx > 0) {
                            ui.activeEpIdx = 0
                            ui.currentIdx--
                        } else ui.showToast("已是第一条视频")
                    }
                }
            } else {
                // First tap: wait 260ms; if no second tap arrives, trigger Scheme 1A overlay
                ui.cancelPendingUdTap()
                ui.pendingUdKeyCode = code
                ui.udSingleTapJob = scope.launch {
                    delay(260L)
                    ui.pendingUdKeyCode = 0
                    ui.udSingleTapJob = null
                    if (ui.hasAnyOverlayOpen() || ui.curCard?.isLive == true) return@launch
                    if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                        ui.currentPosMs = playerHost.exoPlayer.currentPosition.coerceAtLeast(0L)
                        ui.bufferedPosMs = playerHost.exoPlayer.bufferedPosition.coerceAtLeast(0L)
                        ui.pauseBarTouchNonce++
                        ui.pausedBarVisible = true
                    } else {
                        val aidNow = ui.detail?.aid ?: ui.curCard?.aid ?: 0L
                        if (aidNow > 0L) {
                            ui.commentDrawerOpen = true
                        } else {
                            ui.showToast("正在加载评论信息...")
                        }
                    }
                }
            }
        }
        return true
    }

    // MENU key -> toggle bottom-docked settings dock
    if (code == KeyEvent.KEYCODE_MENU && ev.type == KeyEventType.KeyDown) {
        ui.cancelPendingUdTap()
        ui.menuDrawerOpen = !ui.menuDrawerOpen
        if (ui.menuDrawerOpen) {
            ui.pausedBarVisible = false
            ui.detailSheetOpen = false
        }
        return true
    }

    // Adaptive Linear Seek Engine on LEFT / RIGHT (full-screen non-live only)
    if (code == KeyEvent.KEYCODE_DPAD_RIGHT || code == KeyEvent.KEYCODE_DPAD_LEFT) {
        if (ui.hasAnyOverlayOpen()) return false
        if (ui.curCard?.isLive == true) return false
        val forward = (code == KeyEvent.KEYCODE_DPAD_RIGHT)
        return when (ev.type) {
            KeyEventType.KeyDown -> {
                ui.cancelPendingUdTap()
                if (ev.nativeKeyEvent.repeatCount == 0) {
                    ui.onSeekKeyDown(forward, playerHost)
                }
                true
            }
            KeyEventType.KeyUp -> {
                ui.onSeekKeyUp(forward, playerHost)
                true
            }
            else -> false
        }
    }

    // Suppress unused parameter warning when fromUpSpace is checked elsewhere
    if (fromUpSpace && settings.upBingeMode == UpBingeMode.OFF) {
        return false
    }
    return false
}
