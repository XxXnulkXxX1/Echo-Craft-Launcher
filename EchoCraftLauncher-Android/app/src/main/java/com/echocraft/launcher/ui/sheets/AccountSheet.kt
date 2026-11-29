package com.echocraft.launcher.ui.sheets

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echocraft.launcher.ui.LauncherViewModel
import com.echocraft.launcher.ui.components.EchoPill
import com.echocraft.launcher.ui.components.EchoTag
import com.echocraft.launcher.ui.components.SectionTitle
import com.echocraft.launcher.ui.theme.EchoPrimary
import com.echocraft.launcher.ui.theme.EchoSecondary
import com.echocraft.launcher.ui.theme.EchoSurface
import com.echocraft.launcher.ui.theme.EchoSurfaceHigh
import com.echocraft.launcher.ui.theme.EchoText
import com.echocraft.launcher.ui.theme.EchoTextDim
import com.echocraft.launcher.ui.theme.EchoWarn
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSheet(vm: LauncherViewModel, onDismiss: () -> Unit) {
    val store by vm.accounts.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = EchoSurface,
        dragHandle = null,
    ) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("账户", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = EchoText)
                    Text("离线账户可直接进服；微软正版账户用于正版服与皮肤", fontSize = 10.sp, color = EchoTextDim)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "关闭", tint = EchoTextDim)
                }
            }

            Spacer(Modifier.height(12.dp))

            store.accounts.forEach { account ->
                val selected = store.selectedUuid == account.uuid || store.selected?.uuid == account.uuid
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) Color(0xFF1B2A2A) else EchoSurfaceHigh,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    onClick = { vm.selectAccount(account.uuid) },
                ) {
                    Row(
                        Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(EchoPrimary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                account.username.take(1).uppercase(),
                                color = EchoPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(account.username, fontSize = 14.sp, color = EchoText, fontWeight = FontWeight.Medium)
                            Text(account.displayType, fontSize = 10.sp, color = EchoTextDim)
                        }
                        if (selected) EchoTag(text = "当前", color = EchoPrimary)
                        Spacer(Modifier.width(6.dp))
                        TextButton(onClick = { vm.removeAccount(account.uuid) }) {
                            Text("移除", fontSize = 11.sp, color = EchoTextDim)
                        }
                    }
                }
            }

            if (store.accounts.isEmpty()) {
                Text(
                    "还没有账户。输入 3~16 位字母数字下划线即可创建一个离线账户。",
                    fontSize = 11.sp,
                    color = EchoTextDim,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }

            Spacer(Modifier.height(12.dp))
            SectionTitle("添加离线账户", "UUID 按原版离线算法生成")
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Steve", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    isError = error != null,
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = EchoSurfaceHigh,
                        unfocusedContainerColor = EchoSurfaceHigh,
                        focusedBorderColor = EchoPrimary.copy(alpha = 0.6f),
                        unfocusedBorderColor = Color(0xFF232C3B),
                        cursorColor = EchoPrimary,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        vm.addOfflineAccount(name)
                        val existing = store.accounts.any { it.username.equals(name.trim(), true) }
                        if (name.trim().length in 3..16 && !existing) {
                            name = ""
                        } else {
                            error = "用户名需 3~16 位，且不能重复"
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EchoPrimary,
                        contentColor = Color(0xFF04231A),
                    ),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("添加", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
            if (error != null) {
                Spacer(Modifier.height(6.dp))
                Text(error ?: "", fontSize = 11.sp, color = EchoWarn)
            }

            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EchoSurfaceHigh,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onDismiss()
                    vm.startMicrosoftLogin()
                },
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Person, null, tint = EchoSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("微软账户登录", fontSize = 12.sp, color = EchoText)
                        Text(
                            "设备码授权，正版账户可进正版服、可用皮肤",
                            fontSize = 10.sp,
                            color = EchoTextDim,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    EchoPill(text = "登录", selected = true, onClick = {
                        onDismiss()
                        vm.startMicrosoftLogin()
                    })
                }
            }
        }
    }
}
