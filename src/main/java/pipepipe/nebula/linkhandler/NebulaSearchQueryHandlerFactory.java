package pipepipe.nebula.linkhandler;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.Filter;
import org.schabi.newpipe.extractor.search.filter.FilterItem;
import org.schabi.newpipe.extractor.search.filter.SearchFiltersBase;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.List;

import pipepipe.nebula.NebulaApi;

/**
 * Search. Nebula ranks results by relevance and has no sort options. The content filter picks
 * which search endpoints are queried, see {@code NebulaSearchExtractor}.
 */
public final class NebulaSearchQueryHandlerFactory extends SearchQueryHandlerFactory {

    public static final String ALL = "All";
    public static final String VIDEOS = "Videos";
    public static final String PODCASTS = "Podcasts";
    public static final String CHANNELS = "Channels";
    public static final String PLAYLISTS = "Playlists";

    private static final NebulaSearchQueryHandlerFactory INSTANCE =
            new NebulaSearchQueryHandlerFactory();

    private final Filters filters = new Filters();

    public static NebulaSearchQueryHandlerFactory getInstance() {
        return INSTANCE;
    }

    @Override
    public String getUrl(final String query,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) throws ParsingException {
        final String type = contentFilter == null || contentFilter.isEmpty()
                ? ALL : contentFilter.get(0).getName();
        try {
            return NebulaApi.BASE_URL + "/search?q=" + URLEncoder.encode(query, "UTF-8")
                    + "&type=" + URLEncoder.encode(type, "UTF-8");
        } catch (final UnsupportedEncodingException e) {
            throw new ParsingException("Could not encode query", e);
        }
    }

    @Override
    public String getSearchString(final String url) {
        final NebulaUrl parsed = NebulaUrl.parse(url);
        final String q = parsed == null ? null : parsed.queryParam("q");
        if (q == null) {
            return "";
        }
        try {
            return URLDecoder.decode(q, "UTF-8");
        } catch (final UnsupportedEncodingException | IllegalArgumentException e) {
            return q;
        }
    }

    @Override
    public Filter getAvailableContentFilter() {
        return filters.getContentFilters();
    }

    @Override
    public Filter getAvailableSortFilter() {
        return filters.getSortFilters();
    }

    @Override
    public FilterItem getFilterItem(final int filterId) {
        return filters.getFilterItem(filterId);
    }

    @Override
    public Filter getContentFilterSortFilterVariant(final int contentFilterId) {
        return filters.getContentFilterSortFilterVariant(contentFilterId);
    }

    private static final class Filters extends SearchFiltersBase {
        Filters() {
            init();
            build();
        }

        @Override
        protected void init() {
            final int all = builder.addFilterItem(
                    new FilterItem(Filter.ITEM_IDENTIFIER_UNKNOWN, ALL));
            final int videos = builder.addFilterItem(
                    new FilterItem(Filter.ITEM_IDENTIFIER_UNKNOWN, VIDEOS));
            final int podcasts = builder.addFilterItem(
                    new FilterItem(Filter.ITEM_IDENTIFIER_UNKNOWN, PODCASTS));
            final int channels = builder.addFilterItem(
                    new FilterItem(Filter.ITEM_IDENTIFIER_UNKNOWN, CHANNELS));
            final int playlists = builder.addFilterItem(
                    new FilterItem(Filter.ITEM_IDENTIFIER_UNKNOWN, PLAYLISTS));

            this.defaultContentFilterId = all;

            addContentFilter(builder.createSortGroup(null, true, new FilterItem[]{
                    builder.getFilterForId(all),
                    builder.getFilterForId(videos),
                    builder.getFilterForId(podcasts),
                    builder.getFilterForId(channels),
                    builder.getFilterForId(playlists),
            }));
        }
    }
}
