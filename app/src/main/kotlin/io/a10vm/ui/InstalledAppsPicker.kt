// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 VerseBox contributors
package io.a10vm.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text as Material3Text
import androidx.compose.material3.TextButton as Material3TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.a10vm.ui.page.miuix.widgets.MiuixHintTextField
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

/**
 * 宿主已安装应用（导入到虚拟机用的候选集）。
 */
data class HostAppEntry(val packageName: String, val label: String)

/**
 * 读取宿主上「可启动」的应用列表。放在 IO 线程里做，包管理器查询在低端机上需要几百毫秒。
 */
private fun loadHostApps(context: Context): List<HostAppEntry> {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    @Suppress("DEPRECATION")
    val launchable = pm.queryIntentActivities(launcherIntent, 0)
        .mapNotNull { it.activityInfo?.packageName }
        .toHashSet()
    val self = context.packageName
    @Suppress("DEPRECATION")
    val installed = pm.getInstalledApplications(0)
    val collator = Collator.getInstance(Locale.CHINA)
    return installed.asSequence()
        .filter { it.packageName != self && it.packageName in launchable }
        .map { HostAppEntry(it.packageName, it.loadLabel(pm).toString()) }
        .sortedWith { a, b -> collator.compare(a.label, b.label) }
        .toList()
}

/**
 * 导入宿主已安装应用到虚拟机 —— **两条主题分支共用的同一份 UI**。
 *
 * 以前 Miuix 分支用库的 WindowDialog、Material 分支用原生 AlertDialog，
 * 同一个动作在两套界面里长得完全不一样（2026-11-27 反馈）。
 * 现在结构与文案只有一份，只有「外壳组件 + 勾选框」按主题切换：
 * - Miuix：WindowDialog + 库 TextField + BasicComponent（endActions 打勾）；
 * - Material 3：AlertDialog + OutlinedTextField + Checkbox。
 */
@Composable
fun InstalledAppsPickerDialog(
    useMiuix: Boolean,
    onDismiss: () -> Unit,
    onImport: (List<String>) -> Unit,
) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<HostAppEntry>?>(null) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { loadHostApps(context) }
    }

    val all = apps.orEmpty()
    val filtered = remember(all, query) {
        val key = query.trim()
        if (key.isEmpty()) {
            all
        } else {
            all.filter {
                it.label.contains(key, ignoreCase = true) || it.packageName.contains(key, ignoreCase = true)
            }
        }
    }
    val toggle: (String) -> Unit = { pkg ->
        selected = if (pkg in selected) selected - pkg else selected + pkg
    }
    val summary = when {
        apps == null -> "正在读取已安装应用…"
        all.isEmpty() -> "宿主上没有可导入的应用"
        else -> "共 ${all.size} 个应用" + if (selected.isEmpty()) "" else "，已选 ${selected.size} 个"
    }
    val confirmText = if (selected.isEmpty()) "导入" else "导入（${selected.size}）"

    if (useMiuix) {
        WindowDialog(
            show = true,
            onDismissRequest = onDismiss,
            title = "导入应用到这台虚拟机",
        ) {
            Column {
                MiuixHintTextField(
                    value = query,
                    onValueChange = { query = it },
                    labelText = "搜索应用名或包名",
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(filtered, key = { it.packageName }) { app ->
                        BasicComponent(
                            title = app.label,
                            summary = app.packageName,
                            endActions = {
                                if (app.packageName in selected) {
                                    Text(
                                        text = "✓",
                                        style = MiuixTheme.textStyles.body1,
                                        color = MiuixTheme.colorScheme.primary,
                                    )
                                }
                            },
                            onClick = { toggle(app.packageName) },
                        )
                    }
                }
                Spacer(modifier = Modifier.size(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        modifier = Modifier.weight(1f),
                        text = "取消",
                        onClick = onDismiss,
                    )
                    if (selected.isEmpty()) {
                        TextButton(
                            modifier = Modifier.weight(1f),
                            text = confirmText,
                            onClick = {},
                        )
                    } else {
                        TextButton(
                            modifier = Modifier.weight(1f),
                            text = confirmText,
                            onClick = { onImport(selected.toList()) },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Material3Text(text = "导入应用到这台虚拟机") },
            text = {
                Column {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Material3Text("搜索应用名或包名") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Material3Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(filtered, key = { it.packageName }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { toggle(app.packageName) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = app.packageName in selected,
                                    onCheckedChange = { toggle(app.packageName) },
                                )
                                Column(modifier = Modifier.padding(start = 4.dp)) {
                                    Material3Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    Material3Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Material3TextButton(
                    enabled = selected.isNotEmpty(),
                    onClick = { onImport(selected.toList()) },
                ) { Material3Text(confirmText) }
            },
            dismissButton = {
                Material3TextButton(onClick = onDismiss) { Material3Text("取消") }
            },
        )
    }
}
