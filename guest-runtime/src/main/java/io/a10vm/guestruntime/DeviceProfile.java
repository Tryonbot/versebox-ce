package io.a10vm.guestruntime;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONObject;

/**
 * 机型伪装：把用户选中的机型身份（品牌/型号/fingerprint/序列号/Android ID）写进客体。
 *
 * <p>为什么走 guest.prop：客体的 `ro.*` 属性由 init 的 seed-properties 从这份文件播种
 * （与本仓库 `applyDisplayDensity` 改 `ro.sf.lcd_density` 完全同一条链），所以在
 * `prepare()` 之后覆盖对应行，就能让 `Build.MODEL`、`Build.FINGERPRINT`、`SystemProperties`
 * 全部返回伪装值，且**只影响这一台虚拟机**。
 *
 * <p>为什么不用 mount/namespace 覆盖：本项目不需要 root，走属性播种是最低成本、
 * 且能真实穿透到 Java 层 `android.os.Build` 的做法（读的就是这几个属性）。
 *
 * <p>哪些属性禁止改：`ro.hardware`、`ro.build.version.*`、`ro.vndk*`、`ro.apex*`、
 * `ro.zygote`、`ro.sf.lcd_density` 等是运行时自身依赖的开关，被伪装覆盖会直接起不来，
 * 因此这里做前缀黑名单，命中即跳过而不是整包失败。
 */
final class DeviceProfile {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_.\\-]{1,96}");

    /** 运行时依赖的关键属性：伪装包一旦指向它们就丢弃，避免把系统改到起不来。 */
    private static final List<String> RESERVED = Arrays.asList(
            "ro.hardware", "ro.build.version", "ro.vndk", "ro.vendor.vndk", "ro.apex",
            "ro.crypto", "ro.zygote", "ro.debuggable", "ro.kernel", "ro.sf.lcd_density",
            "ro.secure", "ro.adb", "ctl.", "ro.boot.hardware", "ro.product.cpu");

    private DeviceProfile() {}

    static void apply(String json, File instanceDirectory, File rootfs, StartupLog log) throws Exception {
        if (json == null || json.trim().isEmpty()) return;
        JSONObject payload = new JSONObject(json);
        if (!payload.optBoolean("enabled", false)) {
            log.record("SPOOF", "机型伪装：未启用");
            return;
        }
        Map<String, String> wanted = new LinkedHashMap<>();
        JSONObject props = payload.optJSONObject("props");
        if (props != null) {
            for (Iterator<String> keys = props.keys(); keys.hasNext(); ) {
                String key = keys.next();
                String value = props.optString(key, "");
                if (!NAME.matcher(key).matches() || value.isEmpty()) continue;
                if (reserved(key)) continue;
                wanted.put(key, value);
            }
        }
        String serial = payload.optString("serial", "");
        if (!serial.isEmpty() && NAME.matcher(serial).matches()) {
            wanted.put("ro.serialno", serial);
            wanted.put("ro.boot.serialno", serial);
        }
        if (wanted.isEmpty()) {
            log.record("SPOOF", "机型伪装：伪装包为空，已跳过");
            return;
        }
        writeProperties(new File(instanceDirectory, "guest.prop"), wanted);
        int patched = patchAndroidId(rootfs, payload.optString("androidId", ""));
        log.record("SPOOF", "机型伪装已写入 " + wanted.size() + " 条属性 "
                + wanted.getOrDefault("ro.product.model", "?") + " / "
                + wanted.getOrDefault("ro.product.brand", "?")
                + (patched > 0 ? "，Android ID 已替换" : "，Android ID 未替换（首次开机前无 settings 库）"));
    }

    private static boolean reserved(String key) {
        for (String prefix : RESERVED) if (key.startsWith(prefix)) return true;
        return false;
    }

    /** 覆盖 guest.prop 里的同名行，缺行则追加；整体原子替换，绝不出现半个文件。 */
    private static void writeProperties(File prop, Map<String, String> values) throws Exception {
        List<String> lines = prop.isFile()
                ? Files.readAllLines(prop.toPath(), StandardCharsets.UTF_8)
                : new java.util.ArrayList<>();
        Map<String, Boolean> replaced = new LinkedHashMap<>();
        for (int i = 0; i < lines.size(); ++i) {
            String line = lines.get(i);
            int separator = line.indexOf('=');
            if (separator <= 0) continue;
            String key = line.substring(0, separator).trim();
            String value = values.get(key);
            if (value == null) continue;
            lines.set(i, key + "=" + value);
            replaced.put(key, Boolean.TRUE);
        }
        for (Map.Entry<String, String> entry : values.entrySet()) {
            if (!replaced.containsKey(entry.getKey())) lines.add(entry.getKey() + "=" + entry.getValue());
        }
        File staging = new File(prop.getParentFile(), "guest.prop.device");
        Files.write(staging.toPath(), lines, StandardCharsets.UTF_8);
        Files.move(staging.toPath(), prop.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    /**
     * Android ID 不在属性里，而是落在客体的 `data/system/users/0/settings_secure.xml`。
     * 该文件首次开机前不存在（由 SettingsProvider 生成），此时只记日志：第二次启动起生效。
     */
    private static int patchAndroidId(File rootfs, String androidId) throws Exception {
        if (androidId == null || !NAME.matcher(androidId).matches()) return 0;
        File secure = new File(rootfs, "data/system/users/0/settings_secure.xml");
        if (!secure.isFile()) return 0;
        String text = new String(Files.readAllBytes(secure.toPath()), StandardCharsets.UTF_8);
        Matcher matcher = Pattern.compile("(name=\"android_id\"[^>]*?value=\")([^\"]*)(\")").matcher(text);
        if (!matcher.find()) return 0;
        String updated = matcher.replaceFirst("$1" + Matcher.quoteReplacement(androidId) + "$3");
        if (updated.equals(text)) return 0;
        File staging = new File(secure.getParentFile(), "settings_secure.xml.spoof");
        Files.write(staging.toPath(), updated.getBytes(StandardCharsets.UTF_8));
        Files.move(staging.toPath(), secure.toPath(), StandardCopyOption.REPLACE_EXISTING);
        return 1;
    }
}
