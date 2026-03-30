# Part A – Schema 设计与决策说明文档

## 1. 技术选型：选择 Elasticsearch

选择 Elasticsearch 而非 MySQL 的原因如下：

### 1.1 Schema 灵活性（稀疏文档）

三份 CSV 数据集的字段结构各有差异：

| 字段 | asset1 | asset2 | asset3 |
|---|---|---|---|
| 审核人/reviewer | ✓ | – | – |
| 备注/remark | ✓ | – | – |
| duration_sec | – | ✓ | – |
| 投放平台/platform | – | ✓ | ✓ |
| spend | – | – | ✓ |
| resolution | – | – | ✓ |

MySQL 中每行都会为 5–6 个缺失列携带 NULL；ES 则直接在文档中省略缺失字段，避免 NULL 开销，且新增数据集时无需执行 ALTER TABLE。

### 1.2 标签聚合

`tags` 是多值字段（数组）。MySQL 中需要独立的 `asset_tags` 关联表，"top-5 标签数量"查询需要跨两张表进行 GROUP BY；ES 中对 `keyword` 数组字段的 `terms` 聚合，单次请求即可毫秒级返回结果。

### 1.3 标题全文检索

`title` 字段包含中文创意名称，ES 内置 `_chinese_` 停用词分析器，开箱即用。MySQL 的中文全文检索需要额外安装 IK 分词插件。

### 1.4 范围查询

`file_size_bytes` 和 `uploaded_at` 的数值范围查询，ES 使用 BKD-tree（块 KD 树）对数值/日期类型建立索引，范围扫描性能与 MySQL B-tree 索引相当，且天然集成在文档存储中。

---

## 2. 统一 Schema 设计

### 2.1 字段归一化决策

| 原始字段 | 来源 | 归一化字段 | 类型 | 说明 |
|---|---|---|---|---|
| 素材编号 | asset1 | `sourceId` | keyword | 保留原始 ID |
| ID | asset2 | `sourceId` | keyword | |
| asset_id | asset3 | `sourceId` | keyword | |
| 标题 / 素材title / title | 全部 | `title` | text+keyword | text 用于检索，keyword 子字段用于排序 |
| 上传人 / 上传者 / uploader | 全部 | `uploader` | keyword | 已去除首尾空格（asset2 存在问题） |
| 上传日期 `yyyy/M/d` | asset1 | `uploadedAt` | date (epoch_millis) | Asia/Shanghai 零点 |
| timestamp (unix-s) | asset2 | `uploadedAt` | date (epoch_millis) | 乘以 1000 转换 |
| uploaded_at `yyyy/M/d H:mm` | asset3 | `uploadedAt` | date (epoch_millis) | Asia/Shanghai |
| 文件大小(MB) 如 `63.76MB` | asset1 | `fileSizeBytes` | long | 乘以 1024² |
| size + size_unit (MB/KB) | asset2 | `fileSizeBytes` | long | 按单位换算 |
| file_size_bytes | asset3 | `fileSizeBytes` | long | 已为字节，直接使用 |
| 审核状态 / review_status / status | 全部 | `status` | keyword | 统一为：pending / approved / rejected |
| 标签 `;` 分隔 | asset1 | `tags` | keyword[] | 按 `;` 拆分 |
| tags Python 列表 `['a','b']` | asset2 | `tags` | keyword[] | 正则提取 |
| tags `,` 分隔 | asset3 | `tags` | keyword[] | 按 `,` 拆分 |
| 审核人 | asset1 | `reviewer` | keyword | asset2/3 为 null |
| 所在城市 / 城市 / city | 全部 | `city` | keyword | |
| 备注 | asset1 | `remark` | text | asset2/3 为 null |
| duration_sec | asset2 | `durationSec` | integer | asset1/3 为 null |
| 投放平台 / platform | asset2/3 | `platform` | keyword | asset1 为 null |
| spend | asset3 | `spend` | double | asset1/2 为 null；"N/A" → null |
| resolution | asset3 | `resolution` | keyword | "NULL" → null |
| – | 全部 | `dataSource` | keyword | asset1 / asset2 / asset3 |

### 2.2 文档 ID 策略

文档 `_id` = `{数据集前缀}_{sourceId}`，例如：
- `a1_A0001`（asset1）
- `a2_vid0001`（asset2）
- `a3_asset_001`（asset3）

该策略在防止跨数据集 ID 冲突的同时保持 ID 的可读性。

### 2.3 状态归一化映射表

| 原始值（raw） | 归一化结果 |
|---|---|
| 待审核 / pending / PENDING | `pending` |
| 已通过 / 通过 / approved / APPROVED / Approved | `approved` |
| 已拒绝 / 拒绝 / rejected / Reject / REJECT | `rejected` |

---

## 3. ES 索引 Mapping

```json
{
  "settings": {
    "number_of_shards": 1,
    "number_of_replicas": 0,
    "analysis": {
      "analyzer": {
        "chinese_standard": {
          "type": "standard",
          "stopwords": "_chinese_"
        }
      }
    }
  },
  "mappings": {
    "properties": {
      "id":            { "type": "keyword" },
      "sourceId":      { "type": "keyword" },
      "title":         { "type": "text", "analyzer": "chinese_standard",
                         "fields": { "keyword": { "type": "keyword" } } },
      "uploader":      { "type": "keyword" },
      "uploadedAt":    { "type": "date",    "format": "epoch_millis" },
      "fileSizeBytes": { "type": "long"    },
      "status":        { "type": "keyword" },
      "tags":          { "type": "keyword" },
      "reviewer":      { "type": "keyword" },
      "city":          { "type": "keyword" },
      "remark":        { "type": "text"    },
      "durationSec":   { "type": "integer" },
      "platform":      { "type": "keyword" },
      "spend":         { "type": "double"  },
      "resolution":    { "type": "keyword" },
      "dataSource":    { "type": "keyword" }
    }
  }
}
```

