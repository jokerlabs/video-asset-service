package com.example.asset.service;

import com.example.asset.dto.*;
import com.example.asset.exception.AssetNotFoundException;
import com.example.asset.model.Asset;
import com.example.asset.repository.AssetRepository;
import com.example.asset.util.AssetMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * 素材查询业务逻辑层。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AssetService {

    private final AssetRepository assetRepository;

    /**
     * 带过滤条件和排序的分页查询。
     */
    public PageResponse<AssetResponse> listAssets(AssetQueryRequest req) {
        validatePagination(req);
        try {
            AssetRepository.SearchResult result = assetRepository.search(req);
            List<AssetResponse> items = result.assets().stream()
                    .map(AssetMapper::toResponse)
                    .toList();
            return PageResponse.<AssetResponse>builder()
                    .total(result.total())
                    .page(req.getPage() == null ? 0 : req.getPage())
                    .size(req.getSize() == null ? 20 : req.getSize())
                    .items(items)
                    .build();
        } catch (IOException e) {
            log.error("ES 查询异常", e);
            throw new RuntimeException("Elasticsearch 查询失败：" + e.getMessage(), e);
        }
    }

    /**
     * 根据 ID 查询单条素材（全字段）。
     */
    public AssetResponse getAssetById(String id) {
        try {
            Asset asset = assetRepository.findById(id)
                    .orElseThrow(() -> new AssetNotFoundException(id));
            return AssetMapper.toResponse(asset);
        } catch (IOException e) {
            log.error("ES 查询异常，id={}", id, e);
            throw new RuntimeException("Elasticsearch 查询失败：" + e.getMessage(), e);
        }
    }

    /**
     * 根据 ID 查询单条素材（稀疏字段集）。
     */
    public AssetResponse getAssetByIdWithFields(String id, String fieldsParam) {
        List<String> fields = Arrays.stream(fieldsParam.split(","))
                .map(String::trim)
                .filter(f -> !f.isEmpty())
                .toList();

        try {
            Map<String, Object> source = assetRepository.findByIdWithFields(id, fields)
                    .orElseThrow(() -> new AssetNotFoundException(id));
            return AssetMapper.toSparseResponse(source, fields);
        } catch (IOException e) {
            log.error("ES 稀疏字段查询异常，id={}", id, e);
            throw new RuntimeException("Elasticsearch 查询失败：" + e.getMessage(), e);
        }
    }

    // ─── 参数校验 ──────────────────────────────────────────────────────────────

    private void validatePagination(AssetQueryRequest req) {
        if (req.getPage() != null && req.getPage() < 0) {
            throw new IllegalArgumentException("page 必须 >= 0");
        }
        if (req.getSize() != null && (req.getSize() < 1 || req.getSize() > 200)) {
            throw new IllegalArgumentException("size 必须在 1 到 200 之间");
        }
    }
}
