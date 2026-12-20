package com.example.quranplatform.common.storage;

import com.example.quranplatform.common.config.AppProperties;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.io.InputStream;
import java.net.URI;
import java.time.Duration;

public class S3ObjectStorage implements ObjectStorage {
    private final S3Client client;
    private final S3Presigner presigner;
    private final String bucket;
    private final AppProperties properties;

    public S3ObjectStorage(AppProperties properties) {
        this.properties = properties;
        this.bucket = properties.getStorage().getBucket();
        var cfg = properties.getStorage();
        var creds = StaticCredentialsProvider.create(AwsBasicCredentials.create(cfg.getAccessKey(), cfg.getSecretKey()));
        var clientBuilder = S3Client.builder().region(Region.of(cfg.getRegion())).credentialsProvider(creds);
        var presignerBuilder = S3Presigner.builder().region(Region.of(cfg.getRegion())).credentialsProvider(creds);
        if (cfg.getEndpoint() != null && !cfg.getEndpoint().isBlank()) {
            URI endpoint = URI.create(cfg.getEndpoint());
            clientBuilder.endpointOverride(endpoint).forcePathStyle(true);
            presignerBuilder.endpointOverride(endpoint);
        }
        this.client = clientBuilder.build();
        this.presigner = presignerBuilder.build();
    }

    @Override public String type() { return "s3"; }

    @Override
    public void put(String key, byte[] content, String contentType) {
        client.putObject(PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType).build(),
                RequestBody.fromBytes(content));
    }

    @Override
    public InputStream get(String key) {
        return client.getObject(GetObjectRequest.builder().bucket(bucket).key(key).build());
    }

    @Override
    public StoredObjectMetadata head(String key) {
        try {
            HeadObjectResponse r = client.headObject(b -> b.bucket(bucket).key(key));
            return new StoredObjectMetadata(key, r.contentLength(), r.contentType(), r.checksumSHA256());
        } catch (software.amazon.awssdk.services.s3.model.NoSuchKeyException e) {
            return null;
        } catch (software.amazon.awssdk.services.s3.model.S3Exception e) {
            if (e.statusCode() == 404) return null;
            throw e;
        }
    }

    @Override
    public void delete(String key) {
        client.deleteObject(b -> b.bucket(bucket).key(key));
    }

    @Override
    public String createUploadUrl(String key, String contentType, long maxBytes) {
        PutObjectPresignRequest req = PutObjectPresignRequest.builder()
                .signatureDuration(Duration.ofSeconds(properties.getSecurity().getUploadTokenTtlSeconds()))
                .putObjectRequest(b -> b.bucket(bucket).key(key).contentType(contentType).contentLength(maxBytes))
                .build();
        return presigner.presignPutObject(req).url().toString();
    }

    @Override
    public String createDownloadUrl(String key, String filename, long ttlSeconds) {
        GetObjectPresignRequest req = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofSeconds(ttlSeconds))
                .getObjectRequest(GetObjectRequest.builder().bucket(bucket).key(key)
                        .responseContentDisposition("attachment; filename=\"" + (filename == null ? "download" : filename.replace("\"", "")) + "\"")
                        .build())
                .build();
        return presigner.presignGetObject(req).url().toString();
    }
}