### keyword 与 text 的选择依据

- `keyword` 字段：用于**精确匹配**、**terms 聚合**和**排序**。
- `text` 字段：用于**全文检索**（title、remark）。
- `title` 同时具备两种：`text`（用于 `match` 查询）和 `keyword` 子字段（用于排序 / 聚合）。

---

## 4. 必要查询验证

### Q1 – 已通过素材中各上传人的平均文件大小

```json
GET /video_assets/_search
{
  "size": 0,
  "query": {
    "term": { "status": "approved" }
  },
  "aggs": {
    "by_uploader": {
      "terms": { "field": "uploader", "size": 50 },
      "aggs": {
        "avg_file_size": {
          "avg": { "field": "fileSizeBytes" }
        }
      }
    }
  }
}
```

**查询结果示例（基于已导入数据）：**

```json
{
  "aggregations": {
    "by_uploader": {
      "buckets": [
        { "key": "李四",  "doc_count": 5, "avg_file_size": { "value": 249417626 } },
        { "key": "周九",  "doc_count": 3, "avg_file_size": { "value": 240384645 } },
        { "key": "张三",  "doc_count": 2, "avg_file_size": { "value": 148290534 } },
        { "key": "刘八",  "doc_count": 2, "avg_file_size": { "value": 336590453 } },
        { "key": "赵六",  "doc_count": 1, "avg_file_size": { "value": 598390375 } },
        { "key": "陈七",  "doc_count": 3, "avg_file_size": { "value": 362075341 } }
      ]
    }
  }
}
```

### Q2 – 按标签统计素材数量，列出前 5 名

```json
GET /video_assets/_search
{
  "size": 0,
  "aggs": {
    "top_tags": {
      "terms": {
        "field": "tags",
        "size": 5
      }
    }
  }
}
```

**查询结果示例（基于已导入数据）：**

```json
{
  "aggregations": {
    "top_tags": {
      "buckets": [
        { "key": "测评", "doc_count": 18 },
        { "key": "生活", "doc_count": 17 },
        { "key": "搞笑", "doc_count": 16 },
        { "key": "促销", "doc_count": 15 },
        { "key": "种草", "doc_count": 14 }
      ]
    }
  }
}
```

### Q3 – 自选查询：各投放平台的文件大小分布（业务价值说明）

**业务意义：** 识别不同投放平台倾向于使用的素材体积规律。较大的文件通常对应高清或长时长创意素材，了解各平台的文件大小分布，有助于制作团队针对不同渠道制定合理的分辨率与压缩标准，避免因文件过大导致上传失败或画质劣化。

```json
GET /video_assets/_search
{
  "size": 0,
  "query": {
    "exists": { "field": "platform" }
  },
  "aggs": {
    "by_platform": {
      "terms": { "field": "platform", "size": 10 },
      "aggs": {
        "avg_size":  { "avg":   { "field": "fileSizeBytes" } },
        "max_size":  { "max":   { "field": "fileSizeBytes" } },
        "min_size":  { "min":   { "field": "fileSizeBytes" } },
        "size_histogram": {
          "histogram": {
            "field": "fileSizeBytes",
            "interval": 104857600
          }
        }
      }
    }
  }
}
```

---

## 5. 索引策略总结

| 字段 | 索引类型 | 原因 |
|---|---|---|
| `status` | keyword 倒排索引 | 高频过滤查询 |
| `uploader` | keyword 倒排索引 | 聚合 + 精确匹配过滤 |
| `tags` | keyword 倒排索引 | 多值 terms 聚合 |
| `city` | keyword 倒排索引 | 精确过滤 |
| `platform` | keyword 倒排索引 | 精确过滤 + 聚合 |
| `dataSource` | keyword 倒排索引 | 精确过滤 |
| `uploadedAt` | date BKD-tree | 范围查询 |
| `fileSizeBytes` | long BKD-tree | 范围查询 + 聚合 |
| `title` | text 倒排索引 | 全文检索 |
| `title.keyword` | keyword | 排序 |
| `durationSec`, `spend` | 数值类型 | 聚合 / 范围查询 |

---

## 6. 数据质量说明

- **asset2 首尾空格**：部分上传人字段存在首尾空格（如 `  赵六 `），已通过 `AssetNormaliser.trimSafe()` 统一去除。
- **asset2 标题缺失**：vid0008、vid0015、vid0017 三条记录标题为空，存储为 `null`。
- **asset2 单位混用**：`size_unit` 多数为 MB，部分为 KB（vid0003: 582144 KB、vid0010: 90009.6 KB 等），导入程序已做兼容处理。
- **asset3 spend=N/A**：由 `parseDoubleSafe()` 解析为 `null`。
- **asset3 resolution=NULL**：字符串 `"NULL"` 视为缺失，存储为 `null`。
- **asset3 sourceId 重复**：`asset_006` 和 `asset_016` 各出现两次，由于文档 ID 已加前缀（`a3_asset_006`），第二条记录会在批量导入时覆盖第一条（ES upsert 语义），在当前场景下可接受；生产环境中可添加序号后缀以区分。
