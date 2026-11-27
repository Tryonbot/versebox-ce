// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 VerseBox contributors
package io.a10vm.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build

/**
 * 宿主侧「必须一次性拿齐」的运行时权限。
 *
 * 客体 WiFi 能不能用，取决于**宿主**有没有定位权限：
 * - 8.0 起系统的扫描结果对没有 `ACCESS_FINE_LOCATION` 的进程是空的；
 * - 13 起还要 `NEARBY_WIFI_DEVICES`（本应用在清单里声明了 `neverForLocation`，
 *   但真实扫描仍要有 FINE 兜底，部分机型/ROM 两者都要）。
 *
 * 旧版本只申请了通知权限，于是「装完就能看到通知，但虚拟机里 WiFi 一直转圈」
 * （2026-11-27 反馈）。现在改成：主窗口与虚拟机窗口**每次进入**都把缺的权限补齐，
 * 一次弹齐，不给"用的时候才发现没权限"的机会。
 */
object HostPermissions {

    fun required(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        if (Build.VERSION.SDK_INT >= 33) {
            list += Manifest.permission.NEARBY_WIFI_DEVICES
            list += Manifest.permission.POST_NOTIFICATIONS
        }
        return list.toTypedArray()
    }

    fun missing(activity: Activity): Array<String> = required()
        .filter { activity.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        .toTypedArray()

    /** 有缺口就弹一次系统授权框（用户勾了「不再询问」时系统会直接忽略，不会打断流程）。 */
    fun ensure(activity: Activity, requestCode: Int) {
        val missing = missing(activity)
        if (missing.isNotEmpty()) activity.requestPermissions(missing, requestCode)
    }
}
