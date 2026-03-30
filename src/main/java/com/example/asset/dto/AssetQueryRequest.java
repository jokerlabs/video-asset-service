package com.example.asset.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * GET /assets 列表接口的查询参数。
 *
 * 过滤示例：
 *   ?status=approved
 *   ?uploader=张三
 *   ?file_size[lte]=524288000
 *   ?file_size[gte]=1048576
 *   ?tags=促销
 *   ?city=北京
 *   ?uploaded_at[gte]=1700000000000
 *
 * 排序示例：
 *   ?sort=uploaded_at:desc,file_size:asc
 *
 * 分页：
 *   ?page=0&size=20（默认 page=0，size=20）
 */
@Data
@Schema(description = "素材列表查询参数")
public class AssetQueryRequest {

    // ─── 过滤条件 ─────────────────────────────────────────────────────────────

    @Schema(description = "按审核状态过滤（pending / approved / rejected）", example = "approved")
    private String status;

    @Schema(description = "按上传人过滤（精确匹配）", example = "张三")
    private String uploader;

    @Schema(description = "按城市过滤（精确匹配）", example = "北京")
    private String city;

    @Schema(description = "按标签过滤（词项匹配）", example = "促销")
    private String tags;

    @Schema(description = "按投放平台过滤（精确匹配）", example = "千川")
    private String platform;

    @Schema(description = "按数据来源过滤（asset1 / asset2 / asset3）", example = "asset1")
    private String dataSource;

    @Schema(description = "标题关键词检索（全文匹配）", example = "冬季")
    private String title;

    // ─── 文件大小范围过滤 ─────────────────────────────────────────────────────

    @Schema(description = "文件大小（字节）>= 该值", example = "1048576")
    private Long fileSizeBytesGte;

    @Schema(description = "文件大小（字节）<= 该值", example = "524288000")
    private Long fileSizeBytesLte;

    // ─── 上传时间范围过滤（epoch 毫秒） ──────────────────────────────────────

    @Schema(description = "上传时间（epoch 毫秒）>= 该值")
    private Long uploadedAtGte;

    @Schema(description = "上传时间（epoch 毫秒）<= 该值")
    private Long uploadedAtLte;

    // ─── 排序 ─────────────────────────────────────────────────────────────────

    @Schema(description = "排序字段，格式：字段:asc|desc（逗号分隔）", example = "uploaded_at:desc,file_size_bytes:asc")
    private String sort;

    // ─── 分页 ─────────────────────────────────────────────────────────────────

    @Schema(description = "从 0 开始的页码", example = "0", defaultValue = "0")
    private Integer page = 0;

    @Schema(description = "每页条数（最大 200）", example = "20", defaultValue = "20")
    private Integer size = 20;
}
