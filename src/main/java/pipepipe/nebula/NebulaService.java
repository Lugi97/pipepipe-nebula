package pipepipe.nebula;

import static org.schabi.newpipe.extractor.StreamingService.ServiceInfo.MediaCapability.AUDIO;
import static org.schabi.newpipe.extractor.StreamingService.ServiceInfo.MediaCapability.VIDEO;

import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.channel.ChannelTabExtractor;
import org.schabi.newpipe.extractor.comments.CommentsExtractor;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.kiosk.KioskList;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandlerFactory;
import org.schabi.newpipe.extractor.playlist.PlaylistExtractor;
import org.schabi.newpipe.extractor.plugin.PluginPreferences;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.subscription.SubscriptionExtractor;
import org.schabi.newpipe.extractor.suggestion.SuggestionExtractor;

import java.util.Arrays;

import pipepipe.nebula.extractors.NebulaChannelExtractor;
import pipepipe.nebula.extractors.NebulaChannelTabExtractor;
import pipepipe.nebula.extractors.NebulaKioskExtractor;
import pipepipe.nebula.extractors.NebulaPlaylistExtractor;
import pipepipe.nebula.extractors.NebulaSearchExtractor;
import pipepipe.nebula.extractors.NebulaStreamExtractor;
import pipepipe.nebula.linkhandler.NebulaChannelLinkHandlerFactory;
import pipepipe.nebula.linkhandler.NebulaChannelTabLinkHandlerFactory;
import pipepipe.nebula.linkhandler.NebulaKioskLinkHandlerFactory;
import pipepipe.nebula.linkhandler.NebulaPlaylistLinkHandlerFactory;
import pipepipe.nebula.linkhandler.NebulaSearchQueryHandlerFactory;
import pipepipe.nebula.linkhandler.NebulaStreamLinkHandlerFactory;

/**
 * Nebula (https://nebula.tv). The serviceId is assigned by the host and passed on unchanged.
 * Browsing and search work without an account; playback of most videos needs a login with an
 * active subscription (see {@link NebulaApi}).
 */
public class NebulaService extends StreamingService {

    private final PluginPreferences preferences;
    private final NebulaApi api;

    public NebulaService(final int id, final PluginPreferences preferences) {
        super(id, "Nebula", Arrays.asList(VIDEO, AUDIO));
        this.preferences = preferences;
        this.api = new NebulaApi(this);
    }

    /** Setting: report opened videos to Nebula as watched to the end. */
    public static final String SETTING_MARK_WATCHED = "mark_watched";

    /** Setting: slugs of the Explore categories shown as kiosks. */
    public static final String SETTING_EXPLORE_CATEGORIES = "explore_categories";

    public boolean isMarkWatchedEnabled() {
        return preferences.getBoolean(SETTING_MARK_WATCHED);
    }

    @Override
    public String getBaseUrl() {
        return NebulaApi.BASE_URL;
    }

    /**
     * The CDN urls in the manifest carry a token valid for about a day. With the watch history
     * setting on, cached infos are reused only briefly: a video served from the cache is not
     * fetched again, so it would not be reported to Nebula.
     */
    @Override
    public long getInfoCacheExpirationMillis() {
        return isMarkWatchedEnabled() ? 60L * 1000L : 2L * 60L * 60L * 1000L;
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Link handlers
    //////////////////////////////////////////////////////////////////////////*/

    @Override
    public LinkHandlerFactory getStreamLHFactory() {
        return NebulaStreamLinkHandlerFactory.getInstance();
    }

    @Override
    public ListLinkHandlerFactory getChannelLHFactory() {
        return NebulaChannelLinkHandlerFactory.getInstance();
    }

    @Override
    public ListLinkHandlerFactory getChannelTabLHFactory() {
        return NebulaChannelTabLinkHandlerFactory.getInstance();
    }

    @Override
    public ListLinkHandlerFactory getPlaylistLHFactory() {
        return NebulaPlaylistLinkHandlerFactory.getInstance();
    }

    @Override
    public SearchQueryHandlerFactory getSearchQHFactory() {
        return NebulaSearchQueryHandlerFactory.getInstance();
    }

    @Override
    public ListLinkHandlerFactory getCommentsLHFactory() {
        return null;
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Extractors
    //////////////////////////////////////////////////////////////////////////*/

    @Override
    public SearchExtractor getSearchExtractor(final SearchQueryHandler queryHandler) {
        return new NebulaSearchExtractor(this, queryHandler, api);
    }

    @Override
    public SuggestionExtractor getSuggestionExtractor() {
        return null;
    }

    @Override
    public SubscriptionExtractor getSubscriptionExtractor() {
        return null;
    }

    @Override
    public KioskList getKioskList() throws ExtractionException {
        final KioskList list = new KioskList(this);
        final NebulaKioskLinkHandlerFactory handler = NebulaKioskLinkHandlerFactory.getInstance();
        final KioskList.KioskExtractorFactory factory = (service, url, kioskId) ->
                new NebulaKioskExtractor(service, handler.fromUrl(url), kioskId, api);
        try {
            list.addKioskEntry(factory, handler, NebulaKioskLinkHandlerFactory.LATEST_VIDEOS);
            list.addKioskEntry(factory, handler, NebulaKioskLinkHandlerFactory.LATEST_PODCASTS);
            if (api.isLoggedIn()) {
                list.addKioskEntry(factory, handler, NebulaKioskLinkHandlerFactory.WATCH_LATER);
                list.addKioskEntry(factory, handler, NebulaKioskLinkHandlerFactory.SAVED_EPISODES);
            }
            final java.util.Set<String> categories =
                    preferences.getStringSet(SETTING_EXPLORE_CATEGORIES);
            for (final java.util.Map.Entry<String, String> category
                    : NebulaCategories.all().entrySet()) {
                if (categories.contains(category.getKey())) {
                    list.addKioskEntry(factory, handler, category.getValue());
                }
            }
        } catch (final Exception e) {
            throw new ExtractionException("Could not create the Nebula kiosks", e);
        }
        list.setDefaultKiosk(NebulaKioskLinkHandlerFactory.LATEST_VIDEOS);
        return list;
    }

    @Override
    public ChannelExtractor getChannelExtractor(final ListLinkHandler linkHandler) {
        return new NebulaChannelExtractor(this, linkHandler, api);
    }

    @Override
    public ChannelTabExtractor getChannelTabExtractor(final ListLinkHandler linkHandler) {
        return new NebulaChannelTabExtractor(this, linkHandler, api);
    }

    @Override
    public PlaylistExtractor getPlaylistExtractor(final ListLinkHandler linkHandler) {
        return new NebulaPlaylistExtractor(this, linkHandler, api);
    }

    @Override
    public StreamExtractor getStreamExtractor(final LinkHandler linkHandler) {
        return new NebulaStreamExtractor(this, linkHandler, api);
    }

    @Override
    public CommentsExtractor getCommentsExtractor(final ListLinkHandler linkHandler)
            throws ExtractionException {
        throw new ExtractionException("Nebula has no comments");
    }
}
