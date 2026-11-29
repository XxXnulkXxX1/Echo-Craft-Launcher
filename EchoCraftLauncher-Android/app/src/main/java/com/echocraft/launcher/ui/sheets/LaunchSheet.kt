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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.echocraft.launcher.ui.LaunchUiState
import com.echocraft.launcher.ui.components.EchoTag
import com.echocraft.launcher.ui.theme.EchoDanger
import com.echocraft.launcher.ui.theme.EchoPrimary
import com.echocraft.launcher.ui.theme.EchoSurface
import com.echocraft.launcher.ui.theme.EchoSurfaceHigh
import com.echocraft.launcher.ui.theme.EchoText
import com.echocraft.launcher.ui.theme.EchoTextDim
import com.echocraft.launcher.ui.theme.EchoWarn

/**
 * 启动结果面板。成功时展示后端交接信息；没有后端时展示完整命令行与原因，
 * 便于用户确认“启动器该做的都做了”，也方便开发者直接复制命令去调试。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LaunchSheet(state: LaunchUiState, onDismiss: () -> Unit) {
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
                    Text("启动", fontSize = 10.sp, color = EchoTextDim)
                }
                EchoTag(
                    text = when {
                        state.running -> "准备中"
                        state.success -> "已启动"
                        else -> "未启动"
                    },
                    color = when {
                        state.running -> EchoWarn
                        state.success -> EchoPrimary
                        else -> EchoDanger
                    },
                )
            }

            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EchoSurfaceHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    state.status,
                    modifier = Modifier.padding(12.dp),
                    fontSize = 12.sp,
                    color = if (state.success) EchoPrimary else EchoWarn,
                    lineHeight = 17.sp,
                )
            }

            if (state.plan != null) {
                Spacer(Modifier.height(10.dp))
                Text("生成的启动命令", fontSize = 12.sp, color = EchoText, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EchoSurfaceHigh,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                ) {
                    SelectionContainer {
                        Column(
                            Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp),
                        ) {
                            Text(
                                state.plan ?: "",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                color = EchoTextDim,
                                lineHeight = 13.sp,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("启动器日志", fontSize = 12.sp, color = EchoText, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EchoSurfaceHigh,
                modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
            ) {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (state.lines.isEmpty()) {
                        Text("暂无日志", fontSize = 10.sp, color = EchoTextDim)
                    }
                    state.lines.takeLast(60).forEach { line ->
                        Text(
                            line,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            color = EchoTextDim,
                            lineHeight = 13.sp,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text("关闭", color = EchoPrimary, fontSize = 13.sp)
                }
            }
        }
    }
}
