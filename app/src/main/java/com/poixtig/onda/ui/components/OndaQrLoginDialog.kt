package com.poixtig.onda.ui.components

import com.poixtig.onda.data.api.*

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.poixtig.onda.OndaApp
import com.poixtig.onda.BuildConfig
import androidx.compose.ui.focus.focusProperties
import com.poixtig.onda.data.api.BiliPgcSearchItem
import com.poixtig.onda.data.api.BiliUserSearchItem
import com.poixtig.onda.data.api.BiliVideoCard
import com.poixtig.onda.data.prefs.AspectMode
import com.poixtig.onda.data.api.QrPollStatus
import com.poixtig.onda.data.prefs.OndaSettings
import android.content.Context
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import com.poixtig.onda.data.prefs.CodecPref
import com.poixtig.onda.data.prefs.DnsMode
import com.poixtig.onda.data.prefs.QualityPref
import com.poixtig.onda.data.prefs.ThemeMode
import com.poixtig.onda.diag.OndaDiagnostics
import com.poixtig.onda.ui.theme.LocalOndaPalette
import com.poixtig.onda.update.OndaUpdateInfo
import com.poixtig.onda.update.OndaUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaQrLoginDialog(
    app: OndaApp,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalOndaPalette.current
    val closeFocus = remember { FocusRequester() }
    var qrImg by remember { mutableStateOf<ImageBitmap?>(null) }
    var status by remember { mutableStateOf("正在获取哔哩哔哩登录二维码...") }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { delay(60); runCatching { closeFocus.requestFocus() } }

    LaunchedEffect(refreshKey) {
        status = "正在获取哔哩哔哩登录二维码..."
        qrImg = null
        val sess = app.apiClient.generateQrLogin().getOrNull()
        if (sess == null) {
            status = "获取二维码失败，请检查网络后重试"
            return@LaunchedEffect
        }
        qrImg = generateQrBitmap(sess.qrUrl)
        status = "请打开手机「哔哩哔哩」扫码登录"
        while (isActive) {
            delay(2_200L)
            val res = app.apiClient.pollQrLogin(sess.qrcodeKey)
            status = res.message
            if (res.status == QrPollStatus.SUCCESS) {
                onSuccess()
                break
            } else if (res.status == QrPollStatus.EXPIRED) {
                break
            }
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color(0xBB000000))
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK) { onDismiss(); true } else false
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.width(380.dp).background(p.surface, RoundedCornerShape(18.dp))
                .border(1.dp, p.border, RoundedCornerShape(18.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("哔哩哔哩扫码登录", color = p.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Box(Modifier.size(210.dp).clip(RoundedCornerShape(12.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                qrImg?.let { Image(it, contentDescription = null, modifier = Modifier.size(196.dp)) }
                    ?: Text("加载中...", color = Color.DarkGray, fontSize = 13.sp)
            }
            Text(status, color = p.textSecondary, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OndaFocusPill("刷新二维码", onClick = { refreshKey++ })
                OndaFocusPill("关闭", modifier = Modifier.focusRequester(closeFocus), onClick = onDismiss)
            }
        }
    }
}

