package com.echocraft.launcher.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echocraft.launcher.ui.LauncherViewModel
import com.echocraft.launcher.ui.components.EchoPill
import com.echocraft.launcher.ui.components.SkinViewer
import com.echocraft.launcher.ui.theme.EchoPrimary
import com.echocraft.launcher.ui.theme.EchoSecondary
import com.echocraft.launcher.ui.theme.EchoSurface
import com.echocraft.launcher.ui.theme.EchoText
import com.echocraft.launcher.ui.theme.EchoTextDim

/** 皮肤大图预览：拖动旋转，可切换模型、换皮肤。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkinSheet(
    vm: LauncherViewModel,
    onPickFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    val skin by vm.skin.collectAsStateWithLifecycle()
    val bitmap by vm.skinBitmap.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = EchoSurface,
        dragHandle = null,
    ) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("皮肤", fontSize = 20.sp, color = EchoText)
                    Text("拖动可以左右上下转", fontSize = 10.sp, color = EchoTextDim)
                }
                TextButton(onClick = onDismiss) {
                    Text("关闭", fontSize = 12.sp, color = EchoTextDim)
                }
            }

            Box(Modifier.fillMaxWidth().height(360.dp)) {
                SkinViewer(
                    bitmap = bitmap,
                    slim = skin.slim,
                    modifier = Modifier.fillMaxWidth().height(360.dp),
                )
            }

            Text(
                skin.label,
                fontSize = 11.sp,
                color = EchoSecondary,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EchoPill(text = "导入皮肤", selected = false, onClick = onPickFile)
                EchoPill(
                    text = "正版皮肤",
                    selected = skin.source == com.echocraft.launcher.domain.skin.SkinSource.ACCOUNT,
                    onClick = vm::useAccountSkin,
                )
                EchoPill(text = "内置", selected = false, onClick = vm::useDefaultSkin)
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("手臂模型", fontSize = 11.sp, color = EchoTextDim, modifier = Modifier.align(Alignment.CenterVertically))
                EchoPill(text = "经典", selected = !skin.slim, onClick = { vm.setSkinSlim(false) })
                EchoPill(text = "纤细", selected = skin.slim, onClick = { vm.setSkinSlim(true) })
            }

            Spacer(Modifier.height(6.dp))
            Text(
                "导入需要 64×64 的皮肤展开图（PNG）。正版账户登录后会自动带上官方皮肤。",
                fontSize = 10.sp,
                color = EchoTextDim.copy(alpha = 0.9f),
                lineHeight = 15.sp,
            )
        }
    }
}
