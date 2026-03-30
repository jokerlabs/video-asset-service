package com.example.asset.controller;

import com.example.asset.dto.*;
import com.example.asset.service.AssetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

/**
 * 视频素材只读 REST API（Part B）。
 *
 * <pre>
 * GET  /assets                   – 列表查询，支持过滤 + 排序 + 分页
 * GET  /assets/:id               – 单条记录（全字段）
 * GET  /assets/:id?fields=a,b,c  – 单条记录（稀疏字段集）
 * </pre>
 *
 * 过滤参数（均为可选，可组合使用）：
 *   status            精确匹配   例：approved
 *   uploader          精确匹配   例：张三
 *   city              精确匹配   例：北京
 *   tags              词项匹配   例：促销
 *   platform          精确匹配   例：千川
 *   data_source       精确匹配   例：asset1
 *   title             全文检索   例：冬季
 *   file_size[lte]    字节数     例：524288000
 *   file_size[gte]    字节数     例：1048576
 *   uploaded_at[gte]  epoch 毫秒
 *   uploaded_at[lte]  epoch 毫秒
 *
 * 排序：
 *   sort=uploaded_at:desc,file_size_bytes:asc
 *
 * 分页：
 *   page=0&size=20
 */
@Tag(name = "素材接口", description = "视频素材只读接口")
@RestController
@RequestMapping("/assets")
@RequiredArgsConstructor
public class AssetController {

    private final AssetService assetService;

    // ─── 列表查询 ─────────────────────────────────────────────────────────────

    @Operation(summary = "查询素材列表，支持过滤、排序、分页")
    @GetMapping
    public ResponseEntity<PageResponse<AssetResponse>> listAssets(
            // --- 过滤参数 ---
            @Parameter(description = "审核状态：pending / approved / rejected")
            @RequestParam(required = false) String status,

            @Parameter(description = "上传人（精确匹配）")
            @RequestParam(required = false) String uploader,

            @Parameter(description = "城市（精确匹配）")
            @RequestParam(required = false) String city,

            @Parameter(description = "标签（词项匹配）")
            @RequestParam(required = false) String tags,

            @Parameter(description = "投放平台（精确匹配）")
            @RequestParam(required = false) String platform,

            @Parameter(description = "数据来源：asset1 / asset2 / asset3")
            @RequestParam(name = "data_source", required = false) String dataSource,

            @Parameter(description = "标题关键词（全文检索）")
            @RequestParam(required = false) String title,

            // --- 文件大小范围过滤 ---
            @Parameter(description = "文件大小（字节）>= 该值")
            @RequestParam(name = "file_size[gte]", required = false) Long fileSizeGte,

            @Parameter(description = "文件大小（字节）<= 该值")
            @RequestParam(name = "file_size[lte]", required = false) Long fileSizeLte,

            // --- 上传时间范围过滤 ---
            @Parameter(description = "上传时间（epoch 毫秒）>= 该值")
            @RequestParam(name = "uploaded_at[gte]", required = false) Long uploadedAtGte,

            @Parameter(description = "上传时间（epoch 毫秒）<= 该值")
            @RequestParam(name = "uploaded_at[lte]", required = false) Long uploadedAtLte,

            // --- 排序 ---
            @Parameter(description = "排序字段，格式：字段:asc|desc（逗号分隔），例：uploaded_at:desc,file_size_bytes:asc")
            @RequestParam(required = false) String sort,

            // --- 分页 ---
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        AssetQueryRequest req = new AssetQueryRequest();
        req.setStatus(status);
        req.setUploader(uploader);
        req.setCity(city);
        req.setTags(tags);
        req.setPlatform(platform);
        req.setDataSource(dataSource);
        req.setTitle(title);
        req.setFileSizeBytesGte(fileSizeGte);
        req.setFileSizeBytesLte(fileSizeLte);
        req.setUploadedAtGte(uploadedAtGte);
        req.setUploadedAtLte(uploadedAtLte);
        req.setSort(sort);
        req.setPage(page);
        req.setSize(size);

        return ResponseEntity.ok(assetService.listAssets(req));
    }

    // ─── 单条记录 ─────────────────────────────────────────────────────────────

    @Operation(summary = "根据 ID 获取单条素材（支持 ?fields= 稀疏字段集返回）")
    @GetMapping("/{id}")
    public ResponseEntity<AssetResponse> getAssetById(
            @PathVariable String id,
            @Parameter(description = "逗号分隔的字段名，用于稀疏返回，例：title,status,uploader")
            @RequestParam(required = false) String fields
    ) {
        AssetResponse response = StringUtils.hasText(fields)
                ? assetService.getAssetByIdWithFields(id, fields)
                : assetService.getAssetById(id);
        return ResponseEntity.ok(response);
    }
}
