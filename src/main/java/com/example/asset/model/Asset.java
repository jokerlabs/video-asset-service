package com.example.asset.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 统一素材文档模型，对应 ES 索引 "video_assets"。
 *
 * 字段来源：
 *  - asset1.csv : 素材编号, 标题, 上传人, 上传日期(yyyy/M/d), 文件大小(MB), 审核状态, 标签(;分隔), 审核人, 所在城市, 备注
 *  - asset2.csv : ID, 素材title, 上传者, timestamp(unix), size+size_unit, review_status, tags(list-str), 城市, duration_sec, 投放平台
 *  - asset3.csv : asset_id, title, uploader, uploaded_at(yyyy/M/d HH:mm), file_size_bytes, status, tags(comma), city, spend, platform, resolution
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Asset {

    /** ES 文档唯一 ID（由来源 id + 数据集前缀生成） */
    private String id;

    /** 原始来源 ID（A0001 / vid0001 / asset_001） */
    private String sourceId;

    /** 素材标题 */
    private String title;

    /** 上传人 */
    private String uploader;

    /** 上传时间戳（epoch 毫秒，UTC），已从各来源格式统一转换 */
    private Long uploadedAt;

    /** 文件大小（字节），已从 MB / KB / 字节 统一转换 */
    private Long fileSizeBytes;

    /** 审核状态，统一为：pending / approved / rejected */
    private String status;

    /** 标签列表（由分号 / 逗号 / Python 列表字符串拆分而来） */
    private List<String> tags;

    /** 审核人（仅 asset1 存在） */
    private String reviewer;

    /** 所在城市 */
    private String city;

    /** 备注（仅 asset1 存在） */
    private String remark;

    /** 视频时长（秒，仅 asset2 存在） */
    private Integer durationSec;

    /** 投放平台（千川 / 巨量引擎等，asset2/asset3 存在） */
    private String platform;

    /** 广告消耗金额（仅 asset3 存在） */
    private Double spend;

    /** 分辨率（如 1080x1920，仅 asset3 存在） */
    private String resolution;

    /** 数据来源标识：asset1 / asset2 / asset3 */
    private String dataSource;
}
