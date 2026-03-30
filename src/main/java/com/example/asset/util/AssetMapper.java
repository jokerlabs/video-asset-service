package com.example.asset.util;

import com.example.asset.dto.AssetResponse;
import com.example.asset.model.Asset;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Asset 模型 → AssetResponse DTO 转换工具类。
 * 支持全字段映射和稀疏字段集映射。
 */
public final class AssetMapper {

    private AssetMapper() {}

    /** 全字段映射。 */
    public static AssetResponse toResponse(Asset asset) {
        if (asset == null) return null;
        return AssetResponse.builder()
                .id(asset.getId())
                .sourceId(asset.getSourceId())
                .title(asset.getTitle())
                .uploader(asset.getUploader())
                .uploadedAt(asset.getUploadedAt())
                .fileSizeBytes(asset.getFileSizeBytes())
                .status(asset.getStatus())
                .tags(asset.getTags())
                .reviewer(asset.getReviewer())
                .city(asset.getCity())
                .remark(asset.getRemark())
                .durationSec(asset.getDurationSec())
                .platform(asset.getPlatform())
                .spend(asset.getSpend())
                .resolution(asset.getResolution())
                .dataSource(asset.getDataSource())
                .build();
    }

    /**
     * 从 ES 原始 source Map 进行稀疏字段集映射。
     * 仅填充 {@code sparseData} 字段，其余字段为 null。
     */
    public static AssetResponse toSparseResponse(Map<String, Object> source, List<String> fields) {
        Map<String, Object> filtered = new LinkedHashMap<>();
        for (String field : fields) {
            if (source.containsKey(field)) {
                filtered.put(field, source.get(field));
            }
        }
        // 始终包含 id 字段
        if (source.containsKey("id")) {
            filtered.put("id", source.get("id"));
        }
        return AssetResponse.builder().sparseData(filtered).build();
    }
}
