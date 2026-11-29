package com.echocraft.launcher.ui.sheets

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echocraft.launcher.ui.MsLoginUiState
import com.echocraft.launcher.ui.theme.EchoDanger
import com.echocraft.launcher.ui.theme.EchoPrimary
import com.echocraft.launcher.ui.theme.EchoSecondary
import com.echocraft.launcher.ui.theme.EchoSurface
import com.echocraft.launcher.ui.theme.EchoSurfaceHigh
import com.echocraft.launcher.ui.theme.EchoText
import com.echocraft.launcher.ui.theme.EchoTextDim
import com.echocraft.launcher.ui.theme.EchoWarn

/**
 * 微软设备码登录面板：把 user_code 放大显示，引导用户去 microsoft.com/link 输入，
 * 后台持续轮询，成功后自动把账户写进账户列表。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MsLoginSheet(
    state: MsLoginUiState,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onCancel,
        sheetState = sheetState,
        containerColor = EchoSurface,
        dragHandle = null,
    ) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 26.dp)) {
            Text("微软账户登录", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = EchoText)
            Text(
                "使用设备码授权，不需要在启动器里输入密码",
                fontSize = 10.sp,
                color = EchoTextDim,
            )

            Spacer(Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EchoSurfaceHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("验证码", fontSize = 11.sp, color = EchoTextDim)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        state.code.ifBlank { "······" },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = EchoPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(state.uri, fontSize = 11.sp, color = EchoSecondary)
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EchoPrimary.copy(alpha = 0.16f),
                    onClick = {
                        clipboard.setText(AnnotatedString(state.code))
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.ContentCopy, null, tint = EchoPrimary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("复制验证码", fontSize = 12.sp, color = EchoPrimary)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EchoSurfaceHigh,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(state.uri)),
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.OpenInNew, null, tint = EchoText, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("打开浏览器", fontSize = 12.sp, color = EchoText)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.running) {
                    Box(
                        Modifier.size(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = EchoPrimary,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    state.message,
                    fontSize = 12.sp,
                    color = when {
                        state.error != null -> EchoDanger
                        state.running -> EchoWarn
                        else -> EchoPrimary
                    },
                )
            }

            if (state.error != null) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EchoDanger.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        state.error,
                        modifier = Modifier.padding(10.dp),
                        fontSize = 11.sp,
                        color = EchoDanger,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onCancel) {
                    Text(
                        if (state.running) "取消" else "关闭",
                        color = if (state.running) EchoTextDim else EchoPrimary,
                        fontSize = 13.sp,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Box(Modifier.height(1.dp).fillMaxWidth().background(Color.Transparent))
        }
    }
}
