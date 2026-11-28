package io.a10vm.runtime

import android.content.Context
import java.util.UUID
import kotlin.random.Random
import org.json.JSONObject

/**
 * 机型伪装（全伪装）：给单台虚拟机选定一套"假身份"，覆盖品牌 / 型号 / 设备名 /
 * fingerprint / 序列号 / Android ID / Wi-Fi MAC。
 *
 * 生效路径不是 hook，而是**客体启动前改属性种子**：
 * `GuestRuntime.applyDeviceProfile()` → `guest.prop` → init 的 seed-properties →
 * Java 层 `android.os.Build.*` 与 `SystemProperties.get()`。所以各家 App 读到的是
 * "这台机器本来就是这个型号"，而不是被拦截后的替换值。
 *
 * 预置机型全部对齐 Android 10 的 fingerprint（与本项目客体版本一致），
 * 混用别的版本号会导致 `Build.VERSION.RELEASE` 与 fingerprint 自相矛盾，反而更容易被识别。
 *
 * 每台虚拟机一份身份，卸载/删除虚拟机后身份随之失效；同一台机器重复启动读到的是同一组值
 * （序列号、Android ID、MAC 都不会每次跳变——跳变本身就是异常特征）。
 */
object DeviceSpoofing {
    private const val PREFS = "device-spoofing"
    private const val KEY_PROFILE = "profile:"
    private const val KEY_SERIAL = "serial:"
    private const val KEY_ANDROID_ID = "android_id:"
    private const val KEY_MAC = "mac:"

    /** `OFF` 必须排第一：UI 用它表示"不伪装"。 */
    const val OFF = "off"

    data class Profile(
        val key: String,
        val title: String,
        val subtitle: String,
        val props: Map<String, String>,
    ) {
        val enabled get() = key != OFF
    }

    private fun device(
        key: String,
        title: String,
        brand: String,
        model: String,
        device: String,
        platform: String,
        fingerprint: String,
        buildId: String,
        displayId: String,
        description: String,
    ) = Profile(
        key = key,
        title = title,
        subtitle = fingerprint.substringBefore(':').replace('/', ' ') + " · " + buildId,
        props = linkedMapOf(
            "ro.product.brand" to brand,
            "ro.product.manufacturer" to brand,
            "ro.product.model" to model,
            "ro.product.device" to device,
            "ro.product.name" to device,
            "ro.product.board" to device,
            "ro.board.platform" to platform,
            "ro.soc.manufacturer" to brand,
            "ro.soc.model" to platform,
            "ro.build.product" to device,
            "ro.build.fingerprint" to fingerprint,
            "ro.build.id" to buildId,
            "ro.build.display.id" to displayId,
            "ro.build.version.incremental" to displayId,
            "ro.build.description" to description,
            "ro.build.type" to "user",
            "ro.build.tags" to "release-keys",
            "ro.build.user" to "builder",
            "ro.build.host" to "localhost",
        ),
    )

    val PRESETS: List<Profile> = listOf(
        Profile(OFF, "不伪装", "使用本项目的默认设备身份（a10vm）", emptyMap()),
        device(
            key = "xiaomi_mi10",
            title = "小米 10",
            brand = "Xiaomi",
            model = "M2001J2C",
            device = "umi",
            platform = "kona",
            fingerprint = "Xiaomi/umi/umi:10/QKQ1.191117.002/V12.0.5.0.QJBCNXM:user/release-keys",
            buildId = "QKQ1.191117.002",
            displayId = "V12.0.5.0.QJBCNXM",
            description = "umi-user 10 QKQ1.191117.002 V12.0.5.0.QJBCNXM release-keys",
        ),
        device(
            key = "redmi_k30pro",
            title = "Redmi K30 Pro",
            brand = "Redmi",
            model = "M2001J11C",
            device = "lmi",
            platform = "kona",
            fingerprint = "Redmi/lmi/lmi:10/QKQ1.191117.002/V12.0.9.0.QJKCNXM:user/release-keys",
            buildId = "QKQ1.191117.002",
            displayId = "V12.0.9.0.QJKCNXM",
            description = "lmi-user 10 QKQ1.191117.002 V12.0.9.0.QJKCNXM release-keys",
        ),
        device(
            key = "samsung_s20",
            title = "三星 Galaxy S20",
            brand = "samsung",
            model = "SM-G9810",
            device = "x1q",
            platform = "kona",
            fingerprint = "samsung/x1qzh/x1q:10/QP1A.190711.020/G9810ZHU1ATB1:user/release-keys",
            buildId = "QP1A.190711.020",
            displayId = "G9810ZHU1ATB1",
            description = "x1qzh-user 10 QP1A.190711.020 G9810ZHU1ATB1 release-keys",
        ),
        device(
            key = "google_pixel4",
            title = "Google Pixel 4",
            brand = "google",
            model = "Pixel 4",
            device = "flame",
            platform = "msmnile",
            fingerprint = "google/flame/flame:10/QQ3A.200805.001/6578210:user/release-keys",
            buildId = "QQ3A.200805.001",
            displayId = "QQ3A.200805.001",
            description = "flame-user 10 QQ3A.200805.001 6578210 release-keys",
        ),
        device(
            key = "oneplus_8",
            title = "一加 8",
            brand = "OnePlus",
            model = "IN2010",
            device = "OnePlus8",
            platform = "kona",
            fingerprint = "OnePlus/OnePlus8_CH/OnePlus8:10/QKQ1.191222.002/2005252115:user/release-keys",
            buildId = "QKQ1.191222.002",
            displayId = "2005252115",
            description = "OnePlus8-user 10 QKQ1.191222.002 2005252115 release-keys",
        ),
        device(
            key = "huawei_p40",
            title = "华为 P40",
            brand = "HUAWEI",
            model = "ANA-AN00",
            device = "ANA",
            platform = "kirin990",
            fingerprint = "HUAWEI/ANA-AN00/HWANA:10/HUAWEIANA-AN00/10.1.0.162C00:user/release-keys",
            buildId = "HUAWEIANA-AN00",
            displayId = "10.1.0.162C00",
            description = "HWANA-user 10 HUAWEIANA-AN00 10.1.0.162C00 release-keys",
        ),
    )

