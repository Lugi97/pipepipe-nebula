package pipepipe.nebula;

import org.schabi.newpipe.extractor.downloader.CancellableCall;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import javax.annotation.Nonnull;

/** Plain JDK downloader that, like the app's OkHttp one, follows redirects. */
final class TestDownloader extends Downloader {

    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(20))
            .build();

    @Override
    public Response execute(@Nonnull final Request request) throws IOException {
        final byte[] body = request.dataToSend();
        final HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(request.url()))
                .timeout(Duration.ofSeconds(30))
                .method(request.httpMethod(), body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofByteArray(body));
        if (request.headers() != null) {
            for (final Map.Entry<String, List<String>> header : request.headers().entrySet()) {
                for (final String value : header.getValue()) {
                    builder.header(header.getKey(), value);
                }
            }
        }
        try {
            final HttpResponse<byte[]> response =
                    client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
            return new Response(response.statusCode(), "", response.headers().map(),
                    new String(response.body(), StandardCharsets.UTF_8), response.body(),
                    response.uri().toString());
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    @Override
    public CancellableCall executeAsync(@Nonnull final Request request,
                                        final AsyncCallback callback) {
        throw new UnsupportedOperationException();
    }
}
