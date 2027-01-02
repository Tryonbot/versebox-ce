// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 TideBox contributors
package me.kanadex.geometryos.privacy

/** 一组机型伪装字段：选中后一次写入型号、品牌、主板、系统指纹等属性。 */
internal data class DevicePreset(val name: String, val fields: Map<PrivacyField, String>)

internal object DevicePresets {
    val fields = listOf(
        PrivacyField.MODEL, PrivacyField.BRAND, PrivacyField.MANUFACTURER, PrivacyField.PRODUCT,
        PrivacyField.DEVICE, PrivacyField.BOARD, PrivacyField.FINGERPRINT, PrivacyField.DESCRIPTION,
    )

    private const val BUILD_ID = "BP2A.250605.031.A3"

    private fun create(
        name: String, brand: String, manufacturer: String, model: String,
        product: String, device: String, board: String, build: String,
    ) = DevicePreset(name, mapOf(
        PrivacyField.MODEL to model,
        PrivacyField.BRAND to brand,
        PrivacyField.MANUFACTURER to manufacturer,
        PrivacyField.PRODUCT to product,
        PrivacyField.DEVICE to device,
        PrivacyField.BOARD to board,
        PrivacyField.FINGERPRINT to "$brand/$product/$device:16/$BUILD_ID/$build:user/release-keys",
        PrivacyField.DESCRIPTION to "$product-user 16 $BUILD_ID $build release-keys",
    ))

    val list = listOf(
        create("小米 15", "Xiaomi", "Xiaomi", "24129PN74C", "dada", "dada", "sun", "OS2.0.203.0.VOCCNXM"),
        create("红米 K80 Pro", "Redmi", "Xiaomi", "24117RK2CC", "miro", "miro", "sun", "OS2.0.201.0.VOKCNXM"),
        create("OPPO Find X8", "OPPO", "OPPO", "PKH110", "OP5E1E", "OP5E1E", "mt6991", "PKB110_16.0.1.100"),
        create("vivo X200", "vivo", "vivo", "V2415A", "PD2415", "PD2415", "mt6991", "PD2415_A_16.0.1.5"),
        create("华为 Mate 70 Pro", "HUAWEI", "HUAWEI", "PLR-AL00", "PLR", "PLR", "PLR", "6.0.0.120"),
        create("荣耀 Magic7 Pro", "HONOR", "HONOR", "PTP-AN10", "PTP", "PTP", "PTP", "9.0.0.130"),
        create("三星 Galaxy S25 Ultra", "samsung", "samsung", "SM-S9380", "pa1q", "pa1q", "pa1q", "S9380ZCU2AYA1"),
        create("Google Pixel 9 Pro", "google", "Google", "Pixel 9 Pro", "caiman", "caiman", "caiman", "12695966"),
        create("一加 13", "OnePlus", "OnePlus", "PJZ110", "OP5D2E", "OP5D2E", "sun", "PJZ110_16.0.0.200"),
    )

    val offTitle = "关闭（恢复默认）"
    val customTitle = "自定义"
    val choices = listOf(offTitle) + list.map { it.name } + customTitle

    fun label(profile: InstancePrivacy): String = list.firstOrNull { preset ->
        preset.fields.all { (field, value) -> profile[field] == value }
    }?.name ?: if (fields.all { profile[it].isEmpty() }) offTitle else customTitle
}
