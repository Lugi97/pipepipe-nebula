package pipepipe.nebula.linkhandler;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ChannelTabs;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import java.util.List;

import pipepipe.nebula.NebulaApi;

/** Channel tabs, {@code https://nebula.tv/<slug>?tab=<tab>}. The id is the channel slug. */
public final class NebulaChannelTabLinkHandlerFactory extends ListLinkHandlerFactory {

    private static final NebulaChannelTabLinkHandlerFactory INSTANCE =
            new NebulaChannelTabLinkHandlerFactory();

    public static NebulaChannelTabLinkHandlerFactory getInstance() {
        return INSTANCE;
    }

    @Override
    public String getId(final String url) throws ParsingException {
        final NebulaUrl parsed = NebulaUrl.parse(url);
        if (parsed == null || parsed.segments.isEmpty()) {
            throw new ParsingException("Not a Nebula channel tab url: " + url);
        }
        return parsed.segments.get(0);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        final String tab = contentFilter == null || contentFilter.isEmpty()
                ? ChannelTabs.VIDEOS : contentFilter.get(0).getName();
        return NebulaApi.BASE_URL + "/" + id + "?tab=" + tab;
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        final NebulaUrl parsed = NebulaUrl.parse(url);
        if (parsed == null || parsed.segments.size() != 1 || parsed.isReservedRoot()) {
            return false;
        }
        final String tab = parsed.queryParam("tab");
        return ChannelTabs.VIDEOS.equals(tab) || ChannelTabs.PLAYLISTS.equals(tab);
    }
}
