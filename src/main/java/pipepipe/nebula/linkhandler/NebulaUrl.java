package pipepipe.nebula.linkhandler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** Splits nebula.tv urls into path segments and query. */
public final class NebulaUrl {

    private static final Pattern NEBULA_URL = Pattern.compile(
            "^(?:https?://)?(?:www\\.)?nebula\\.(?:tv|app)(/[^?#]*)?(?:\\?([^#]*))?(?:#.*)?$",
            Pattern.CASE_INSENSITIVE);

    /** First path segments of nebula.tv pages that are not channels or content. */
    static final Set<String> RESERVED = new HashSet<>(Arrays.asList(
            "videos", "podcasts", "classes", "library", "login", "join", "signup", "account",
            "settings", "search", "explore", "browse", "categories", "category", "featured",
            "myshows", "my-shows", "home", "help", "faq", "terms", "privacy", "gift", "about",
            "jobs", "originals", "subscribe", "beta", "app", "api", "watch", "following"));

    @Nonnull
    public final List<String> segments;
    @Nonnull
    public final String query;

    private NebulaUrl(@Nonnull final List<String> segments, @Nonnull final String query) {
        this.segments = segments;
        this.query = query;
    }

    /** @return the parsed url, or null if it is not a nebula.tv url */
    @Nullable
    public static NebulaUrl parse(@Nullable final String url) {
        if (url == null) {
            return null;
        }
        final Matcher m = NEBULA_URL.matcher(url.trim());
        if (!m.matches()) {
            return null;
        }
        final List<String> segments = new ArrayList<>();
        final String path = m.group(1);
        if (path != null) {
            for (final String segment : path.split("/")) {
                if (!segment.isEmpty()) {
                    segments.add(segment);
                }
            }
        }
        final String query = m.group(2) == null ? "" : m.group(2);
        return new NebulaUrl(Collections.unmodifiableList(segments), query);
    }

    /** @return the value of a query parameter, or null */
    @Nullable
    public String queryParam(@Nonnull final String name) {
        for (final String pair : query.split("&")) {
            final int eq = pair.indexOf('=');
            final String key = eq < 0 ? pair : pair.substring(0, eq);
            if (key.equals(name)) {
                return eq < 0 ? "" : pair.substring(eq + 1);
            }
        }
        return null;
    }

    public boolean isReservedRoot() {
        return !segments.isEmpty() && RESERVED.contains(segments.get(0).toLowerCase());
    }

    /** Class urls ({@code /<class>/1?tab=lessons}) are playlists, as in the Grayjay plugin. */
    public boolean isClassUrl() {
        return "lessons".equals(queryParam("tab"))
                && (segments.size() == 1 || segments.size() == 2) && !isReservedRoot();
    }
}