    fun profile(key: String?): Profile = PRESETS.firstOrNull { it.key == key } ?: PRESETS.first()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun selected(context: Context, vmId: String): String =
        prefs(context).getString(KEY_PROFILE + vmId, OFF) ?: OFF

    fun select(context: Context, vmId: String, key: String) {
        val profile = profile(key)
        val editor = prefs(context).edit().putString(KEY_PROFILE + vmId, profile.key)
        if (profile.enabled) {
            // 身份值一次性生成后固定下来；只有用户换成另一台机型时才重新生成。
            ensureIdentity(context, vmId)
        }
        editor.apply()
    }

    private fun ensureIdentity(context: Context, vmId: String) {
        val prefs = prefs(context)
        val editor = prefs.edit()
        if (prefs.getString(KEY_SERIAL + vmId, null) == null)
            editor.putString(KEY_SERIAL + vmId, randomSerial())
        if (prefs.getString(KEY_ANDROID_ID + vmId, null) == null)
            editor.putString(KEY_ANDROID_ID + vmId, randomAndroidId())
        if (prefs.getString(KEY_MAC + vmId, null) == null)
            editor.putString(KEY_MAC + vmId, randomMac())
        editor.apply()
    }

    private fun randomSerial(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ0123456789"
        return (1..12).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
    }

    private fun randomAndroidId(): String {
        val bytes = UUID.randomUUID().toString().replace("-", "")
        return bytes.take(16).lowercase()
    }

    /** 本地管理位（02）关掉、OUI 用真实厂商前缀，避免"随机地址"特征本身成为标记。 */
    private fun randomMac(): String {
        val oui = listOf("3C:5A:B4", "A4:50:46", "8C:AA:B5", "64:CC:2E", "F0:18:98", "5C:51:88")
        val head = oui[Random.nextInt(oui.size)]
        val tail = (1..3).joinToString(":") { "%02X".format(Random.nextInt(256)) }
        return "$head:$tail"
    }

    fun serial(context: Context, vmId: String): String? =
        prefs(context).getString(KEY_SERIAL + vmId, null)

    fun androidId(context: Context, vmId: String): String? =
        prefs(context).getString(KEY_ANDROID_ID + vmId, null)

    fun mac(context: Context, vmId: String): String? =
        prefs(context).getString(KEY_MAC + vmId, null)

    /** 给 `GuestRuntime.applyDeviceProfile()` 的 payload；未启用伪装时返回 null。 */
    fun payload(context: Context, vmId: String): String? {
        val profile = profile(selected(context, vmId))
        if (!profile.enabled) return null
        ensureIdentity(context, vmId)
        val props = JSONObject()
        profile.props.forEach { (key, value) -> props.put(key, value) }
        return JSONObject()
            .put("enabled", true)
            .put("profile", profile.key)
            .put("props", props)
            .put("serial", serial(context, vmId) ?: randomSerial())
            .put("androidId", androidId(context, vmId) ?: randomAndroidId())
            .toString()
    }

    /** 列表行 / 启动日志里展示的一行摘要。 */
    fun summary(context: Context, vmId: String): String {
        val profile = profile(selected(context, vmId))
        if (!profile.enabled) return "不伪装"
        val serial = serial(context, vmId) ?: "-"
        return "${profile.title} · 序列号 $serial"
    }
}
