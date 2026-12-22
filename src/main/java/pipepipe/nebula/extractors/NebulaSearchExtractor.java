package pipepipe.nebula.extractors;

import static pipepipe.nebula.NebulaJson.arr;
import static pipepipe.nebula.NebulaJson.str;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.MultiInfoItemsCollector;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchExtractor;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nonnull;

import pipepipe.nebula.NebulaApi;
import pipepipe.nebula.linkhandler.NebulaSearchQueryHandlerFactory;

/**
 * Nebula has a search endpoint per content type. A filter maps to one or more of them; their
 * pages are fetched side by side and merged. The page keeps the next url of every endpoint
 * that has more results in {@link Page#getIds()}.
 */
public class NebulaSearchExtractor extends SearchExtractor {

    private final NebulaApi api;

    public NebulaSearchExtractor(@Nonnull final StreamingService service,
                                 @Nonnull final SearchQueryHandler linkHandler,
                                 @Nonnull final NebulaApi api) {
        super(service, linkHandler);
        this.api = api;
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader) {
        // all requests happen when pages are loaded
    }

    @Nonnull
    private String filter() {
        return getLinkHandler().getContentFilters().isEmpty()
                ? NebulaSearchQueryHandlerFactory.ALL
                : getLinkHandler().getContentFilters().get(0).getName();
    }

    @Nonnull
    private List<String> initialUrls() throws ExtractionException {
        final String q;
        try {
            q = URLEncoder.encode(getSearchString(), "UTF-8");
        } catch (final UnsupportedEncodingException e) {
            throw new ExtractionException(e);
        }
        final String api = NebulaApi.CONTENT_API;
        final String videos = api + "/video_episodes/search/?q=" + q;
        final String podcasts = api + "/podcast_episodes/search/?q=" + q;
        final String videoChannels = api + "/video_channels/search/?q=" + q;
        final String podcastChannels = api + "/podcast_channels/search/?q=" + q;
        final String series = api + "/video_playlists/search/?q=" + q
                + "&video_playlist_type=miniseries";
        final String classes = api + "/classes/search/?q=" + q;

        final List<String> urls = new ArrayList<>();
        switch (filter()) {
            case NebulaSearchQueryHandlerFactory.VIDEOS:
                urls.add(videos);
                break;
            case NebulaSearchQueryHandlerFactory.PODCASTS:
                urls.add(podcasts);
                break;
            case NebulaSearchQueryHandlerFactory.CHANNELS:
                urls.add(videoChannels);
                urls.add(podcastChannels);
                break;
            case NebulaSearchQueryHandlerFactory.PLAYLISTS:
                urls.add(series);
                urls.add(classes);
                break;
            default:
                urls.add(videoChannels);
                urls.add(videos);
                urls.add(podcasts);
                break;
        }
        return urls;
    }

    @Override
    protected InfoItemsPage<InfoItem> getInitialPageInternal()
            throws IOException, ExtractionException {
        return fetch(initialUrls());
    }

    @Override
    protected InfoItemsPage<InfoItem> getPageInternal(final Page page)
            throws IOException, ExtractionException {
        final List<String> urls = page.getIds() != null && !page.getIds().isEmpty()
                ? page.getIds() : java.util.Collections.singletonList(page.getUrl());
        return fetch(urls);
    }

    @Nonnull
    private InfoItemsPage<InfoItem> fetch(@Nonnull final List<String> urls)
            throws IOException, ExtractionException {
        final MultiInfoItemsCollector collector = new MultiInfoItemsCollector(getServiceId());
        final List<String> next = new ArrayList<>();
        for (final String url : urls) {
            final JsonObject response = api.getJson(url, false);
            NebulaItems.collectAny(api.isLoggedIn(), collector, arr(response, "results"), null, null);
            final String nextUrl = str(response, "next");
            if (nextUrl != null) {
                next.add(nextUrl);
            }
        }
        // SearchExtractor requires a page url, the ids carry all of them
        final Page nextPage = next.isEmpty() ? null
                : new Page(next.get(0), null, next, null, null);
        return new InfoItemsPage<>(collector, nextPage);
    }
}
