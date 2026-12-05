package com.nexloko.lkl.module.hotel.service.alert;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexloko.lkl.module.hotel.service.alert.FlyRoomProperties.Environment;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

@Component
public class WxMpCallbackRelay {

    public static final String RELAY_TOKEN_HEADER = "X-Wx-Callback-Relay-Token";

    private static final String PRIMARY_CALLBACK_PATH = "/admin-api/mp/open/portal";
    private static final String RELAY_PATH = PRIMARY_CALLBACK_PATH + "/relay";
    private static final String TEST_SCENE_PREFIX = "T_";
    private static final String DEV_SCENE_PREFIX = "D_";
    private static final String WECHAT_SCENE_PREFIX = "qrscene_";
    private static final Pattern RELAYED_SCENE = Pattern.compile("[TD]_B[0-9]+_[0-9]+_[0-9a-fA-F]{8}");
    private static final String SIGNATURE_ALGORITHM = "HmacSHA256";
    private static final String SIGNATURE_CONTEXT = "lkl-flyroom-wx-callback-relay/v1";
    private static final int MIN_SIGNING_KEY_BYTES = 32;
    private static final long SIGNATURE_WINDOW_SECONDS = Duration.ofMinutes(5).toSeconds();
    private static final int SIGNATURE_TOKEN_MAX_LENGTH = 64;
    private static final Duration RELAY_TIMEOUT = Duration.ofSeconds(3);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final Environment environment;
    private final boolean primaryUrlConfigured;
    private final Map<Environment, RelayRoute> routes = new EnumMap<>(Environment.class);
    private final byte[] signingKey;

    public WxMpCallbackRelay(ObjectMapper objectMapper, FlyRoomProperties properties) {
        this.objectMapper = objectMapper;
        var callback = properties.getWxCallback();
        this.environment = callback.getEnvironment();
        this.primaryUrlConfigured = parseCallbackUrl(callback.getUrls().get(Environment.PROD), PRIMARY_CALLBACK_PATH) != null;
        String key = callback.getSigningKey();
        this.signingKey = StrUtil.isBlank(key) ? new byte[0] : key.getBytes(StandardCharsets.UTF_8);
        for (Environment target : Environment.values()) {
            if (target == Environment.PROD) {
                continue;
            }
            RelayRoute route = resolveRoute(target, callback.getUrls(), callback.getFallbackReceivers());
            if (route != null) {
                routes.put(target, route);
            }
        }
    }

    public boolean isPrimary() {
        return environment == Environment.PROD;
    }

    public Environment getEnvironment() {
        return environment;
    }

    public boolean isReady() {
        return isPrimary() ? primaryUrlConfigured : routes.containsKey(environment) && hasSigningKey();
    }

    public boolean canReceive(Environment target) {
        RelayRoute route = routes.get(target);
        return route != null && route.receiver() == environment;
    }

