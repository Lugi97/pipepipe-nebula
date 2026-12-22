package pipepipe.nebula.extractors;

import static pipepipe.nebula.NebulaJson.arr;
import static pipepipe.nebula.NebulaJson.str;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.MultiInfoItemsCollector;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.stream.StreamInfoItemsCollector;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** Turns Nebula list responses ({@code {"next": ..., "results": [...]}}) into info items. */
final class NebulaItems {

    private NebulaItems() {
    }

    @Nullable
    static Page nextPage(@Nonnull final JsonObject response) {
        final String next = str(response, "next");
        return next == null ? null : new Page(next);
    }

    /** @param loggedIn without a login, subscriber-only items are marked as paid */
    static void collectStreams(final boolean loggedIn,
                               @Nonnull final StreamInfoItemsCollector collector,
                               @Nullable final JsonArray items,
                               @Nullable final NebulaStreamInfoItemExtractor.Uploader fallback) {
        if (items == null) {
            return;
        }
        for (final Object o : items) {
            if (o instanceof JsonObject) {
                final String type = str((JsonObject) o, "type");
                if (type == null || NebulaStreamInfoItemExtractor.isStream(type)) {
                    collector.commit(new NebulaStreamInfoItemExtractor(
                            (JsonObject) o, fallback, loggedIn));
                }
            }
        }
    }

    static void collectStreams(final boolean loggedIn,
                               @Nonnull final StreamInfoItemsCollector collector,
                               @Nonnull final JsonObject response,
                               @Nullable final NebulaStreamInfoItemExtractor.Uploader fallback) {
        collectStreams(loggedIn, collector, arr(response, "results"), fallback);
    }

    /** Collects streams, channels and playlists, telling them apart by their {@code type}. */
    static void collectAny(final boolean loggedIn,
                           @Nonnull final MultiInfoItemsCollector collector,
                           @Nullable final JsonArray items,
                           @Nullable final String fallbackUploaderName,
                           @Nullable final String fallbackUploaderUrl) {
        if (items == null) {
            return;
        }
        for (final Object o : items) {
            if (!(o instanceof JsonObject)) {
                continue;
            }
            final JsonObject item = (JsonObject) o;
            final String type = str(item, "type");
            if (NebulaStreamInfoItemExtractor.isStream(type)) {
                collector.commit(new NebulaStreamInfoItemExtractor(item, null, loggedIn));
            } else if (NebulaChannelInfoItemExtractor.isChannel(type)) {
                collector.commit(new NebulaChannelInfoItemExtractor(item));
            } else if (NebulaPlaylistInfoItemExtractor.isPlaylist(type)) {
                collector.commit(new NebulaPlaylistInfoItemExtractor(
                        item, fallbackUploaderName, fallbackUploaderUrl));
            }
        }
    }
}
