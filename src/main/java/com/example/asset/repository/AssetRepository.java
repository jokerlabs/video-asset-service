package com.example.asset.repository;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldSort;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOptions;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.query_dsl.*;
import co.elastic.clients.elasticsearch.core.*;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.example.asset.dto.AssetQueryRequest;
import com.example.asset.model.Asset;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * "video_assets" 索引的 Elasticsearch 数据访问层。
 *
 * 索引名称可通过配置项指定：
 *   elasticsearch.index.name（默认：video_assets）
 */
@Repository
public class AssetRepository {

    private static final String DEFAULT_INDEX = "video_assets";

    private final ElasticsearchClient esClient;
    private final String indexName;

    public AssetRepository(ElasticsearchClient esClient,
                           @Value("${elasticsearch.index.name:" + DEFAULT_INDEX + "}") String indexName) {
        this.esClient = esClient;
        this.indexName = indexName;
    }

    // ─── 查询单条文档 ────────────────────────────────────────────────────────

    public Optional<Asset> findById(String id) throws IOException {
        GetResponse<Asset> response = esClient.get(g -> g
                .index(indexName)
                .id(id), Asset.class);

        if (!response.found()) return Optional.empty();
        Asset asset = response.source();
        if (asset != null) asset.setId(response.id());
        return Optional.ofNullable(asset);
    }

    /**
     * 查询单条文档并进行字段过滤（稀疏字段集）。
     * 返回原始 Map，由上层转换为 AssetResponse。
     */
    public Optional<java.util.Map<String, Object>> findByIdWithFields(String id,
                                                                        List<String> fields) throws IOException {
        GetResponse<java.util.Map> response = esClient.get(g -> g
                .index(indexName)
                .id(id)
                .sourceIncludes(fields), java.util.Map.class);

        if (!response.found()) return Optional.empty();
        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> data = response.source();
        if (data != null) data.put("id", response.id());
        return Optional.ofNullable(data);
    }

    // ─── 搜索文档 ─────────────────────────────────────────────────────────────

    public SearchResult search(AssetQueryRequest req) throws IOException {
        int from = (req.getPage() == null ? 0 : req.getPage())
                 * (req.getSize() == null ? 20 : req.getSize());
        int size  = req.getSize() == null ? 20 : Math.min(req.getSize(), 200);

        List<Query> must = buildMustClauses(req);
        Query boolQuery  = must.isEmpty()
                ? new MatchAllQuery.Builder().build()._toQuery()
                : BoolQuery.of(b -> b.must(must))._toQuery();

        List<SortOptions> sorts = buildSortOptions(req.getSort());

        List<SortOptions> finalSorts = sorts;
        SearchResponse<Asset> response = esClient.search(s -> {
            s.index(indexName)
             .from(from)
             .size(size)
             .query(boolQuery);
            if (!finalSorts.isEmpty()) s.sort(finalSorts);
            return s;
        }, Asset.class);

        List<Asset> assets = new ArrayList<>();
        for (Hit<Asset> hit : response.hits().hits()) {
            Asset a = hit.source();
            if (a != null) {
                a.setId(hit.id());
                assets.add(a);
            }
        }

        long total = response.hits().total() != null
                   ? response.hits().total().value() : 0L;
        return new SearchResult(total, assets);
    }

    // ─── 查询条件构建 ──────────────────────────────────────────────────────────

    private List<Query> buildMustClauses(AssetQueryRequest req) {
        List<Query> must = new ArrayList<>();

        addTermQuery(must, "status",     req.getStatus());
        addTermQuery(must, "uploader",   req.getUploader());
        addTermQuery(must, "city",       req.getCity());
        addTermQuery(must, "platform",   req.getPlatform());
        addTermQuery(must, "dataSource", req.getDataSource());
        addTermQuery(must, "tags",       req.getTags());

        if (req.getTitle() != null && !req.getTitle().isBlank()) {
            must.add(MatchQuery.of(m -> m.field("title").query(req.getTitle()))._toQuery());
        }

        // 文件大小范围过滤
        if (req.getFileSizeBytesGte() != null || req.getFileSizeBytesLte() != null) {
            Long gte = req.getFileSizeBytesGte();
            Long lte = req.getFileSizeBytesLte();
            must.add(RangeQuery.of(r -> {
                r.number(n -> {
                    n.field("fileSizeBytes");
                    if (gte != null) n.gte((double) gte);
                    if (lte != null) n.lte((double) lte);
                    return n;
                });
                return r;
            })._toQuery());
        }

        // 上传时间范围过滤
        if (req.getUploadedAtGte() != null || req.getUploadedAtLte() != null) {
            Long gte = req.getUploadedAtGte();
            Long lte = req.getUploadedAtLte();
            must.add(RangeQuery.of(r -> {
                r.number(n -> {
                    n.field("uploadedAt");
                    if (gte != null) n.gte((double) gte);
                    if (lte != null) n.lte((double) lte);
                    return n;
                });
                return r;
            })._toQuery());
        }

        return must;
    }

    private void addTermQuery(List<Query> clauses, String field, String value) {
        if (value != null && !value.isBlank()) {
            clauses.add(TermQuery.of(t -> t.field(field).value(FieldValue.of(value)))._toQuery());
        }
    }

    /**
     * 将排序字符串（如 "uploaded_at:desc,file_size_bytes:asc"）解析为 ES SortOptions 列表。
     */
    private List<SortOptions> buildSortOptions(String sortParam) {
        List<SortOptions> result = new ArrayList<>();
        if (sortParam == null || sortParam.isBlank()) return result;

        for (String clause : sortParam.split(",")) {
            String[] parts = clause.trim().split(":");
            String field = parts[0].trim();
            SortOrder order = (parts.length > 1 && "desc".equalsIgnoreCase(parts[1].trim()))
                            ? SortOrder.Desc : SortOrder.Asc;
            result.add(SortOptions.of(so -> so.field(FieldSort.of(f -> f.field(field).order(order)))));
        }
        return result;
    }

    // ─── 内部结果封装 ──────────────────────────────────────────────────────────

    public record SearchResult(long total, List<Asset> assets) {}
}
