package com.echocraft.launcher.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echocraft.launcher.ui.InstallUiState
import com.echocraft.launcher.ui.components.EchoTag
import com.echocraft.launcher.ui.theme.EchoDanger
import com.echocraft.launcher.ui.theme.EchoPrimary
import com.echocraft.launcher.ui.theme.EchoSurface
import com.echocraft.launcher.ui.theme.EchoSurfaceHigh
import com.echocraft.launcher.ui.theme.EchoText
import com.echocraft.launcher.ui.theme.EchoTextDim

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstallSheet(
    state: InstallUiState,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = EchoSurface,
        dragHandle = null,
    ) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(state.versionId, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = EchoText)
                    Text(
                        if (state.error != null) "安装失败" else if (state.finished) "安装完成" else "正在安装",
                        fontSize = 10.sp,
                        color = when {
                            state.error != null -> EchoDanger
                            state.finished -> EchoPrimary
                            else -> EchoTextDim
                        },
                    )
                }
                EchoTag(
                    text = "${(state.fraction * 100).toInt()}%",
                    color = if (state.error != null) EchoDanger else EchoPrimary,
                )
            }

            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { state.fraction },
                modifier = Modifier.fillMaxWidth().height(5.dp),
                color = if (state.error != null) EchoDanger else EchoPrimary,
                trackColor = EchoSurfaceHigh,
            )
            Spacer(Modifier.height(10.dp))
            Text(state.stage, fontSize = 13.sp, color = EchoText, fontWeight = FontWeight.Medium)
            Text(
                state.error ?: state.detail,
                fontSize = 11.sp,
                color = if (state.error != null) EchoDanger else EchoTextDim,
                lineHeight = 15.sp,
            )

            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EchoSurfaceHigh,
                modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp),
            ) {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (state.logs.isEmpty()) {
                        Text("等待下载开始…", fontSize = 10.sp, color = EchoTextDim)
                    }
                    state.logs.forEach { line ->
                        Text(
                            line,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = EchoTextDim,
                            lineHeight = 14.sp,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                if (state.running) {
                    TextButton(onClick = onCancel) {
                        Text("取消安装", color = EchoDanger, fontSize = 13.sp)
                    }
                } else {
                    TextButton(onClick = onDismiss) {
                        Text(if (state.finished) "完成" else "关闭", color = EchoPrimary, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.width(1.dp))
        }
    }
}
