package com.audition.platform.application.org;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.net.URI;
import java.time.Duration;

/**
 * 계약·비공개 객체 전용 R2. 운영에서는 비공개 버킷 + 비공개 자격 증명만 사용한다(공개 버킷·키 폴백 금지).
 */
@Component
public class R2ContractStorage implements ContractObjectStorage {

    public static final String NOT_CONFIGURED = "R2_PRIVATE_STORAGE_NOT_CONFIGURED";

    private final boolean production;
    private final S3Client client;
    private final S3Presigner presigner;
    private final String bucket;

    @Autowired
    public R2ContractStorage(
            PaymentEnvironmentGuard paymentGuard,
            @Value("${app.r2.endpoint:}") String endpoint,
            @Value("${app.r2.private-endpoint:}") String privateEndpoint,
            @Value("${app.r2.bucket:}") String publicBucket,
            @Value("${app.r2.private-bucket:}") String privateBucket,
            @Value("${app.r2.access-key:}") String publicAccessKey,
            @Value("${app.r2.secret-key:}") String publicSecretKey,
            @Value("${app.r2.private-access-key:}") String privateAccessKey,
            @Value("${app.r2.private-secret-key:}") String privateSecretKey,
            @Value("${app.r2.region:auto}") String region) {
        this.production = paymentGuard.production();
        String ep = firstNonBlank(privateEndpoint, endpoint);
        String pubBucket = trim(publicBucket);
        String privBucket = trim(privateBucket);
        if (!StringUtils.hasText(ep) || !StringUtils.hasText(pubBucket)) {
            this.client = null;
            this.presigner = null;
            this.bucket = null;
            return;
        }
        if (production) {
            if (!StringUtils.hasText(privBucket)
                    || privBucket.equalsIgnoreCase(pubBucket)
                    || !StringUtils.hasText(privateAccessKey)
                    || !StringUtils.hasText(privateSecretKey)) {
                this.client = null;
                this.presigner = null;
                this.bucket = null;
                return;
            }
            this.bucket = privBucket;
            var creds = buildClient(ep, privBucket, privateAccessKey, privateSecretKey, region);
            this.client = creds.client;
            this.presigner = creds.presigner;
            return;
        }
        String resolvedBucket = StringUtils.hasText(privBucket) ? privBucket : pubBucket;
        String access = StringUtils.hasText(privateAccessKey) ? privateAccessKey : publicAccessKey;
        String secret = StringUtils.hasText(privateSecretKey) ? privateSecretKey : publicSecretKey;
        if (!StringUtils.hasText(access) || !StringUtils.hasText(secret)) {
            this.client = null;
            this.presigner = null;
            this.bucket = null;
            return;
        }
        this.bucket = resolvedBucket;
        var creds = buildClient(ep, resolvedBucket, access, secret, region);
        this.client = creds.client;
        this.presigner = creds.presigner;
    }

    /** 단위·통합 테스트에서만 직접 호출. */
    R2ContractStorage(S3Client client, S3Presigner presigner, String bucket) {
        this.production = false;
        this.client = client;
        this.presigner = presigner;
        this.bucket = bucket;
    }

    private static ClientPair buildClient(
            String endpoint, String bucket, String accessKey, String secretKey, String region) {
        String signingRegion = StringUtils.hasText(region) ? region.trim() : "auto";
        S3Configuration pathStyle = S3Configuration.builder().pathStyleAccessEnabled(true).build();
        S3Client client = S3Client.builder()
                .endpointOverride(URI.create(endpoint.trim()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey.trim(), secretKey.trim())))
                .region(Region.of(signingRegion))
                .serviceConfiguration(pathStyle)
                .build();
        S3Presigner presigner = S3Presigner.builder()
                .endpointOverride(URI.create(endpoint.trim()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey.trim(), secretKey.trim())))
                .region(Region.of(signingRegion))
                .serviceConfiguration(pathStyle)
                .build();
        return new ClientPair(client, presigner);
    }

    @Override
    public boolean ready() {
        return client != null && presigner != null && StringUtils.hasText(bucket);
    }

    @Override
    public void put(String key, byte[] body, String mime) {
        requireReady();
        client.putObject(PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(mime)
                .build(), RequestBody.fromBytes(body));
    }

    @Override
    public byte[] get(String key) {
        requireReady();
        return client.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(key).build()).asByteArray();
    }

    @Override
    public String presignGet(String key, Duration ttl) {
        requireReady();
        GetObjectPresignRequest request = GetObjectPresignRequest.builder()
                .signatureDuration(ttl)
                .getObjectRequest(GetObjectRequest.builder().bucket(bucket).key(key).build())
                .build();
        return presigner.presignGetObject(request).url().toString();
    }

    private void requireReady() {
        if (!ready()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    production ? NOT_CONFIGURED : NOT_CONFIGURED);
        }
    }

    private static String trim(String raw) {
        return raw == null ? "" : raw.trim();
    }

    private static String firstNonBlank(String a, String b) {
        if (StringUtils.hasText(a)) {
            return a.trim();
        }
        return b == null ? "" : b.trim();
    }

    private record ClientPair(S3Client client, S3Presigner presigner) {}
}