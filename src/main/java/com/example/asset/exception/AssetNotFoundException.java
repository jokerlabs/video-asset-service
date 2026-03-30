package com.example.asset.exception;

/**
 * 当指定 ID 的素材在 ES 中不存在时抛出。
 */
public class AssetNotFoundException extends RuntimeException {
    public AssetNotFoundException(String id) {
        super("素材不存在：" + id);
    }
}
