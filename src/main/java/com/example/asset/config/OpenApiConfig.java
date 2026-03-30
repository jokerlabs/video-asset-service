package com.example.asset.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger 配置。
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI assetServiceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("视频素材服务 API")
                        .description("视频素材存储与查询只读接口（Part B）")
                        .version("1.0.0")
                        .contact(new Contact().name("视频素材团队")));
    }
}
