package com.example.asset.controller;

import com.example.asset.util.DataImporter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Map;

/**
 * CSV 数据导入触发接口（内部使用）。
 * POST /admin/import  – 若索引不存在则自动创建，并批量导入三份 CSV 数据。
 *
 * 注意：生产环境应对此接口进行鉴权保护或直接移除。
 */
@Tag(name = "管理接口", description = "数据导入操作（内部使用）")
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class ImportController {

    private final DataImporter dataImporter;

    @Operation(summary = "将全部 CSV 数据集导入 Elasticsearch")
    @PostMapping("/import")
    public ResponseEntity<Map<String, String>> importData() {
        try {
            dataImporter.importAll();
            return ResponseEntity.ok(Map.of("result", "数据导入成功。"));
        } catch (IOException e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("result", "数据导入失败：" + e.getMessage()));
        }
    }
}
