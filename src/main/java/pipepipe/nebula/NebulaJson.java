package pipepipe.nebula;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.localization.DateWrapper;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

import javax.annotation.Nullable;

/**
 * Null-safe accessors for Nebula API objects. Nebula omits or nulls fields depending on the
 * content type (videos, podcast episodes, lessons...), so every access goes through here.
 */
public final class NebulaJson {

    private NebulaJson() {
    }

    @Nullable
    public static JsonObject obj(@Nullable final JsonObject o, final String key) {
        final Object v = o == null ? null : o.get(key);
        return v instanceof JsonObject ? (JsonObject) v : null;
    }

    @Nullable
    public static JsonArray arr(@Nullable final JsonObject o, final String key) {
        final Object v = o == null ? null : o.get(key);
        return v instanceof JsonArray ? (JsonArray) v : null;
    }

    @Nullable
    public static String str(@Nullable final JsonObject o, final String key) {
        final Object v = o == null ? null : o.get(key);
        return v instanceof String && !((String) v).isEmpty() ? (String) v : null;
    }

    public static long num(@Nullable final JsonObject o, final String key, final long def) {
        final Object v = o == null ? null : o.get(key);
        return v instanceof Number ? ((Number) v).longValue() : def;
    }

    public static boolean bool(@Nullable final JsonObject o, final String key, final boolean def) {
        final Object v = o == null ? null : o.get(key);
        return v instanceof Boolean ? (Boolean) v : def;
    }

    /** First non-empty string among the keys. */
    @Nullable
    public static String firstStr(@Nullable final JsonObject o, final String... keys) {
        for (final String key : keys) {
            final String v = str(o, key);
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    /** {@code images.<key>.src} for the first key that has one. */
    @Nullable
    public static String imageSrc(@Nullable final JsonObject item, final String... keys) {
        final JsonObject images = obj(item, "images");
        for (final String key : keys) {
            final String src = str(obj(images, key), "src");
            if (src != null) {
                return src;
            }
        }
        return null;
    }

    /** {@code assets.<key>} (a plain url string) for the first key that has one. */
    @Nullable
    public static String assetUrl(@Nullable final JsonObject item, final String... keys) {
        final JsonObject assets = obj(item, "assets");
        for (final String key : keys) {
            final String url = str(assets, key);
            if (url != null) {
                return url;
            }
        }
        return null;
    }

    /** Thumbnail of a video episode, podcast episode or lesson. */
    @Nullable
    public static String contentThumbnail(@Nullable final JsonObject item) {
        String url = imageSrc(item, "thumbnail", "avatar");
        if (url == null) {
            url = assetUrl(item, "regular", "square-640", "stripped-original");
        }
        if (url == null) {
            url = imageSrc(item, "channel_avatar");
        }
        return url;
    }

    /** Avatar of a video or podcast channel object. */
    @Nullable
    public static String channelAvatar(@Nullable final JsonObject channel) {
        final String url = imageSrc(channel, "avatar");
        return url != null ? url
                : assetUrl(channel, "regular", "square-640", "stripped-original");
    }

    @Nullable
    public static DateWrapper parseDate(@Nullable final String iso) {
        if (iso == null) {
            return null;
        }
        try {
            return new DateWrapper(OffsetDateTime.parse(iso));
        } catch (final DateTimeParseException e) {
            return null;
        }
    }

    /** Turns an {@code app_path} or a nebula.tv share url into {@code https://nebula.tv/<path>}. */
    @Nullable
    public static String webUrl(@Nullable final JsonObject item) {
        String path = str(item, "app_path");
        if (path == null) {
            final String share = str(item, "share_url");
            if (share == null) {
                return null;
            }
            path = share.replaceFirst("^https?://(www\\.)?nebula\\.tv/", "");
        }
        while (path.startsWith("/")) {
            path = path.substring(1);
        }
        while (path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return NebulaApi.BASE_URL + "/" + path;
    }
}
