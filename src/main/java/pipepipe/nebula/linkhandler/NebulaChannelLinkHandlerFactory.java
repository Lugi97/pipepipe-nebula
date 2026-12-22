package pipepipe.nebula.linkhandler;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import java.util.List;

import pipepipe.nebula.NebulaApi;

/** Video and podcast channels, {@code https://nebula.tv/<slug>}. The id is the slug. */
public final class NebulaChannelLinkHandlerFactory extends ListLinkHandlerFactory {

    private static final NebulaChannelLinkHandlerFactory INSTANCE =
            new NebulaChannelLinkHandlerFactory();

    public static NebulaChannelLinkHandlerFactory getInstance() {
        return INSTANCE;
    }

    @Override
    public String getId(final String url) throws ParsingException {
        final NebulaUrl parsed = NebulaUrl.parse(url);
        if (parsed == null || parsed.segments.size() != 1) {
            throw new ParsingException("Not a Nebula channel url: " + url);
        }
        return parsed.segments.get(0);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) {
        return NebulaApi.BASE_URL + "/" + id;
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        final NebulaUrl parsed = NebulaUrl.parse(url);
        return parsed != null && parsed.segments.size() == 1
                && !parsed.isReservedRoot() && !parsed.isClassUrl();
    }
}
