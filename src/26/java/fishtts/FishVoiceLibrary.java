package fishtts;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public final class FishVoiceLibrary {
    private static final String API_URL = "https://api.fish.audio/model";
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(15))
        .build();

    private FishVoiceLibrary() {
    }

    public record Voice(String id, String title, String author) {
    }

    public static final class Result {
        public final List<Voice> voices;
        public final boolean hasMore;
        public final String error;

        private Result(List<Voice> voices, boolean hasMore, String error) {
            this.voices = voices;
            this.hasMore = hasMore;
            this.error = error;
        }

        static Result error(String error) {
            return new Result(List.of(), false, error);
        }
    }

    public static Result search(String apiKey, String query, boolean mineOnly, int page, int pageSize) {
        if (mineOnly && (apiKey == null || apiKey.isEmpty())) {
            return Result.error("enter your API key to see your own voices");
        }
        try {
            StringBuilder url = new StringBuilder(API_URL);
            url.append("?page_size=").append(pageSize);
            url.append("&page_number=").append(page);
            String trimmed = query == null ? "" : query.trim();
            if (!trimmed.isEmpty()) {
                url.append("&title=").append(URLEncoder.encode(trimmed, StandardCharsets.UTF_8).replace("+", "%20"));
            }
            if (mineOnly) {
                url.append("&self=true");
            } else {
                url.append("&sort_by=score");
            }
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url.toString()))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .GET();
            if (mineOnly) {
                request.header("Authorization", "Bearer " + apiKey);
            }
            HttpResponse<String> response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                String hint = switch (response.statusCode()) {
                    case 401, 403 -> " (check your API key)";
                    case 429 -> " (too many requests)";
                    default -> "";
                };
                return Result.error("Fish Audio returned " + response.statusCode() + hint);
            }
            JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
            List<Voice> voices = new ArrayList<>();
            JsonArray items = json.getAsJsonArray("items");
            if (items != null) {
                for (JsonElement element : items) {
                    if (!element.isJsonObject()) continue;
                    JsonObject item = element.getAsJsonObject();
                    String id = string(item, "_id");
                    if (id.isEmpty()) id = string(item, "id");
                    if (id.isEmpty()) continue;
                    String title = string(item, "title");
                    if (title.isEmpty()) title = "Untitled voice";
                    String author = "";
                    JsonElement authorElement = item.get("author");
                    if (authorElement != null && authorElement.isJsonObject()) {
                        author = string(authorElement.getAsJsonObject(), "nickname");
                    }
                    voices.add(new Voice(id, title, author));
                }
            }
            boolean hasMore = false;
            JsonElement more = json.get("has_more");
            if (more != null && more.isJsonPrimitive()) {
                hasMore = more.getAsBoolean();
            }
            return new Result(voices, hasMore, null);
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            return Result.error("could not reach Fish Audio (" + message + ")");
        }
    }

    private static String string(JsonObject object, String key) {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) return "";
        return element.getAsString().trim();
    }
}
