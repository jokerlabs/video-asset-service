# 视频素材服务

基于 Spring Boot + Elasticsearch 的视频素材存储与查询只读 API（Part B），用于统一存储和检索三份异构 CSV 数据集中的视频素材记录。

---

## 技术选型——为什么选择 Elasticsearch

| 维度 | 理由 |
|---|---|
| **Schema 灵活性** | 三份 CSV 字段结构各有差异，ES 稀疏文档天然支持缺失字段，无需 NULL 列开销 |
| **全文检索** | `title` 字段包含中文创意名称，ES 内置 `_chinese_` 停用词分析器，开箱即用 |
| **标签聚合** | `tags` 为多值数组，ES `terms` 聚合在百万级文档下仍能毫秒级响应 |
| **范围查询** | `file_size_bytes` / `uploaded_at` 数值范围过滤基于 BKD-tree，性能与 MySQL B-tree 索引相当 |
| **水平扩展** | 分片/副本可独立扩缩，无需变更 schema |
| **无需 JOIN** | 三份数据集均展平为单文档类型，无关系完整性要求 |

---

## 工程结构

```
video-asset-service/
├── pom.xml
├── src/
│   ├── main/
│   │   ├── java/com/example/asset/
│   │   │   ├── VideoAssetServiceApplication.java   ← Spring Boot 启动入口
│   │   │   ├── config/
│   │   │   │   ├── ElasticsearchConfig.java         ← ES 8.x Java 客户端 Bean
│   │   │   │   └── OpenApiConfig.java               ← Swagger/OpenAPI 配置
│   │   │   ├── controller/
│   │   │   │   ├── AssetController.java             ← GET /assets, GET /assets/:id
│   │   │   │   └── ImportController.java            ← POST /admin/import（开发用）
│   │   │   ├── dto/
│   │   │   │   ├── AssetQueryRequest.java           ← 过滤 + 排序 + 分页参数
│   │   │   │   ├── AssetResponse.java               ← 响应 DTO（全字段 + 稀疏字段集）
│   │   │   │   ├── PageResponse.java                ← 通用分页包装类
│   │   │   │   └── ErrorResponse.java               ← 错误响应体
│   │   │   ├── exception/
│   │   │   │   ├── AssetNotFoundException.java
│   │   │   │   └── GlobalExceptionHandler.java
│   │   │   ├── model/
│   │   │   │   └── Asset.java                       ← 统一素材文档模型
│   │   │   ├── repository/
│   │   │   │   └── AssetRepository.java             ← ES 查询执行层
│   │   │   ├── service/
│   │   │   │   └── AssetService.java                ← 业务逻辑层
│   │   │   └── util/
│   │   │       ├── AssetNormaliser.java             ← CSV 字段归一化工具
│   │   │       ├── AssetMapper.java                 ← Asset → AssetResponse 映射
│   │   │       └── DataImporter.java                ← CSV 批量导入 ES
│   │   └── resources/
│   │       ├── application.yml
│   │       └── es-index-mapping.json               ← ES 索引配置 + Mapping
│   └── test/
│       └── java/com/example/asset/
│           └── AssetNormaliserTest.java
└── docs/
    ├── README.md         ← 本文件
    └── schema-design.md  ← Part A 设计决策文档
```

---

## 环境要求

| 工具 | 版本 |
|---|---|
| Java | 17+ |
| Maven | 3.8+ |
| Elasticsearch | 8.x（本地或 Docker） |

### 通过 Docker 快速启动 Elasticsearch

```bash
docker run -d --name es8 \
  -p 9200:9200 -p 9300:9300 \
  -e "discovery.type=single-node" \
  -e "xpack.security.enabled=false" \
  docker.elastic.co/elasticsearch/elasticsearch:8.12.2
```

---

## 配置说明（`application.yml`）

