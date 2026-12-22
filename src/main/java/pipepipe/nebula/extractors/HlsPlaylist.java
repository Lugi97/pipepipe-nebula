package pipepipe.nebula.extractors;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** Minimal parser for the parts of an HLS master playlist that Nebula uses. */
final class HlsPlaylist {

    private static final Pattern ATTRIBUTE =
            Pattern.compile("([A-Z0-9-]+)=(\"[^\"]*\"|[^,]*)");

    static final class Variant {
        String url;
        int width = -1;
        int height = -1;
        long bandwidth = -1;
        double frameRate = -1;
        @Nullable
        String codecs;
        @Nullable
        String audioGroup;
    }

    static final class Rendition {
        String type;
        String url;
        @Nullable
        String groupId;
        @Nullable
        String language;
        @Nullable
        String name;
        boolean isDefault;
    }

    final List<Variant> variants = new ArrayList<>();
    final List<Rendition> renditions = new ArrayList<>();

    private HlsPlaylist() {
    }

    /**
     * @param body    the master playlist
     * @param baseUrl the url the playlist was finally served from (after redirects), used to
     *                resolve relative uris
     */
    @Nonnull
    static HlsPlaylist parseMaster(@Nonnull final String body, @Nonnull final String baseUrl) {
        final HlsPlaylist playlist = new HlsPlaylist();
        final String[] lines = body.split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            final String line = lines[i].trim();
            if (line.startsWith("#EXT-X-STREAM-INF:")) {
                final Map<String, String> attrs =
                        attributes(line.substring("#EXT-X-STREAM-INF:".length()));
                // the uri is the next non-comment line
                String uri = null;
                while (i + 1 < lines.length) {
                    final String next = lines[++i].trim();
                    if (!next.isEmpty() && !next.startsWith("#")) {
                        uri = next;
                        break;
                    }
                }
                if (uri == null) {
                    break;
                }
                final Variant variant = new Variant();
                variant.url = resolve(baseUrl, uri);
                variant.bandwidth = parseLong(attrs.get("BANDWIDTH"));
                variant.codecs = attrs.get("CODECS");
                variant.audioGroup = attrs.get("AUDIO");
                final String resolution = attrs.get("RESOLUTION");
                if (resolution != null && resolution.contains("x")) {
                    final String[] wh = resolution.split("x");
                    variant.width = (int) parseLong(wh[0]);
                    variant.height = (int) parseLong(wh[1]);
                }
                try {
                    final String fps = attrs.get("FRAME-RATE");
                    variant.frameRate = fps == null ? -1 : Double.parseDouble(fps);
                } catch (final NumberFormatException ignored) {
                    // unknown frame rate
                }
                playlist.variants.add(variant);
            } else if (line.startsWith("#EXT-X-MEDIA:")) {
                final Map<String, String> attrs =
                        attributes(line.substring("#EXT-X-MEDIA:".length()));
                final String uri = attrs.get("URI");
                if (uri == null) {
                    continue;
                }
                final Rendition rendition = new Rendition();
                rendition.type = attrs.get("TYPE");
                rendition.url = resolve(baseUrl, uri);
                rendition.groupId = attrs.get("GROUP-ID");
                rendition.language = attrs.get("LANGUAGE");
                rendition.name = attrs.get("NAME");
                rendition.isDefault = "YES".equals(attrs.get("DEFAULT"));
                playlist.renditions.add(rendition);
            }
        }
        return playlist;
    }

    /** @return the absolute urls of the segments of a media playlist */
    @Nonnull
    static List<String> segmentUrls(@Nonnull final String body, @Nonnull final String baseUrl) {
        final List<String> segments = new ArrayList<>();
        for (final String raw : body.split("\\r?\\n")) {
            final String line = raw.trim();
            if (!line.isEmpty() && !line.startsWith("#")) {
                segments.add(resolve(baseUrl, line));
            }
        }
        return segments;
    }

    @Nonnull
    static Map<String, String> attributes(@Nonnull final String list) {
        final Map<String, String> attrs = new HashMap<>();
        final Matcher m = ATTRIBUTE.matcher(list);
        while (m.find()) {
            String value = m.group(2);
            if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                value = value.substring(1, value.length() - 1);
            }
            attrs.put(m.group(1), value);
        }
        return attrs;
    }

    /**
     * Resolves an uri against the url of the playlist that references it. Done by hand because
     * Nebula's CDN paths contain colons and JWTs, which {@link java.net.URI} handles poorly.
     */
    @Nonnull
    static String resolve(@Nonnull final String baseUrl, @Nonnull final String uri) {
        if (uri.startsWith("http://") || uri.startsWith("https://")) {
            return uri;
        }
        String base = baseUrl;
        final int query = base.indexOf('?');
        if (query >= 0) {
            base = base.substring(0, query);
        }
        final int fragment = base.indexOf('#');
        if (fragment >= 0) {
            base = base.substring(0, fragment);
        }
        if (uri.startsWith("/")) {
            final int hostEnd = base.indexOf('/', base.indexOf("://") + 3);
            return (hostEnd < 0 ? base : base.substring(0, hostEnd)) + uri;
        }
        return base.substring(0, base.lastIndexOf('/') + 1) + uri;
    }

    private static long parseLong(@Nullable final String s) {
        if (s == null) {
            return -1;
        }
        try {
            return Long.parseLong(s.trim());
        } catch (final NumberFormatException e) {
            return -1;
        }
    }
}
