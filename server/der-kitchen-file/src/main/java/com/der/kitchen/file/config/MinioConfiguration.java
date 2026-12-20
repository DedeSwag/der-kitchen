package com.der.kitchen.file.config;

import com.der.kitchen.file.minio.MinioTemplate;
import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@RequiredArgsConstructor
public class MinioConfiguration {

    private final MinioProperties minioProperties;

    @Bean
    public MinioClient minioClient() {
        return client(minioProperties.getEndpoint()).build();
    }

    @Bean
    public MinioTemplate minioTemplate(MinioClient minioClient) {
        // 上传、删除和校验走内网。下载地址须直接用客户端可访问的 Host 签名。
        String endpoint = minioProperties.getPublicEndpoint();
        MinioClient downloads = endpoint == null || endpoint.isBlank() ? minioClient
                : client(endpoint.trim()).region(minioProperties.getRegion()).build();
        return new MinioTemplate(minioClient, downloads, minioProperties);
    }

    private MinioClient.Builder client(String endpoint) {
        return MinioClient.builder().endpoint(endpoint)
                .credentials(minioProperties.getAccessKey(), minioProperties.getSecretKey());
    }
}
