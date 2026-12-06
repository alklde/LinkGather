package com.linkgather.app.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "linkgather.upload")
public class UploadProperties {
    /** 本地上传目录，生产可替换为 OSS/MinIO。 */
    private String dir = "./uploads";
    /** 对外访问前缀。 */
    private String urlPrefix = "/uploads";
}
