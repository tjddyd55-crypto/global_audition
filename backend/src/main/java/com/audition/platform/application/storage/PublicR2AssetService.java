package com.audition.platform.application.storage;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/**
 * 공개 이미지 버킷({@code r2S3Client})만 조회합니다. 비공개 버킷 클라이언트는 주입하지 않습니다.
 */
@Service
public class PublicR2AssetService {

    public static final String PROXY_PATH_PREFIX = "/api/public/r2/";

    private final S3Client r2Client;

    @Value("${app.r2.bucket:}")
    private String bucket;

    public PublicR2AssetService(@Qualifier("r2S3Client") ObjectProvider<S3Client> r2ClientProvider) {
        this.r2Client = r2ClientProvider.getIfAvailable();
    }

    public boolean isConfigured() {
        return r2Client != null && StringUtils.hasText(bucket);
    }

    public PublicR2AssetPayload fetch(String objectKey) {
        if (!isConfigured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "공개 자산 저장소를 사용할 수 없습니다.");
        }
        String key = PublicR2AssetKeyPolicy.normalizePathToKey(objectKey);
        if (key == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "허용되지 않는 경로입니다.");
        }
        try {
            ResponseInputStream<GetObjectResponse> stream = r2Client.getObject(
                    GetObjectRequest.builder().bucket(bucket.trim()).key(key).build()
            );
            GetObjectResponse meta = stream.response();
            String contentType = ImageContentTypes.normalize(meta.contentType());
            if (contentType == null) {
                closeQuietly(stream);
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
            }
            byte[] body = readAll(stream);
            String etag = meta.eTag();
            String cacheControl = StringUtils.hasText(meta.cacheControl())
                    ? meta.cacheControl()
                    : R2ImageUploadService.CDN_CACHE_CONTROL;
            return new PublicR2AssetPayload(body, contentType, etag, cacheControl);
        } catch (NoSuchKeyException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "자산을 가져올 수 없습니다.");
        }
    }

    private static byte[] readAll(InputStream in) {
        try {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void closeQuietly(InputStream in) {
        try {
            in.close();
        } catch (IOException ignored) {
            // ignore
        }
    }

    public record PublicR2AssetPayload(byte[] body, String contentType, String etag, String cacheControl) {
    }
}