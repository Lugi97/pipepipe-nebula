package pipepipe.nebula;

import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;

import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.NeedLoginException;
import org.schabi.newpipe.extractor.exceptions.PaidContentException;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * HTTP access to the Nebula APIs, modelled after the web client (and the Grayjay plugin).
 *
 * <p>Authentication: the web login stores the user's API key in the cookie
 * {@code nebula_auth.apiToken}. PipePipe captures the Cookie header after the WebView login and
 * hands it to {@link StreamingService#setTokens(String)}. The API key is exchanged at
 * {@code users.api.nebula.app/api/v1/authorization/} for a short lived JWT that is sent as a
 * Bearer token to {@code content.api.nebula.app}. Without a login the same endpoint hands out an
 * anonymous JWT, which plays the free sample videos.</p>
 */
public final class NebulaApi {

    public static final String BASE_URL = "https://nebula.tv";
    public static final String CONTENT_API = "https://content.api.nebula.app";
    static final String AUTHORIZATION_URL = "https://users.api.nebula.app/api/v1/authorization/";
    public static final String APP_VERSION = "25.6.0";
    static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    static final String API_TOKEN_COOKIE = "nebula_auth.apiToken";

    /** The JWT is valid for longer, refreshing early costs one cheap request. */
    private static final long JWT_LIFETIME_MS = 30L * 60L * 1000L;

    private final StreamingService service;

    @Nullable
    private String jwt;
    @Nullable
    private String jwtApiKey;
    private long jwtFetchedAt;
    /** The stored login was rejected by Nebula, the current JWT is anonymous. */
    private boolean loginRejected;

    public NebulaApi(@Nonnull final StreamingService service) {
        this.service = service;
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Login
    //////////////////////////////////////////////////////////////////////////*/

    /**
     * @return the Nebula API key of the logged in user, or null. Accepts either the Cookie header
     * stored by the WebView login or a raw API key entered as a Cookie override.
     */
    @Nullable
    public String getApiKey() {
        final String tokens = service.getTokens();
        if (tokens == null || tokens.trim().isEmpty()) {
            return null;
        }
        if (!tokens.contains("=")) {
            return tokens.trim();
        }
        for (final String part : tokens.split(";")) {
            final int eq = part.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            if (part.substring(0, eq).trim().equals(API_TOKEN_COOKIE)) {
                String value = part.substring(eq + 1).trim();
                try {
                    value = URLDecoder.decode(value, "UTF-8");
                } catch (final UnsupportedEncodingException | IllegalArgumentException ignored) {
                    // keep the raw value
                }
                if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                    value = value.substring(1, value.length() - 1);
                }
                return value.isEmpty() ? null : value;
            }
        }
        return null;
    }

    public boolean isLoggedIn() {
        return getApiKey() != null;
    }

    /**
     * @param forceRefresh discard the cached token, e.g. after a 401/403
     * @return a Bearer JWT, anonymous when no (valid) login exists
     */
    @Nonnull
    public synchronized String getJwt(final boolean forceRefresh)
            throws IOException, ExtractionException {
        final String apiKey = getApiKey();
        final boolean keyChanged = apiKey == null ? jwtApiKey != null : !apiKey.equals(jwtApiKey);
        if (!forceRefresh && jwt != null && !keyChanged
                && System.currentTimeMillis() - jwtFetchedAt < JWT_LIFETIME_MS) {
            return jwt;
        }

        String token = null;
        loginRejected = false;
        if (apiKey != null) {
            final Response response = requestJwt(apiKey);
            if (response.responseCode() == 401 || response.responseCode() == 403) {
                // Expired or revoked login: keep free content working with an anonymous token
                loginRejected = true;
            } else {
                token = parseJwt(response);
            }
        }
        if (token == null) {
            token = parseJwt(requestJwt(null));
        }

        jwt = token;
        jwtApiKey = apiKey;
        jwtFetchedAt = System.currentTimeMillis();
        return token;
    }

    /** True if Nebula rejected the stored login when the current token was obtained. */
    public synchronized boolean isLoginRejected() {
        return loginRejected;
    }

    private Response requestJwt(@Nullable final String apiKey)
            throws IOException, ExtractionException {
        final Map<String, List<String>> headers = baseHeaders();
        headers.put("Nebula-App-Version", single(APP_VERSION));
        headers.put("Nebula-Platform", single("web"));
        if (apiKey != null) {
            headers.put("Authorization", single("Token " + apiKey));
        }
        return downloader().post(AUTHORIZATION_URL, headers, new byte[0]);
    }

    @Nonnull
    private static String parseJwt(final Response response) throws ExtractionException {
        if (response.responseCode() >= 400) {
            throw new ExtractionException("Could not get a Nebula token (HTTP "
                    + response.responseCode() + ")");
        }
        final String token = NebulaJson.str(parseObject(response.responseBody()), "token");
        if (token == null) {
            throw new ExtractionException("Nebula authorization response has no token");
        }
        return token;
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Requests
    //////////////////////////////////////////////////////////////////////////*/

    @Nonnull
    public static Downloader downloader() {
        return NewPipe.getDownloader();
    }

    @Nonnull
    static Map<String, List<String>> baseHeaders() {
        final Map<String, List<String>> headers = new HashMap<>();
        headers.put("User-Agent", single(USER_AGENT));
        headers.put("Accept", single("application/json, text/plain, */*"));
        headers.put("Origin", single(BASE_URL));
        headers.put("Referer", single(BASE_URL + "/"));
        return headers;
    }

    @Nonnull
    private Map<String, List<String>> authHeaders(@Nonnull final String token) {
        final Map<String, List<String>> headers = baseHeaders();
        headers.put("Authorization", single("Bearer " + token));
        headers.put("Nebula-App-Version", single(APP_VERSION));
        headers.put("Nebula-Platform", single("web"));
        return headers;
    }

    /**
     * GET a JSON object.
     *
     * @param auth always send a Bearer token, an anonymous one without login. Otherwise the
     *             token is sent only when logged in: Nebula leaves subscriber content (e.g.
     *             premium podcast episodes) out of listings fetched without the user's token.
     */
    @Nonnull
    public JsonObject getJson(@Nonnull final String url, final boolean auth)
            throws IOException, ExtractionException {
        final Response response = get(url, auth);
        checkResponse(response);
        return parseObject(response.responseBody());
    }

    /**
     * GET, with a Bearer token if {@code auth} is set or the user is logged in. A 401/403 is
     * retried once with a fresh token; a rejected login falls back to an anonymous token.
     */
    @Nonnull
    public Response get(@Nonnull final String url, final boolean auth)
            throws IOException, ExtractionException {
        if (!auth && !isLoggedIn()) {
            return downloader().get(url, baseHeaders());
        }
        Response response = downloader().get(url, authHeaders(getJwt(false)));
        if (response.responseCode() == 401 || response.responseCode() == 403) {
            response = downloader().get(url, authHeaders(getJwt(true)));
        }
        return response;
    }

    /**
     * Stores the watch progress of a video episode, podcast episode or lesson, as the web
     * player does.
     *
     * @param kind    {@code video_episodes}, {@code podcast_episodes} or {@code lessons}
     * @param seconds the position; the duration marks the content as watched
     */
    public void setProgress(@Nonnull final String kind, @Nonnull final String contentId,
                            final long seconds) throws IOException, ExtractionException {
        final String url = CONTENT_API + "/" + kind + "/" + contentId + "/progress/";
        final byte[] body = ("{\"value\":" + seconds + "}").getBytes("UTF-8");
        Response response = patch(url, body, getJwt(false));
        if (response.responseCode() == 401 || response.responseCode() == 403) {
            response = patch(url, body, getJwt(true));
        }
        checkResponse(response);
    }

    private Response patch(final String url, final byte[] body, final String token)
            throws IOException, ExtractionException {
        final Map<String, List<String>> headers = authHeaders(token);
        headers.put("Content-Type", single("application/json"));
        return downloader().execute(Request.newBuilder()
                .post(url, body)
                .httpMethod("PATCH")
                .headers(headers)
                .build());
    }

    /** GET without any Nebula API headers, for HLS playlists. Follows redirects. */
    @Nonnull
    public static Response getPlain(@Nonnull final String url)
            throws IOException, ExtractionException {
        final Map<String, List<String>> headers = new HashMap<>();
        headers.put("User-Agent", single(USER_AGENT));
        headers.put("Origin", single(BASE_URL));
        headers.put("Referer", single(BASE_URL + "/"));
        return downloader().get(url, headers);
    }

    /** Body of {@link #getPlain(String)}, failing on HTTP errors. */
    @Nonnull
    public static String getText(@Nonnull final String url)
            throws IOException, ExtractionException {
        final Response response = getPlain(url);
        if (response.responseCode() >= 400) {
            throw new ExtractionException("HTTP " + response.responseCode() + " for " + url);
        }
        return response.responseBody();
    }

    /** Maps Nebula error codes to the PipePipe exception types. */
    public void checkResponse(@Nonnull final Response response) throws ExtractionException {
        final int code = response.responseCode();
        if (code < 400) {
            return;
        }
        if (code == 401 || code == 403) {
            if (!isLoggedIn()) {
                throw new NeedLoginException("This content is only available to Nebula "
                        + "subscribers. Log in to Nebula in the plugin's account settings.");
            }
            if (isLoginRejected()) {
                throw new NeedLoginException(
                        "Your Nebula login has expired. Please log in again.");
            }
            throw new PaidContentException(
                    "This content requires an active Nebula subscription.");
        }
        if (code == 404 || code == 410) {
            throw new ContentNotAvailableException("This Nebula content does not exist "
                    + "(HTTP " + code + ")");
        }
        if (code == 429) {
            throw new ExtractionException(
                    "Nebula is limiting requests (HTTP 429). Please try again in a minute.");
        }
        throw new ExtractionException("Nebula API error (HTTP " + code + ")");
    }

    @Nonnull
    static JsonObject parseObject(@Nonnull final String body) throws ExtractionException {
        try {
            return JsonParser.object().from(body);
        } catch (final JsonParserException e) {
            throw new ExtractionException("Could not parse Nebula response", e);
        }
    }

    @Nonnull
    static List<String> single(@Nonnull final String value) {
        final List<String> list = new ArrayList<>(1);
        list.add(value);
        return list;
    }
}
