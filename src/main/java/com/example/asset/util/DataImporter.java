package com.example.asset.util;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.indices.CreateIndexRequest;
import co.elastic.clients.elasticsearch.indices.ExistsRequest;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.core.bulk.BulkOperation;
import co.elastic.clients.elasticsearch.core.bulk.IndexOperation;
import com.example.asset.model.Asset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 一次性 CSV 数据导入工具，将三份 CSV 文件批量写入 Elasticsearch。
 *
 * 使用方式：在应用启动时或通过专用接口调用 importAll() 一次即可。
 *
 * CSV 列映射说明：
 *
 * asset1.csv：
 *   素材编号, 标题, 上传人, 上传日期(yyyy/M/d), 文件大小(MB), 审核状态,
 *   标签(;分隔), 审核人, 所在城市, 备注
 *
 * asset2.csv：
 *   ID, 素材title, 上传者, timestamp(unix-s), size, size_unit, review_status,
 *   tags(python-list), 城市, duration_sec, 投放平台
 *
 * asset3.csv：
 *   asset_id, title, uploader, uploaded_at(yyyy/M/d H:mm), file_size_bytes,
 *   status, tags(comma), city, spend, platform, resolution
 */
@Component
public class DataImporter {

    private static final Logger log = LoggerFactory.getLogger(DataImporter.class);

    private final ElasticsearchClient esClient;
    private final String indexName;

    public DataImporter(ElasticsearchClient esClient,
                        @Value("${elasticsearch.index.name:video_assets}") String indexName) {
        this.esClient  = esClient;
        this.indexName = indexName;
    }

    // ─── 公共入口 ─────────────────────────────────────────────────────────────

    public void importAll() throws IOException {
        ensureIndex();
        List<Asset> all = new ArrayList<>();
        all.addAll(readAsset1());
        all.addAll(readAsset2());
        all.addAll(readAsset3());
        bulkIndex(all);
        log.info("导入完成 – 共 {} 条文档已写入索引 '{}'", all.size(), indexName);
    }

    // ─── 索引创建 ─────────────────────────────────────────────────────────────

    private void ensureIndex() throws IOException {
        boolean exists = esClient.indices().exists(
                ExistsRequest.of(r -> r.index(indexName))).value();
        if (exists) {
            log.info("索引 '{}' 已存在，跳过创建。", indexName);
            return;
        }

        // 从 classpath 加载 mapping 配置
        InputStream mappingStream = new ClassPathResource("es-index-mapping.json").getInputStream();
        esClient.indices().create(CreateIndexRequest.of(r -> r
                .index(indexName)
                .withJson(mappingStream)));
        log.info("索引 '{}' 创建成功。", indexName);
    }

    // ─── CSV 解析 ─────────────────────────────────────────────────────────────

