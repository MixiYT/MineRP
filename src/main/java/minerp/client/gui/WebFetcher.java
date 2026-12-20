package minerp.client.gui;

import java.net.http.HttpResponse;
import java.net.http.HttpRequest;
import java.net.http.HttpClient;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import java.util.regex.Matcher;
import java.nio.charset.StandardCharsets;

public final class WebFetcher {
	public record WebPageResult(String url, String title, String body, boolean error) {
	}

	private static final HttpClient CLIENT = HttpClient.newBuilder()
			.followRedirects(HttpClient.Redirect.NORMAL)
			.connectTimeout(Duration.ofSeconds(6))
			.build();

	private static final Pattern TITLE_PATTERN = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
	private static final Pattern STRIP_BLOCKS = Pattern.compile("<(script|style|noscript|svg|head)[^>]*>.*?</\\1>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
	private static final Pattern BLOCK_BREAKS = Pattern.compile("<(br|p|div|li|tr|h[1-6])[^>]*>", Pattern.CASE_INSENSITIVE);
	private static final Pattern ANY_TAG = Pattern.compile("<[^>]+>");

	private WebFetcher() {
	}

	public static String normalizeUrl(String raw) {
		String s = raw == null ? "" : raw.trim();
		if (s.isEmpty())
			return "";
		if (!s.startsWith("http://") && !s.startsWith("https://")) {
			s = "https://" + s;
		}
		return s;
	}

	public static CompletableFuture<WebPageResult> fetchAsync(String rawUrl) {
		String url = normalizeUrl(rawUrl);
		return CompletableFuture.supplyAsync(() -> {
			try {
				URI uri = URI.create(url);
				String scheme = uri.getScheme();
				if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
					return new WebPageResult(url, "Error", "Only http:// and https:// URLs are supported.", true);
				}
				HttpRequest req = HttpRequest.newBuilder(uri)
						.timeout(Duration.ofSeconds(8))
						.header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) MineRPBrowser/1.0")
						.header("Accept", "text/html,text/plain;q=0.9,*/*;q=0.8")
						.GET()
						.build();
				HttpResponse<byte[]> resp = CLIENT.send(req, HttpResponse.BodyHandlers.ofByteArray());
				byte[] bytes = resp.body();
				int maxLen = Math.min(bytes.length, 200_000);
				String html = new String(bytes, 0, maxLen, StandardCharsets.UTF_8);

				String title = uri.getHost() != null ? uri.getHost() : url;
				Matcher tm = TITLE_PATTERN.matcher(html);
				if (tm.find()) {
					String t = decodeEntities(ANY_TAG.matcher(tm.group(1)).replaceAll("")).replaceAll("\\s+", " ").trim();
					if (!t.isEmpty())
						title = t;
				}

				String cleaned = STRIP_BLOCKS.matcher(html).replaceAll(" ");
				cleaned = BLOCK_BREAKS.matcher(cleaned).replaceAll("\n");
				cleaned = ANY_TAG.matcher(cleaned).replaceAll(" ");
				cleaned = decodeEntities(cleaned);

				StringBuilder sb = new StringBuilder();
				for (String line : cleaned.split("\\r?\\n")) {
					String trimmed = line.replaceAll("[ \\t]+", " ").trim();
					if (!trimmed.isEmpty()) {
						sb.append(trimmed).append('\n');
						if (sb.length() > 8000)
							break;
					}
				}
				String body = sb.length() > 0 ? sb.toString().trim() : "(Empty page, HTTP " + resp.statusCode() + ")";
				return new WebPageResult(url, title, body, false);
			} catch (Exception e) {
				String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
				return new WebPageResult(url, "Connection Error", msg, true);
			}
		});
	}

	private static String decodeEntities(String s) {
		return s.replace("&nbsp;", " ")
				.replace("&amp;", "&")
				.replace("&lt;", "<")
				.replace("&gt;", ">")
				.replace("&quot;", "\"")
				.replace("&#39;", "'")
				.replace("&apos;", "'")
				.replace("&mdash;", "-")
				.replace("&ndash;", "-")
				.replace("&laquo;", "\"")
				.replace("&raquo;", "\"");
	}
}