```yaml
elasticsearch:
  host: localhost
  port: 9200
  scheme: http
  # username: elastic      # 若启用了认证，取消注释
  # password: changeme
  index:
    name: video_assets
```

---

## 构建与运行

```bash
cd video-asset-service
mvn clean package -DskipTests
java -jar target/video-asset-service-1.0.0.jar
```

服务启动后监听 **8080** 端口。

---

## 数据导入

将三份 CSV 文件（`asset1.csv`、`asset2.csv`、`asset3.csv`）放置在工作目录（或 `src/main/resources/` 下），然后调用：

```bash
curl -X POST http://localhost:8080/admin/import
```

该接口会自动创建 `video_assets` 索引（如不存在）并批量写入所有记录。

---

## API 接口说明

### 查询素材列表

```
GET /assets
```

**过滤参数**（全部可选，可组合使用）：

| 参数 | 类型 | 说明 | 示例 |
|---|---|---|---|
| `status` | string | 审核状态：approved / pending / rejected | `?status=approved` |
| `uploader` | string | 上传人（精确匹配） | `?uploader=张三` |
| `city` | string | 城市（精确匹配） | `?city=北京` |
| `tags` | string | 标签（词项匹配） | `?tags=促销` |
| `platform` | string | 投放平台 | `?platform=千川` |
| `data_source` | string | 数据来源：asset1 / asset2 / asset3 | `?data_source=asset1` |
| `title` | string | 标题全文检索 | `?title=冬季` |
| `file_size[gte]` | long | 文件大小（字节）≥ 该值 | `?file_size[gte]=1048576` |
| `file_size[lte]` | long | 文件大小（字节）≤ 该值 | `?file_size[lte]=524288000` |
| `uploaded_at[gte]` | long | 上传时间（epoch 毫秒）≥ 该值 | |
| `uploaded_at[lte]` | long | 上传时间（epoch 毫秒）≤ 该值 | |

**排序参数：**

```
?sort=uploaded_at:desc,file_size_bytes:asc
```

**分页参数：**

```
?page=0&size=20   （默认：page=0，size=20，最大 size=200）
```

**请求示例：**

```bash
# 按状态 + 上传人过滤
curl "http://localhost:8080/assets?status=approved&uploader=张三"

# 文件大小范围过滤
curl "http://localhost:8080/assets?file_size[lte]=524288000"

# 排序 + 分页
curl "http://localhost:8080/assets?sort=uploaded_at:desc,file_size_bytes:asc&page=0&size=10"

# 组合查询
curl "http://localhost:8080/assets?status=approved&tags=促销&sort=uploaded_at:desc"
```

**响应示例：**

```json
{
  "total": 42,
  "page": 0,
  "size": 20,
  "items": [
    {
      "id": "a1_A0004",
      "sourceId": "A0004",
      "title": "素材_004_新品",
      "uploader": "张三",
      "uploadedAt": 1698019200000,
      "fileSizeBytes": 111373803,
      "status": "approved",
      "tags": ["促销", "品牌"],
      "reviewer": "刘八",
      "city": "西安",
      "dataSource": "asset1"
    }
  ]
}
```

---

### 获取单条素材

```
GET /assets/{id}
```

**示例：**

```bash
curl http://localhost:8080/assets/a1_A0004
```

---

### 获取单条素材（稀疏字段集）

```
GET /assets/{id}?fields=title,status,uploader
```

**示例：**

```bash
curl "http://localhost:8080/assets/a1_A0004?fields=title,status,uploader"
```

**响应示例：**

```json
{
  "sparseData": {
    "id": "a1_A0004",
    "title": "素材_004_新品",
    "status": "approved",
    "uploader": "张三"
  }
}
```

---

## Swagger UI

启动后访问：**http://localhost:8080/swagger-ui.html**

---

## 运行测试

```bash
mvn test
```

单元测试覆盖 `AssetNormaliser` 的状态映射、文件大小转换、标签解析、日期解析逻辑。
