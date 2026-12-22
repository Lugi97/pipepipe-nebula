package pipepipe.nebula.extractors;

import static pipepipe.nebula.NebulaJson.arr;
import static pipepipe.nebula.NebulaJson.imageSrc;
import static pipepipe.nebula.NebulaJson.num;
import static pipepipe.nebula.NebulaJson.obj;
import static pipepipe.nebula.NebulaJson.str;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.ListExtractor;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.NeedLoginException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.playlist.PlaylistExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItemsCollector;

import java.io.IOException;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import pipepipe.nebula.NebulaApi;
import pipepipe.nebula.linkhandler.NebulaPlaylistLinkHandlerFactory;

/** Series / channel playlists, the user's library lists and classes. */
public class NebulaPlaylistExtractor extends PlaylistExtractor {

    private enum Kind { SERIES, WATCH_LATER, SAVED_EPISODES, CLASS }

    private final NebulaApi api;
    private Kind kind;
    /** Playlist metadata: the video_playlist object or the class object. */
    @Nullable
    private JsonObject meta;
    @Nullable
    private JsonObject firstPage;
    @Nullable
    private String firstPageUrl;

    public NebulaPlaylistExtractor(@Nonnull final StreamingService service,
                                   @Nonnull final ListLinkHandler linkHandler,
                                   @Nonnull final NebulaApi api) {
        super(service, linkHandler);
        this.api = api;
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        final String id = getId();
        if (id.startsWith("video_playlist:")) {
            kind = Kind.SERIES;
            meta = api.getJson(NebulaApi.CONTENT_API + "/video_playlists/" + id + "/", false);
            firstPageUrl = str(meta, "video_episodes_url");
            if (firstPageUrl == null) {
                firstPageUrl = NebulaApi.CONTENT_API + "/video_playlists/" + id
                        + "/video_episodes/";
            }
            firstPage = api.getJson(firstPageUrl, false);
        } else if (NebulaPlaylistLinkHandlerFactory.WATCH_LATER.equals(id)
                || NebulaPlaylistLinkHandlerFactory.SAVED_EPISODES.equals(id)) {
            if (!api.isLoggedIn()) {
                throw new NeedLoginException("Log in to Nebula in the plugin's account "
                        + "settings to see your library.");
            }
            kind = NebulaPlaylistLinkHandlerFactory.WATCH_LATER.equals(id)
                    ? Kind.WATCH_LATER : Kind.SAVED_EPISODES;
            firstPageUrl = kind == Kind.WATCH_LATER
                    ? NebulaApi.CONTENT_API + "/user_playlists/watch-later/video_episodes/"
                    + "?ordering=-added_to_playlist"
                    : NebulaApi.CONTENT_API + "/user_podcast_playlists/saved-episodes/"
                    + "podcast_episodes/?ordering=-added_to_playlist";
            firstPage = api.getJson(firstPageUrl, true);
        } else if (id.startsWith(NebulaPlaylistLinkHandlerFactory.CLASS_PREFIX)) {
            kind = Kind.CLASS;
            final String slug = id.substring(NebulaPlaylistLinkHandlerFactory.CLASS_PREFIX.length());
            // The first lesson embeds the class with all its lessons
            final JsonObject lesson =
                    api.getJson(NebulaApi.CONTENT_API + "/content/" + slug + "/1/", true);
            meta = obj(lesson, "class");
            if (meta == null) {
                throw new ContentNotAvailableException("This Nebula class has no lessons");
            }
        } else {
            throw new ContentNotAvailableException("Unknown Nebula playlist: " + id);
        }
    }

    private boolean needsAuth() {
        return kind == Kind.WATCH_LATER || kind == Kind.SAVED_EPISODES;
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        switch (kind) {
            case WATCH_LATER:
                return "Watch later";
            case SAVED_EPISODES:
                return "Saved episodes";
            default:
                final String title = str(meta, "title");
                if (title == null) {
                    throw new ParsingException("Playlist has no title");
                }
                return title;
        }
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        String url = null;
        if (kind == Kind.SERIES) {
            url = imageSrc(meta, "cover", "cover_fallback");
        } else if (kind == Kind.CLASS) {
            url = imageSrc(meta, "featured", "banner");
        }
        if (url == null && firstPage != null) {
            final JsonArray results = arr(firstPage, "results");
            if (results != null && !results.isEmpty() && results.get(0) instanceof JsonObject) {
                url = pipepipe.nebula.NebulaJson.contentThumbnail((JsonObject) results.get(0));
            }
        }
        return url == null ? "" : url;
    }

    @Override
    public String getUploaderUrl() {
        if (kind == Kind.SERIES) {
            final String slug = str(meta, "video_channel_slug");
            return slug == null ? "" : NebulaApi.BASE_URL + "/" + slug;
        }
        return "";
    }

    @Override
    public String getUploaderName() {
        String name = null;
        if (kind == Kind.SERIES) {
            name = str(meta, "video_channel_title");
        } else if (kind == Kind.CLASS) {
            name = str(meta, "creator");
        }
        return name == null ? "" : name;
    }

    @Override
    public String getUploaderAvatarUrl() {
        if (firstPage != null && kind == Kind.SERIES) {
            final JsonArray results = arr(firstPage, "results");
            if (results != null && !results.isEmpty() && results.get(0) instanceof JsonObject) {
                final String avatar = imageSrc((JsonObject) results.get(0), "channel_avatar");
                if (avatar != null) {
                    return avatar;
                }
            }
        }
        return "";
    }

    @Override
    public boolean isUploaderVerified() {
        return false;
    }

    @Override
    public long getStreamCount() {
        switch (kind) {
            case SERIES:
                return num(meta, "episodes_count", ListExtractor.ITEM_COUNT_UNKNOWN);
            case CLASS:
                return num(meta, "lesson_count", ListExtractor.ITEM_COUNT_UNKNOWN);
            default:
                return num(firstPage, "count", ListExtractor.ITEM_COUNT_UNKNOWN);
        }
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage() throws IOException, ExtractionException {
        final StreamInfoItemsCollector collector = new StreamInfoItemsCollector(getServiceId());
        if (kind == Kind.CLASS) {
            NebulaItems.collectStreams(api.isLoggedIn(), collector, arr(meta, "lessons"),
                    new NebulaStreamInfoItemExtractor.Uploader(str(meta, "creator"),
                            null, null, str(meta, "published_at")));
            return new InfoItemsPage<>(collector, null);
        }
        NebulaItems.collectStreams(api.isLoggedIn(), collector, firstPage, null);
        return new InfoItemsPage<>(collector, NebulaItems.nextPage(firstPage));
    }

    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nullable final Page page)
            throws IOException, ExtractionException {
        if (page == null || page.getUrl() == null) {
            return InfoItemsPage.emptyPage();
        }
        final JsonObject response = api.getJson(page.getUrl(), needsAuth());
        final StreamInfoItemsCollector collector = new StreamInfoItemsCollector(getServiceId());
        NebulaItems.collectStreams(api.isLoggedIn(), collector, response, null);
        return new InfoItemsPage<>(collector, NebulaItems.nextPage(response));
    }
}
