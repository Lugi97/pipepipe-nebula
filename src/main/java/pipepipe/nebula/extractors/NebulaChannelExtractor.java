package pipepipe.nebula.extractors;

import static pipepipe.nebula.NebulaJson.arr;
import static pipepipe.nebula.NebulaJson.imageSrc;
import static pipepipe.nebula.NebulaJson.str;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ChannelTabs;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.search.filter.Filter;
import org.schabi.newpipe.extractor.search.filter.FilterItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItemsCollector;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import pipepipe.nebula.NebulaApi;
import pipepipe.nebula.NebulaJson;
import pipepipe.nebula.linkhandler.NebulaChannelTabLinkHandlerFactory;

/** A video channel or a podcast channel. The initial page lists its newest episodes. */
public class NebulaChannelExtractor extends ChannelExtractor {

    private final NebulaApi api;
    private JsonObject channel;

    public NebulaChannelExtractor(@Nonnull final StreamingService service,
                                  @Nonnull final ListLinkHandler linkHandler,
                                  @Nonnull final NebulaApi api) {
        super(service, linkHandler);
        this.api = api;
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        channel = fetchChannel(api, getId());
    }

    @Nonnull
    static JsonObject fetchChannel(@Nonnull final NebulaApi api, @Nonnull final String slug)
            throws IOException, ExtractionException {
        final JsonObject channel =
                api.getJson(NebulaApi.CONTENT_API + "/content/" + slug + "/", false);
        if (!NebulaChannelInfoItemExtractor.isChannel(str(channel, "type"))) {
            throw new ContentNotAvailableException("This Nebula link is not a channel");
        }
        return channel;
    }

    /** First page of the episodes of a channel object. */
    @Nonnull
    static String episodesUrl(@Nonnull final JsonObject channel) throws ParsingException {
        final String id = str(channel, "id");
        if (id == null) {
            throw new ParsingException("Channel has no id");
        }
        return "podcast_channel".equals(str(channel, "type"))
                ? NebulaApi.CONTENT_API + "/podcast_channels/" + id
                + "/podcast_episodes/?ordering=-published_at"
                : NebulaApi.CONTENT_API + "/video_channels/" + id
                + "/video_episodes/?ordering=-published_at";
    }

    /** Uploader info for episodes that come without channel fields. */
    @Nonnull
    static NebulaStreamInfoItemExtractor.Uploader uploaderOf(@Nonnull final JsonObject channel) {
        final String slug = str(channel, "slug");
        return new NebulaStreamInfoItemExtractor.Uploader(
                str(channel, "title"),
                slug == null ? null : NebulaApi.BASE_URL + "/" + slug,
                NebulaJson.channelAvatar(channel),
                null);
    }

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String title = str(channel, "title");
        if (title == null) {
            throw new ParsingException("Channel has no title");
        }
        return title;
    }

    @Override
    public String getAvatarUrl() {
        return NebulaJson.channelAvatar(channel);
    }

    @Override
    public String getBannerUrl() {
        return imageSrc(channel, "banner", "hero", "featured");
    }

    @Override
    public long getSubscriberCount() {
        return UNKNOWN_SUBSCRIBER_COUNT;
    }

    @Override
    public String getDescription() {
        return str(channel, "description");
    }

    @Nonnull
    @Override
    public List<ListLinkHandler> getTabs() throws ParsingException {
        final JsonArray playlists = arr(channel, "playlists");
        if (playlists == null || playlists.isEmpty()) {
            return Collections.emptyList();
        }
        final List<ListLinkHandler> tabs = new ArrayList<>();
        tabs.add(NebulaChannelTabLinkHandlerFactory.getInstance().fromQuery(getId(),
                Collections.singletonList(
                        new FilterItem(Filter.ITEM_IDENTIFIER_UNKNOWN, ChannelTabs.PLAYLISTS)),
                null));
        return tabs;
    }

    @Nonnull
    @Override
    public InfoItemsPage<StreamInfoItem> getInitialPage() throws IOException, ExtractionException {
        return getPage(new Page(episodesUrl(channel)));
    }

    @Override
    public InfoItemsPage<StreamInfoItem> getPage(@Nullable final Page page)
            throws IOException, ExtractionException {
        if (page == null || page.getUrl() == null) {
            return InfoItemsPage.emptyPage();
        }
        final JsonObject response = api.getJson(page.getUrl(), false);
        final StreamInfoItemsCollector collector = new StreamInfoItemsCollector(getServiceId());
        NebulaItems.collectStreams(api.isLoggedIn(), collector, response,
                channel == null ? null : uploaderOf(channel));
        return new InfoItemsPage<>(collector, NebulaItems.nextPage(response));
    }
}
