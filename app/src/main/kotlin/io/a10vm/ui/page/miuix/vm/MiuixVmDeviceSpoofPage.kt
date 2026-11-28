// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 VerseBox contributors
package io.a10vm.ui.page.miuix.vm

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.a10vm.runtime.DeviceSpoofing
import io.a10vm.ui.icons.AppMiuixIcons
import io.a10vm.ui.page.miuix.widgets.MiuixSettingsScaffold
import io.a10vm.ui.page.miuix.widgets.miuixSection
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 机型伪装（Miuix 分支）。
 *
 * 版式与「分辨率」选择页一致：一个分组、若干 BasicComponent，选中项在 endActions 打勾。
 * 选中即写库（DeviceSpoofing.select），下次启动该虚拟机时生效——不改动正在运行的实例，
 * 因为属性只在客体启动时播种一次。
 */
@Composable
fun MiuixVmDeviceSpoofPage(id: String, useBlur: Boolean) {
    val context = LocalContext.current
    var selected by remember(id) { mutableStateOf(DeviceSpoofing.selected(context, id)) }

    MiuixSettingsScaffold(
        title = "机型伪装",
        enableBlur = useBlur,
        showBackButton = true,
    ) {
        miuixSection {
            DeviceSpoofing.PRESETS.forEach { preset ->
                BasicComponent(
                    title = preset.title,
                    summary = preset.subtitle,
                    onClick = {
                        DeviceSpoofing.select(context, id, preset.key)
                        selected = preset.key
                    },
                    endActions = {
                        if (selected == preset.key) {
                            Icon(
                                imageVector = AppMiuixIcons.Ok,
                                contentDescription = "已选择",
                                tint = MiuixTheme.colorScheme.primary,
                            )
                        }
                    },
                )
            }
        }
    }
}
