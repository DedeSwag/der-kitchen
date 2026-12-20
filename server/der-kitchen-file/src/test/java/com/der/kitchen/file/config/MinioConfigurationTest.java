package com.der.kitchen.file.config;

import com.der.kitchen.file.minio.MinioTemplate;
import io.minio.MinioClient;
import io.minio.RemoveObjectArgs;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MinioConfigurationTest {

    @EnableConfigurationProperties(MinioProperties.class)
    static class PropertiesConfig {}

    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfig.class, MinioConfiguration.class)
            .withPropertyValues("minio.endpoint=http://minio:9000", "minio.bucket=kitchen",
                    "minio.access-key=test-access", "minio.secret-key=test-secret");

    @Test
    void signsDownloadsForThePublicDomainWithoutContactingIt() {
        context.withPropertyValues("minio.public-endpoint=https://photos.example.com",
                        "minio.region=ap-east-1", "minio.presigned-expiry-seconds=900")
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(MinioClient.class).hasSingleBean(MinioTemplate.class);
                    MinioTemplate storage = ctx.getBean(MinioTemplate.class);
                    URI url = URI.create(storage.getPresignedUrl(null, "dishes/酿豆腐 1.jpg"));
                    assertThat(url.getScheme()).isEqualTo("https");
                    assertThat(url.getHost()).isEqualTo("photos.example.com");
                    assertThat(url.getPath()).isEqualTo("/kitchen/dishes/酿豆腐 1.jpg");
                    assertThat(url.getQuery()).contains("X-Amz-Expires=900", "/ap-east-1/s3/",
                            "X-Amz-SignedHeaders=host", "X-Amz-Signature=");
                });
    }

    @Test
    void usesTheStorageClientByDefaultAndKeepsDeletesInternal() throws Exception {
        MinioClient internal = mock(MinioClient.class);
        when(internal.getPresignedObjectUrl(any())).thenReturn("http://minio:9000/kitchen/dish.jpg");
        MinioProperties properties = new MinioProperties();
        properties.setBucket("kitchen");
        properties.setPublicEndpoint(" ");
        MinioConfiguration config = new MinioConfiguration(properties);
        assertThat(config.minioTemplate(internal).getPresignedUrl(null, "dish.jpg"))
                .isEqualTo("http://minio:9000/kitchen/dish.jpg");

        properties.setAccessKey("test-access");
        properties.setSecretKey("test-secret");
        properties.setPublicEndpoint("https://photos.example.com");
        config.minioTemplate(internal).delete(null, "dish.jpg");
        verify(internal).removeObject(any(RemoveObjectArgs.class));
    }
}
