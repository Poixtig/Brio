package com.poixtig.brio

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.poixtig.brio.data.api.BiliVideoCard
import com.poixtig.brio.ui.components.BrioQrLoginDialog
import com.poixtig.brio.ui.components.BrioSearchOverlay
import com.poixtig.brio.ui.components.BrioSettingsDialog
import com.poixtig.brio.ui.home.BrioHomeScreen
import com.poixtig.brio.ui.home.BrioHomeState
import com.poixtig.brio.ui.player.BrioPlayerScreen
import com.poixtig.brio.ui.theme.BrioTheme
import com.poixtig.brio.update.BrioUpdateInfo
import com.poixtig.brio.update.BrioUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val cfg = Configuration(newBase.resources.configuration).apply { fontScale = 1.0f }
        super.attachBaseContext(newBase.createConfigurationContext(cfg))
    }

    @OptIn(ExperimentalTvMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as BrioApp
        setContent {
            val settings by app.preferences.settings.collectAsState()
            val scope = rememberCoroutineScope()
            val homeState = remember { BrioHomeState() }
            var playerQueue by remember { mutableStateOf<Pair<List<BiliVideoCard>, Int>?>(null) }
            var showSearch by remember { mutableStateOf(false) }
            var showLogin by remember { mutableStateOf(false) }
            var showSettings by remember { mutableStateOf(false) }
            var availableUpdate by remember { mutableStateOf<BrioUpdateInfo?>(null) }
            var toastMsg by remember { mutableStateOf<String?>(null) }
            var lastExitBackMs by remember { mutableLongStateOf(0L) }

            fun showToast(m: String) {
                toastMsg = m
                scope.launch { delay(2_400L); if (toastMsg == m) toastMsg = null }
            }

            LaunchedEffect(Unit) {
                delay(4_000L)
                BrioUpdater.checkLatest(app.httpClient).onSuccess { availableUpdate = it }
            }

            // Double-press BACK confirmation on Home to prevent accidental app exit
            BackHandler(enabled = (playerQueue == null && !showSearch && !showLogin && !showSettings)) {
                val now = System.currentTimeMillis()
                if (now - lastExitBackMs <= 2_200L) {
                    finish()
                } else {
                    lastExitBackMs = now
                    showToast("再按一次返回键退出 Brio")
                }
            }

            BrioTheme(mode = settings.themeMode) {
                Box(Modifier.fillMaxSize()) {
                    if (playerQueue != null) {
                        val (q, idx) = playerQueue!!
                        BrioPlayerScreen(
                            app = app,
                            initialQueue = q,
                            initialIndex = idx,
                            onExit = { playerQueue = null }
                        )
                    } else {
                        BrioHomeScreen(
                            app = app,
                            settings = settings,
                            homeState = homeState,
                            hasUpdate = availableUpdate != null,
                            onToast = { showToast(it) },
                            onOpenPlayer = { list, idx -> playerQueue = list to idx },
                            onOpenSearch = { showSearch = true },
                            onOpenLogin = { showLogin = true },
                            onOpenSettings = { showSettings = true }
                        )
                    }

                    if (showSearch) {
                        BrioSearchOverlay(
                            app = app,
                            onPlayQueue = { list, idx -> showSearch = false; playerQueue = list to idx },
                            onDismiss = { showSearch = false }
                        )
                    }

                    if (showLogin) {
                        BrioQrLoginDialog(
                            app = app,
                            onSuccess = { showLogin = false; showToast("登录成功") },
                            onDismiss = { showLogin = false }
                        )
                    }

                    if (showSettings) {
                        BrioSettingsDialog(
                            app = app,
                            settings = settings,
                            availableUpdate = availableUpdate,
                            onUpdateFound = { availableUpdate = it },
                            onToast = { showToast(it) },
                            onDismiss = { showSettings = false }
                        )
                    }

                    toastMsg?.let { m ->
                        Box(
                            Modifier.align(Alignment.TopCenter).padding(top = 24.dp)
                                .background(Color(0xEE18191C), RoundedCornerShape(10.dp))
                                .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(10.dp))
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(m, color = Color.White, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