    public boolean acceptsRelay(String token, RelayEvent event) {
        if (!isReady() || token == null || token.length() > SIGNATURE_TOKEN_MAX_LENGTH || event == null) {
            return false;
        }
        Environment target = environmentOf(event.eventKey());
        if (!canReceive(target)) {
            return false;
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3 || !"v1".equals(parts[0])) {
            return false;
        }
        try {
            long timestamp = Long.parseLong(parts[1]);
            long now = Instant.now().getEpochSecond();
            if (!Long.toString(timestamp).equals(parts[1])
                    || timestamp < now - SIGNATURE_WINDOW_SECONDS || timestamp > now + SIGNATURE_WINDOW_SECONDS) {
                return false;
            }
            byte[] provided = Base64.getUrlDecoder().decode(parts[2]);
            return MessageDigest.isEqual(sign(target, timestamp, event), provided);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public String tagScene(String scene) {
        return switch (environment) {
            case PROD -> scene;
            case TEST -> TEST_SCENE_PREFIX + scene;
            case DEV -> DEV_SCENE_PREFIX + scene;
        };
    }

    public static Environment environmentOf(String eventKey) {
        String scene = normalizeScene(eventKey);
        if (scene == null || !RELAYED_SCENE.matcher(scene).matches()) {
            return Environment.PROD;
        }
        return scene.startsWith(TEST_SCENE_PREFIX) ? Environment.TEST : Environment.DEV;
    }

    public static String normalizeScene(String eventKey) {
        if (StrUtil.isBlank(eventKey)) {
            return null;
        }
        String scene = eventKey.trim();
        return scene.startsWith(WECHAT_SCENE_PREFIX) ? scene.substring(WECHAT_SCENE_PREFIX.length()) : scene;
    }

    public void forward(Environment target, RelayEvent event) {
        RelayRoute route = routes.get(target);
        if (!isPrimary() || route == null || !hasSigningKey()) {
            throw new IllegalStateException("微信扫码事件转发配置不完整");
        }
        if (event == null || environmentOf(event.eventKey()) != target) {
            throw new IllegalStateException("微信扫码事件与转发目标环境不匹配");
        }

        HttpRequest request;
        try {
            long timestamp = Instant.now().getEpochSecond();
            String signature = Base64.getUrlEncoder().withoutPadding().encodeToString(sign(target, timestamp, event));
            request = HttpRequest.newBuilder(route.url())
                    .timeout(RELAY_TIMEOUT)
                    .header("Content-Type", "application/json")
                    .header(RELAY_TOKEN_HEADER, "v1." + timestamp + "." + signature)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(objectMapper.writeValueAsBytes(event)))
                    .build();
        } catch (IllegalArgumentException | JsonProcessingException exception) {
            throw new IllegalStateException("无法构造微信扫码事件转发请求");
        }

        CompletableFuture<HttpResponse<String>> pending = httpClient.sendAsync(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        try {
            // Wait for the acknowledgement body within the callback's time budget as well.
            HttpResponse<String> response = pending.get(RELAY_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
            if (response.statusCode() != 200 || !"success".equals(response.body())) {
                throw new IllegalStateException("目标环境未确认微信扫码事件");
            }
        } catch (InterruptedException exception) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
            throw new IllegalStateException("微信扫码事件转发被中断");
        } catch (TimeoutException exception) {
            pending.cancel(true);
            throw new IllegalStateException("微信扫码事件转发超时");
        } catch (ExecutionException exception) {
            throw new IllegalStateException("微信扫码事件转发失败");
        }
    }

    private static RelayRoute resolveRoute(Environment target, Map<Environment, String> urls,
                                            Map<Environment, Environment> fallbackReceivers) {
        String url = urls.get(target);
        Environment receiver = target;
        if (StrUtil.isBlank(url)) {
            receiver = fallbackReceivers.get(target);
            if (receiver == null || receiver == target || receiver == Environment.PROD) {
                return null;
            }
            url = urls.get(receiver);
        }
        URI relayUrl = parseCallbackUrl(url, RELAY_PATH);
        return relayUrl == null ? null : new RelayRoute(receiver, relayUrl);
    }

    private static URI parseCallbackUrl(String url, String expectedPath) {
        if (StrUtil.isBlank(url)) {
            return null;
        }
        try {
            URI uri = URI.create(url.trim());
            if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                    && (uri.getPort() == -1 || uri.getPort() > 0 && uri.getPort() <= 65535)
                    && expectedPath.equals(uri.getRawPath()) && uri.getRawUserInfo() == null
                    && uri.getRawQuery() == null && uri.getRawFragment() == null) {
                return uri;
            }
        } catch (IllegalArgumentException exception) {
            // The configured URL can be reported as unready without exposing it in logs.
        }
        return null;
    }

    private boolean hasSigningKey() {
        return signingKey.length >= MIN_SIGNING_KEY_BYTES;
    }

    private byte[] sign(Environment target, long timestamp, RelayEvent event) {
        try {
            Mac mac = Mac.getInstance(SIGNATURE_ALGORITHM);
            mac.init(new SecretKeySpec(signingKey, SIGNATURE_ALGORITHM));
            updateSignature(mac, SIGNATURE_CONTEXT);
            updateSignature(mac, target.name());
            updateSignature(mac, Long.toString(timestamp));
            updateSignature(mac, event.event());
            updateSignature(mac, event.openid());
            updateSignature(mac, event.eventKey());
            // Omit the optional field for callbacks forwarded by an older primary.
            if (event.createTime() != null) {
                updateSignature(mac, event.createTime().toString());
            }
            return mac.doFinal();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("无法签名微信回调转发");
        }
    }

    private static void updateSignature(Mac mac, String field) {
        // Length prefixes make field boundaries and null values unambiguous.
        byte[] bytes = field == null ? null : field.getBytes(StandardCharsets.UTF_8);
        int length = bytes == null ? -1 : bytes.length;
        mac.update(ByteBuffer.allocate(Integer.BYTES).putInt(length).array());
        if (bytes != null) {
            mac.update(bytes);
        }
    }

    public record RelayEvent(String event, String openid, String eventKey, Long createTime) {
        public RelayEvent(String event, String openid, String eventKey) {
            this(event, openid, eventKey, null);
        }
    }

    private record RelayRoute(Environment receiver, URI url) {
    }
}
