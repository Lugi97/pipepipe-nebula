package pipepipe.nebula.extractors;

import static pipepipe.nebula.NebulaJson.arr;
import static pipepipe.nebula.NebulaJson.str;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.MultiInfoItemsCollector;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelTabExtractor;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.ChannelTabs;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;

import java.io.IOException;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import pipepipe.nebula.NebulaApi;
import pipepipe.nebula.linkhandler.NebulaUrl;

/** The playlists (series) of a channel, or its videos when the videos tab is requested. */
public class NebulaChannelTabExtractor extends ChannelTabExtractor {

    private final NebulaApi api;
    private JsonObject channel;

    public NebulaChannelTabExtractor(@Nonnull final StreamingService service,
                                     @Nonnull final ListLinkHandler linkHandler,
                                     @Nonnull final NebulaApi api) {
        super(service, linkHandler);
        this.api = api;
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        channel = NebulaChannelExtractor.fetchChannel(api, getId());
    }

    /** The tab comes from the content filter, or from the url when built with fromUrl. */
    @Nonnull
    @Override
    public String getTab() {
        if (!getLinkHandler().getContentFilters().isEmpty()) {
            return super.getTab();
        }
        final NebulaUrl url = NebulaUrl.parse(getLinkHandler().getOriginalUrl());
        final String tab = url == null ? null : url.queryParam("tab");
        return tab == null ? ChannelTabs.VIDEOS : tab;
    }

    private boolean isPlaylistsTab() {
        return ChannelTabs.PLAYLISTS.equals(getTab());
    }

    @Nonnull
    @Override
    public InfoItemsPage<InfoItem> getInitialPage() throws IOException, ExtractionException {
        if (isPlaylistsTab()) {
            final MultiInfoItemsCollector collector = new MultiInfoItemsCollector(getServiceId());
            final String slug = str(channel, "slug");
            NebulaItems.collectAny(api.isLoggedIn(), collector, arr(channel, "playlists"), str(channel, "title"),
                    slug == null ? null : NebulaApi.BASE_URL + "/" + slug);
            return new InfoItemsPage<>(collector, null);
        }
        return getPage(new Page(NebulaChannelExtractor.episodesUrl(channel)));
    }

    @Override
    public InfoItemsPage<InfoItem> getPage(@Nullable final Page page)
            throws IOException, ExtractionException {
        if (page == null || page.getUrl() == null) {
            return InfoItemsPage.emptyPage();
        }
        final JsonObject response = api.getJson(page.getUrl(), false);
        final MultiInfoItemsCollector collector = new MultiInfoItemsCollector(getServiceId());
        NebulaItems.collectAny(api.isLoggedIn(), collector, arr(response, "results"), null, null);
        return new InfoItemsPage<>(collector, NebulaItems.nextPage(response));
    }
}
