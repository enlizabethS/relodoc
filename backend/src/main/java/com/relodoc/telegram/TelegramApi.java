package com.relodoc.telegram;

import com.fasterxml.jackson.databind.*;

import jakarta.annotation.PreDestroy;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.Flow;

@Component
public class TelegramApi {
    private final TelegramSettings settings;
    private final ObjectMapper json;
    private final HttpClient client =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(4))
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .build();

    public TelegramApi(TelegramSettings s, ObjectMapper j) {
        settings = s;
        json = j;
    }

    public static class Failure extends RuntimeException {
        private final int code;

        public Failure(int code) {
            super("Telegram request failed");
            this.code = code;
        }

        public int code() {
            return code;
        }
    }

    public JsonNode call(String method, Map<String, ?> body) {
        if (!settings.enabled()) throw new Failure(503);
        if (!Set.of("getUpdates", "sendMessage", "sendPhoto", "answerCallbackQuery", "getFile")
                .contains(method)) throw new IllegalArgumentException();
        try {
            var request =
                    HttpRequest.newBuilder(
                                    URI.create(
                                            "https://api.telegram.org/bot"
                                                    + settings.token()
                                                    + "/"
                                                    + method))
                            .timeout(Duration.ofSeconds(20))
                            .header("Content-Type", "application/json")
                            .POST(
                                    HttpRequest.BodyPublishers.ofByteArray(
                                            json.writeValueAsBytes(body)))
                            .build();
            var res = send(request, 512 * 1024);
            JsonNode payload = json.readTree(res.body());
            if (res.statusCode() != 200 || !payload.path("ok").asBoolean())
                throw new Failure(payload.path("error_code").asInt(res.statusCode()));
            return payload.path("result");
        } catch (Failure e) {
            throw e;
        } catch (Exception e) {
            throw new Failure(503);
        }
    }

    public byte[] download(String fileId) {
        var f = call("getFile", Map.of("file_id", fileId));
        String path = f.path("file_path").asText("");
        if (f.path("file_size").asLong(0) > 10485760
                || !path.matches("[A-Za-z0-9_/-]+\\.[A-Za-z0-9]+")
                || path.contains("..")
                || path.startsWith("/")) throw new Failure(413);
        try {
            var res =
                    send(
                            HttpRequest.newBuilder(
                                            URI.create(
                                                    "https://api.telegram.org/file/bot"
                                                            + settings.token()
                                                            + "/"
                                                            + path))
                                    .timeout(Duration.ofSeconds(20))
                                    .GET()
                                    .build(),
                            10485760);
            if (res.statusCode() != 200) throw new Failure(res.statusCode());
            return res.body();
        } catch (Failure e) {
            throw e;
        } catch (Exception e) {
            throw new Failure(503);
        }
    }

    private HttpResponse<byte[]> send(HttpRequest request, int max) throws Exception {
        var task = client.sendAsync(request, i -> new LimitedBody(max));
        try {
            return task.get(22, TimeUnit.SECONDS);
        } catch (Exception e) {
            task.cancel(true);
            throw e;
        }
    }

    public void message(long chat, String text, Object keyboard) {
        var body = new HashMap<String, Object>();
        body.put("chat_id", chat);
        body.put("text", text);
        body.put("protect_content", true);
        if (keyboard != null) body.put("reply_markup", keyboard);
        call("sendMessage", body);
    }

    public void welcome(long chat, String caption, Object keyboard) {
        try {
            call(
                    "sendPhoto",
                    Map.of(
                            "chat_id",
                            chat,
                            "photo",
                            settings.appUrl()
                                            .substring(
                                                    0, settings.appUrl().lastIndexOf("/telegram"))
                                    + "/telegram/welcome.png",
                            "caption",
                            caption,
                            "reply_markup",
                            keyboard,
                            "protect_content",
                            true));
        } catch (Failure e) {
            message(chat, caption, keyboard);
        }
    }

    @PreDestroy
    public void close() {
        client.close();
    }

    static class LimitedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final int limit;
        private int size;
        private Flow.Subscription subscription;
        private final java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
        private final CompletableFuture<byte[]> result = new CompletableFuture<>();

        LimitedBody(int n) {
            limit = n;
        }

        public CompletionStage<byte[]> getBody() {
            return result;
        }

        public void onSubscribe(Flow.Subscription s) {
            subscription = s;
            s.request(1);
        }

        public void onNext(List<ByteBuffer> parts) {
            try {
                for (var p : parts) {
                    if (p.remaining() > limit - size)
                        throw new IllegalArgumentException("Response too large");
                    byte[] b = new byte[p.remaining()];
                    p.get(b);
                    data.write(b);
                    size += b.length;
                }
                subscription.request(1);
            } catch (Exception e) {
                subscription.cancel();
                result.completeExceptionally(e);
            }
        }

        public void onError(Throwable e) {
            result.completeExceptionally(e);
        }

        public void onComplete() {
            result.complete(data.toByteArray());
        }
    }
}
