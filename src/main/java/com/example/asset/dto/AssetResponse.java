package com.example.asset.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * 单条素材响应 DTO。
 * 支持稀疏字段集：当请求中指定 {@code fields} 时，
 * 仅通过 {@code sparseData} 返回匹配字段。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AssetResponse {

    private String id;
    private String sourceId;
    private String title;
    private String uploader;
    private Long uploadedAt;
    private Long fileSizeBytes;
    private String status;
    private List<String> tags;
    private String reviewer;
    private String city;
    private String remark;
    private Integer durationSec;
    private String platform;
    private Double spend;
    private String resolution;
    private String dataSource;

    /**
     * 仅在请求稀疏字段集时使用；此时其他所有字段均为 null。
     */
    private Map<String, Object> sparseData;
}
