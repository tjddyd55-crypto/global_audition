package com.audition.platform.application.media;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Proxy;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 공개 HTTPS만 허용하는 서버측 HTTP 클라이언트.
 * 사설·루프백·링크로컬 주소와 허용 목록 밖 리다이렉트를 거부한다.
 */
@Component
public class SafePublicHttpClient {

    public record Fetched(int status, String body, URI finalUri) {}

    private static final int MAX_REDIRECTS = 3;

    private final OkHttpClient http;
    private final int maxBytes;

    public SafePublicHttpClient(
            @Value("${app.video.metadata-check.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${app.video.metadata-check.read-timeout-ms:4000}") int readTimeoutMs,
            @Value("${app.video.metadata-check.max-bytes:262144}") int maxBytes) {
        this.maxBytes = maxBytes;
        this.http = new OkHttpClient.Builder()
                .proxy(Proxy.NO_PROXY)
                .dns(SafePublicHttpClient::publicAddresses)
                .followRedirects(false)
                .followSslRedirects(false)
                .retryOnConnectionFailure(false)
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .readTimeout(Duration.ofMillis(readTimeoutMs))
                .callTimeout(Duration.ofMillis(connectTimeoutMs + readTimeoutMs + 1000L))
                .build();
    }

    public Fetched get(URI start, Set<String> allowedHosts) throws IOException {
        URI current = start;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            assertAllowed(current, allowedHosts);
            try (Response response = execute(current)) {
                if (!isRedirect(response.code())) {
                    return new Fetched(response.code(), readBody(response.body()), current);
                }
                current = nextRedirect(current, response.header("Location"), allowedHosts);
            }
        }
        throw new IOException("too_many_redirects");
    }

    private Response execute(URI uri) throws IOException {
        Request request = new Request.Builder()
                .url(uri.toString())
                .header("Accept", "application/json, text/html;q=0.8")
                .header("User-Agent", "GlobalAuditionVideoCheck/1.0")
                .get()
                .build();
        return http.newCall(request).execute();
    }

    private String readBody(ResponseBody body) throws IOException {
        if (body == null) return "";
        byte[] bytes = readLimited(body.byteStream(), maxBytes);
        return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    }

    /** 최대 maxBytes+1 바이트만 읽고, 초과하면 나머지를 버퍼에 담지 않고 거부한다. */
    static byte[] readLimited(java.io.InputStream in, int maxBytes) throws IOException {
        int limit = maxBytes + 1;
        byte[] buffer = new byte[limit];
        int total = 0;
        while (total < limit) {
            int read = in.read(buffer, total, limit - total);
            if (read < 0) break;
            total += read;
        }
        if (total > maxBytes) {
            throw new IOException("response_too_large");
        }
        return java.util.Arrays.copyOf(buffer, total);
    }

    private static URI nextRedirect(URI current, String location, Set<String> allowedHosts) throws IOException {
        if (location == null || location.isBlank() || location.length() > 2048) {
            throw new IOException("redirect_missing");
        }
        URI next = current.resolve(location);
        assertAllowed(next, allowedHosts);
        return next;
    }

    static void assertAllowed(URI uri, Set<String> allowedHosts) throws IOException {
        if (uri == null || !"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            throw new IOException("https_required");
        }
        if (uri.getRawUserInfo() != null || uri.getPort() != -1) {
            throw new IOException("host_rejected");
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (!hostAllowed(host, allowedHosts)) {
            throw new IOException("host_not_allowlisted");
        }
        publicAddresses(host);
    }

    static boolean hostAllowed(String host, Set<String> allowedHosts) {
        if (allowedHosts.contains(host)) return true;
        for (String allowed : allowedHosts) {
            if (allowed.startsWith("*.") && host.endsWith(allowed.substring(1))) return true;
        }
        return false;
    }

    static List<InetAddress> publicAddresses(String host) throws UnknownHostException {
        List<InetAddress> addresses = Arrays.stream(InetAddress.getAllByName(host))
                .filter(SafePublicHttpClient::publicAddress)
                .toList();
        if (addresses.isEmpty()) {
            throw new UnknownHostException(host);
        }
        return addresses;
    }

    static boolean publicAddress(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return false;
        }
        byte[] ip = address.getAddress();
        if (ip.length == 4) return VideoLinks.publicIpv4(address);
        return ip.length == 16 && publicIpv6(ip);
    }

    private static boolean publicIpv6(byte[] ip) {
        int first = ip[0] & 255;
        if ((first & 0xfe) == 0xfc) return false;
        return first != 0x20 || (ip[1] & 255) != 0x01 || (ip[2] & 255) != 0x0d || (ip[3] & 255) != 0xb8;
    }

    private static boolean isRedirect(int status) {
        return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
    }
}
