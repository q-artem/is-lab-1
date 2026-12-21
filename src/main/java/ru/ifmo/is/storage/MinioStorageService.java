package ru.ifmo.is.storage;

import io.minio.BucketExistsArgs;
import io.minio.CopyObjectArgs;
import io.minio.CopySource;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import ru.ifmo.is.config.AppConfig;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
public class MinioStorageService {

    private static final Logger LOG = Logger.getLogger(MinioStorageService.class.getName());

    private MinioClient client;
    private String bucket;
    private String endpoint;

    @PostConstruct
    void init() {
        endpoint = AppConfig.get("minio.endpoint", "MINIO_ENDPOINT", "http://minio:9000");
        String accessKey = AppConfig.get("minio.accessKey", "MINIO_ACCESS_KEY", "minioadmin");
        String secretKey = AppConfig.get("minio.secretKey", "MINIO_SECRET_KEY", "minioadmin");
        bucket = AppConfig.get("minio.bucket", "MINIO_BUCKET", "lab3-imports");
        client = MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
        LOG.info("MinIO client configured: endpoint=" + endpoint + ", bucket=" + bucket);
    }

    public String getEndpoint() {
        return endpoint;
    }

    public String getBucket() {
        return bucket;
    }

    public boolean isAvailable() {
        try {
            client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public void ensureBucket() {
        try {
            boolean exists = client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (!exists) {
                client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }
        } catch (Exception e) {
            throw new IllegalStateException("Хранилище MinIO недоступно (" + endpoint + "): " + e.getMessage(), e);
        }
    }

    public void putStaging(String stagingKey, byte[] content, String contentType) {
        ensureBucket();
        try (InputStream in = new ByteArrayInputStream(content)) {
            client.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(stagingKey)
                    .stream(in, content.length, -1)
                    .contentType(contentType != null ? contentType : "application/octet-stream")
                    .build());
            // Verify staged object is durably readable before voting YES in 2PC
            client.statObject(StatObjectArgs.builder()
                    .bucket(bucket)
                    .object(stagingKey)
                    .build());
        } catch (Exception e) {
            throw new IllegalStateException("Ошибка записи файла в MinIO: " + e.getMessage(), e);
        }
    }

    public void promoteStagingToFinal(String stagingKey, String finalKey) {
        try {
            client.copyObject(CopyObjectArgs.builder()
                    .bucket(bucket)
                    .object(finalKey)
                    .source(CopySource.builder().bucket(bucket).object(stagingKey).build())
                    .build());
            client.removeObject(RemoveObjectArgs.builder()
                    .bucket(bucket)
                    .object(stagingKey)
                    .build());
        } catch (Exception e) {
            throw new IllegalStateException("Ошибка фиксации файла в MinIO: " + e.getMessage(), e);
        }
    }

    public void removeQuietly(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return;
        }
        try {
            client.removeObject(RemoveObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .build());
        } catch (Exception e) {
            LOG.log(Level.WARNING, "MinIO rollback cleanup failed for key=" + objectKey, e);
        }
    }

    public byte[] download(String objectKey) {
        try (InputStream in = client.getObject(GetObjectArgs.builder()
                .bucket(bucket)
                .object(objectKey)
                .build())) {
            return in.readAllBytes();
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось скачать файл из MinIO: " + e.getMessage(), e);
        }
    }
}
