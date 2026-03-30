package com.example.asset;

import com.example.asset.util.AssetNormaliser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AssetNormaliserTest {

    // ─── 状态归一化测试 ──────────────────────────────────────────────────────────

    @Test
    void normaliseStatus_chinese() {
        assertEquals("approved", AssetNormaliser.normaliseStatus("已通过"));
        assertEquals("approved", AssetNormaliser.normaliseStatus("通过"));
        assertEquals("rejected", AssetNormaliser.normaliseStatus("已拒绝"));
        assertEquals("pending",  AssetNormaliser.normaliseStatus("待审核"));
    }

    @Test
    void normaliseStatus_english() {
        assertEquals("approved", AssetNormaliser.normaliseStatus("APPROVED"));
        assertEquals("rejected", AssetNormaliser.normaliseStatus("Reject"));
        assertEquals("pending",  AssetNormaliser.normaliseStatus("PENDING"));
    }

    // ─── 文件大小归一化测试 ─────────────────────────────────────────────────────

    @Test
    void normaliseFileSize_MB_embedded() {
        Long bytes = AssetNormaliser.normaliseFileSizeToBytes("63.76MB", null);
        assertNotNull(bytes);
        // 63.76 × 1024 × 1024 ≈ 66846474
        assertTrue(bytes > 66_000_000 && bytes < 67_000_000);
    }

    @Test
    void normaliseFileSize_KB_explicit() {
        Long bytes = AssetNormaliser.normaliseFileSizeToBytes("582144", "KB");
        assertNotNull(bytes);
        assertEquals(582144L * 1024, bytes);
    }

    @Test
    void normaliseFileSize_rawBytes() {
        Long bytes = AssetNormaliser.normaliseFileSizeToBytes("106268720");
        assertEquals(106268720L, bytes);
    }

    // ─── 标签解析测试 ─────────────────────────────────────────────────────────

    @Test
    void normaliseTags_semicolon() {
        List<String> tags = AssetNormaliser.normaliseTags("节日;促销");
        assertEquals(List.of("节日", "促销"), tags);
    }

    @Test
    void normaliseTags_comma() {
        List<String> tags = AssetNormaliser.normaliseTags("生活,搞笑,测评");
        assertEquals(List.of("生活", "搞笑", "测评"), tags);
    }

    @Test
    void normaliseTags_pythonList() {
        List<String> tags = AssetNormaliser.normaliseTags("['品牌', '测评', '节日']");
        assertEquals(List.of("品牌", "测评", "节日"), tags);
    }

    // ─── 日期解析测试 ─────────────────────────────────────────────────────────

    @Test
    void parseDateToEpochMillis_valid() {
        Long ms = AssetNormaliser.parseDateToEpochMillis("2024/9/5");
        assertNotNull(ms);
        assertTrue(ms > 0);
    }

    @Test
    void parseDateTimeToEpochMillis_valid() {
        Long ms = AssetNormaliser.parseDateTimeToEpochMillis("2024/5/1 19:00");
        assertNotNull(ms);
        assertTrue(ms > 0);
    }

    @Test
    void parseUnixSeconds_valid() {
        Long ms = AssetNormaliser.parseUnixSecondsToEpochMillis("1715336373");
        assertEquals(1715336373L * 1000, ms);
    }
}
