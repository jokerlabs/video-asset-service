package com.example.asset.util;

import com.example.asset.model.Asset;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 字段值归一化工具类，将三份 CSV 数据集中的原始字段值统一转换为 Asset 模型所需格式，再写入 ES。
 */
public final class AssetNormaliser {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    // yyyy/M/d  例：2024/9/5
    private static final DateTimeFormatter FMT_DATE =
            DateTimeFormatter.ofPattern("yyyy/M/d");
    // yyyy/M/d H:mm  例：2024/5/1 19:00
    private static final DateTimeFormatter FMT_DATETIME =
            DateTimeFormatter.ofPattern("yyyy/M/d H:mm");

    // Python 列表字符串 例：['品牌', '测评']
    private static final Pattern PYTHON_LIST = Pattern.compile("'([^']*)'");

    private AssetNormaliser() {}

    // ─── 状态归一化 ─────────────────────────────────────────────────────────────

    /**
     * 将原始状态字符串归一化为：pending / approved / rejected 之一。
     */
    public static String normaliseStatus(String raw) {
        if (raw == null || raw.isBlank()) return "pending";
        return switch (raw.trim().toLowerCase()) {
            case "pending", "待审核"  -> "pending";
            case "approved", "通过", "已通过", "approve" -> "approved";
            case "rejected", "reject", "已拒绝", "拒绝"   -> "rejected";
            default -> raw.trim().toLowerCase();
        };
    }

    // ─── 时间戳归一化 ─────────────────────────────────────────────────────────────

    /** 将 "yyyy/M/d" 日期字符串解析为 epoch 毫秒（Asia/Shanghai 零点） */
    public static Long parseDateToEpochMillis(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            LocalDate date = LocalDate.parse(raw.trim(), FMT_DATE);
            return date.atStartOfDay(ZONE).toInstant().toEpochMilli();
        } catch (Exception e) {
            return null;
        }
    }

    /** 将 "yyyy/M/d H:mm" 日期时间字符串解析为 epoch 毫秒 */
    public static Long parseDateTimeToEpochMillis(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            LocalDateTime dt = LocalDateTime.parse(raw.trim(), FMT_DATETIME);
            return dt.atZone(ZONE).toInstant().toEpochMilli();
        } catch (Exception e) {
            return null;
        }
    }

    /** 将 Unix 时间戳（秒）字符串解析为 epoch 毫秒 */
    public static Long parseUnixSecondsToEpochMillis(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Long.parseLong(raw.trim()) * 1000L;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ─── 文件大小归一化 ───────────────────────────────────────────────────────────

    /**
     * 将文件大小归一化为字节数。
     *
     * asset1："63.76MB"（大小和单位合并）
     * asset2：size=541.2，size_unit=MB（或 KB）
     * asset3：file_size_bytes 已为字节
     */
    public static Long normaliseFileSizeToBytes(String sizeStr, String unit) {
        if (sizeStr == null || sizeStr.isBlank()) return null;

        // 提取内嵌单位后缀（例 "63.76MB" → 63.76，MB）
        String s = sizeStr.trim();
        if (unit == null || unit.isBlank()) {
            if (s.toUpperCase().endsWith("MB")) {
                unit = "MB";
                s = s.substring(0, s.length() - 2);
            } else if (s.toUpperCase().endsWith("KB")) {
                unit = "KB";
                s = s.substring(0, s.length() - 2);
            } else {
                unit = "BYTES";
            }
        }

        try {
            double value = Double.parseDouble(s);
            return switch (unit.trim().toUpperCase()) {
                case "MB" -> Math.round(value * 1024 * 1024);
                case "KB" -> Math.round(value * 1024);
                default   -> Math.round(value);
            };
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** asset3 文件大小已为原始字节数，直接解析 */
    public static Long normaliseFileSizeToBytes(String rawBytes) {
        return normaliseFileSizeToBytes(rawBytes, "BYTES");
    }

    // ─── 标签归一化 ───────────────────────────────────────────────────────────────

    /**
     * 将标签字符串从以下任意格式解析为列表：
     *  - 分号分隔："节日;促销"
     *  - 逗号分隔："生活,搞笑,测评"
     *  - Python 列表字符串："['品牌', '测评', '节日']"
     */
    public static List<String> normaliseTags(String raw) {
        if (raw == null || raw.isBlank()) return List.of();

        String trimmed = raw.trim();

        // Python 列表格式
        if (trimmed.startsWith("[")) {
            Matcher m = PYTHON_LIST.matcher(trimmed);
            List<String> result = new ArrayList<>();
            while (m.find()) {
                String tag = m.group(1).trim();
                if (!tag.isEmpty()) result.add(tag);
            }
            return result;
        }

        // 分号分隔
        if (trimmed.contains(";")) {
            return Arrays.stream(trimmed.split(";"))
                    .map(String::trim)
                    .filter(t -> !t.isEmpty())
                    .collect(Collectors.toList());
        }

        // 逗号分隔
        return Arrays.stream(trimmed.split(","))
                .map(String::trim)
                .filter(t -> !t.isEmpty())
                .collect(Collectors.toList());
    }

    // ─── 通用辅助方法 ─────────────────────────────────────────────────────────────

    public static String trimSafe(String s) {
        return s == null ? null : s.trim().isEmpty() ? null : s.trim();
    }

    public static Integer parseIntSafe(String s) {
        if (s == null || s.isBlank()) return null;
        try { return Integer.parseInt(s.trim()); }
        catch (NumberFormatException e) { return null; }
    }

    public static Double parseDoubleSafe(String s) {
        if (s == null || s.isBlank() || s.equalsIgnoreCase("N/A")) return null;
        try { return Double.parseDouble(s.trim()); }
        catch (NumberFormatException e) { return null; }
    }
}