    private List<Asset> readAsset1() throws IOException {
        List<Asset> assets = new ArrayList<>();
        // 素材编号,标题,上传人,上传日期,文件大小(MB),审核状态,标签,审核人,所在城市,备注
        try (BufferedReader br = openCsv("asset1.csv")) {
            br.readLine(); // 跳过表头
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] c = splitCsv(line);
                if (c.length < 6) continue;

                Asset a = Asset.builder()
                        .id("a1_" + trim(c[0]))
                        .sourceId(trim(c[0]))
                        .title(trim(c[1]))
                        .uploader(trim(c[2]))
                        .uploadedAt(AssetNormaliser.parseDateToEpochMillis(trim(c[3])))
                        .fileSizeBytes(AssetNormaliser.normaliseFileSizeToBytes(trim(c[4]), null))
                        .status(AssetNormaliser.normaliseStatus(trim(c[5])))
                        .tags(AssetNormaliser.normaliseTags(c.length > 6 ? trim(c[6]) : null))
                        .reviewer(c.length > 7 ? AssetNormaliser.trimSafe(c[7]) : null)
                        .city(c.length > 8 ? AssetNormaliser.trimSafe(c[8]) : null)
                        .remark(c.length > 9 ? AssetNormaliser.trimSafe(c[9]) : null)
                        .dataSource("asset1")
                        .build();
                assets.add(a);
            }
        }
        log.info("asset1.csv → {} 条记录", assets.size());
        return assets;
    }

    private List<Asset> readAsset2() throws IOException {
        List<Asset> assets = new ArrayList<>();
        // ID,素材title,上传者,timestamp,size,size_unit,review_status,tags,城市,duration_sec,投放平台
        try (BufferedReader br = openCsv("asset2.csv")) {
            br.readLine(); // 跳过表头
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] c = splitCsv(line);
                if (c.length < 7) continue;

                Asset a = Asset.builder()
                        .id("a2_" + trim(c[0]))
                        .sourceId(trim(c[0]))
                        .title(AssetNormaliser.trimSafe(c[1]))
                        .uploader(trim(c[2]))
                        .uploadedAt(AssetNormaliser.parseUnixSecondsToEpochMillis(trim(c[3])))
                        .fileSizeBytes(AssetNormaliser.normaliseFileSizeToBytes(trim(c[4]),
                                c.length > 5 ? trim(c[5]) : null))
                        .status(AssetNormaliser.normaliseStatus(trim(c[6])))
                        .tags(AssetNormaliser.normaliseTags(c.length > 7 ? trim(c[7]) : null))
                        .city(c.length > 8 ? AssetNormaliser.trimSafe(c[8]) : null)
                        .durationSec(c.length > 9 ? AssetNormaliser.parseIntSafe(trim(c[9])) : null)
                        .platform(c.length > 10 ? AssetNormaliser.trimSafe(c[10]) : null)
                        .dataSource("asset2")
                        .build();
                assets.add(a);
            }
        }
        log.info("asset2.csv → {} 条记录", assets.size());
        return assets;
    }

    private List<Asset> readAsset3() throws IOException {
        List<Asset> assets = new ArrayList<>();
        // asset_id,title,uploader,uploaded_at,file_size_bytes,status,tags,city,spend,platform,resolution
        try (BufferedReader br = openCsv("asset3.csv")) {
            br.readLine(); // 跳过表头
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] c = splitCsv(line);
                if (c.length < 6) continue;

                Asset a = Asset.builder()
                        .id("a3_" + trim(c[0]))
                        .sourceId(trim(c[0]))
                        .title(AssetNormaliser.trimSafe(c[1]))
                        .uploader(trim(c[2]))
                        .uploadedAt(AssetNormaliser.parseDateTimeToEpochMillis(trim(c[3])))
                        .fileSizeBytes(AssetNormaliser.normaliseFileSizeToBytes(trim(c[4])))
                        .status(AssetNormaliser.normaliseStatus(trim(c[5])))
                        .tags(AssetNormaliser.normaliseTags(c.length > 6 ? trim(c[6]) : null))
                        .city(c.length > 7 ? AssetNormaliser.trimSafe(c[7]) : null)
                        .spend(c.length > 8 ? AssetNormaliser.parseDoubleSafe(trim(c[8])) : null)
                        .platform(c.length > 9 ? AssetNormaliser.trimSafe(c[9]) : null)
                        .resolution(c.length > 10 ? AssetNormaliser.trimSafe(c[10]) : null)
                        .dataSource("asset3")
                        .build();
                assets.add(a);
            }
        }
        log.info("asset3.csv → {} 条记录", assets.size());
        return assets;
    }

    // ─── 批量索引 ─────────────────────────────────────────────────────────────

    private void bulkIndex(List<Asset> assets) throws IOException {
        List<BulkOperation> ops = assets.stream()
                .map(a -> BulkOperation.of(op -> op.index(
                        IndexOperation.of(i -> i.index(indexName).id(a.getId()).document(a)))))
                .toList();

        BulkRequest bulkRequest = BulkRequest.of(r -> r.operations(ops));
        BulkResponse response = esClient.bulk(bulkRequest);
        if (response.errors()) {
            log.warn("批量索引完成，但存在部分错误，请检查各条目响应详情。");
        }
    }

    // ─── CSV 工具方法 ──────────────────────────────────────────────────────────

    private BufferedReader openCsv(String filename) throws IOException {
        // 优先从 classpath 加载，其次从工作目录读取
        try {
            InputStream is = new ClassPathResource(filename).getInputStream();
            return new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return new BufferedReader(new FileReader(filename, StandardCharsets.UTF_8));
        }
    }

    /**
     * 简单 CSV 分割，支持包含逗号的双引号字段。
     */
    private String[] splitCsv(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                inQuotes = !inQuotes;
            } else if (ch == ',' && !inQuotes) {
                tokens.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(ch);
            }
        }
        tokens.add(sb.toString());
        return tokens.toArray(new String[0]);
    }

    private String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
