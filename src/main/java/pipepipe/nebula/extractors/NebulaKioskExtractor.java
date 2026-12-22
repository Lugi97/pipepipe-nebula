package pipepipe.nebula.extractors;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.NeedLoginException;
import org.schabi.newpipe.extractor.kiosk.KioskExtractor;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItemsCollector;

import java.io.IOException;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import pipepipe.nebula.NebulaApi;
import pipepipe.nebula.NebulaCategories;
import pipepipe.nebula.linkhandler.NebulaKioskLinkHandlerFactory;

/** Newest videos and podcast episodes, the user's watch later list and saved episodes. */
public class NebulaKioskExtractor extends KioskExtractor<StreamInfoItem> {

    private final NebulaApi api;

    public NebulaKioskExtractor(@Nonnull final StreamingService service,
                                @Nonnull final ListLinkHandler linkHandler,
                                @Nonnull final String kioskId,
                                @Nonnull final NebulaApi api) {
        super(service, linkHandler, kioskId);
        this.api = api;
    }

    private boolean needsAuth() {
        return NebulaKioskLinkHandlerFactory.WATCH_LATER.equals(getId())
                || NebulaKioskLinkHandlerFactory.SAVED_EPISODES.equals(getId());
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader) throws ExtractionException {
        if (needsAuth() && !api.isLoggedIn()) {
            throw new NeedLoginException(
                    "Log in to Nebula in the plugin's account settings to see this list.");
        }
    }

    @Nonnull
    @Override
    public String getName() {
        return getId();
    }

    @Nonnull
    private String firstPageUrl() throws ExtractionException {
        switch (getId()) {
            case NebulaKioskLinkHandlerFactory.LATEST_VIDEOS:
                return NebulaApi.CONTENT_API + "/video_episodes/?ordering=-published_at";
            case NebulaKioskLinkHandlerFactory.LATEST_PODCASTS:
                return NebulaApi.CONTENT_API + "/podcast_episodes/?ordering=-published_at";
            case NebulaKioskLinkHandlerFactory.WATCH_LATER:
                return NebulaApi.CONTENT_API
                        + "/user_playlists/watch-later/video_episodes/?ordering=-added_to_playlist";
            case NebulaKioskLinkHandlerFactory.SAVED_EPISODES:
                return NebulaApi.CONTENT_API + "/user_podcast_playlists/saved-episodes/"
                        + "podcast_episodes/?ordering=-added_to_playlist";
            default:
                final String slug = NebulaCategories.slugOf(getId());
                if (slug != null) {
                    return NebulaApi.CONTENT_API + "/video_episodes/?category=" + slug
                            + "&ordering=-published_at";
                }
                throw new ExtractionException("Unknown Nebula kiosk: " + getId());
        }
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage() throws IOException, ExtractionException {
        return getPage(new Page(firstPageUrl()));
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
