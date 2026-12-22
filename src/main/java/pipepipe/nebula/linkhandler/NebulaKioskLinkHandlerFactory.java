package pipepipe.nebula.linkhandler;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import java.util.List;

import pipepipe.nebula.NebulaApi;
import pipepipe.nebula.NebulaCategories;

/** Maps the kiosk ids to the nebula.tv pages showing the same content. */
public final class NebulaKioskLinkHandlerFactory extends ListLinkHandlerFactory {

    /*
     * The app takes a kiosk's title and icon from its id; plugins cannot set icons. "Recently
     * added" is known to the app (translated title, add icon). The other ids are shown as
     * written, with '_' as a space, and get the app's default icon. Explore categories use
     * their title as id ("Engineering") and {@code https://nebula.tv/explore/<slug>} as url.
     */
    public static final String LATEST_VIDEOS = "Recently added";
    public static final String LATEST_PODCASTS = "Podcasts";
    public static final String WATCH_LATER = "Watch_later";
    public static final String SAVED_EPISODES = "Saved_episodes";

    private static final NebulaKioskLinkHandlerFactory INSTANCE =
            new NebulaKioskLinkHandlerFactory();

    public static NebulaKioskLinkHandlerFactory getInstance() {
        return INSTANCE;
    }

    @Override
    public String getId(final String url) throws ParsingException {
        final NebulaUrl parsed = NebulaUrl.parse(url);
        if (parsed != null) {
            if (parsed.segments.size() == 1 && "videos".equals(parsed.segments.get(0))) {
                return LATEST_VIDEOS;
            }
            if (parsed.segments.size() == 1 && "podcasts".equals(parsed.segments.get(0))) {
                return LATEST_PODCASTS;
            }
            if (parsed.segments.size() == 2 && "library".equals(parsed.segments.get(0))
                    && "watch-later".equals(parsed.segments.get(1))) {
                return WATCH_LATER;
            }
            if (parsed.segments.size() == 2 && "library".equals(parsed.segments.get(0))
                    && "saved-episodes".equals(parsed.segments.get(1))) {
                return SAVED_EPISODES;
            }
            if (parsed.segments.size() == 2 && "explore".equals(parsed.segments.get(0))) {
                final String title = NebulaCategories.titleOf(parsed.segments.get(1));
                if (title != null) {
                    return title;
                }
            }
        }
        throw new ParsingException("Not a Nebula kiosk url: " + url);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) throws ParsingException {
        switch (id) {
            case LATEST_VIDEOS:
                return NebulaApi.BASE_URL + "/videos";
            case LATEST_PODCASTS:
                return NebulaApi.BASE_URL + "/podcasts";
            case WATCH_LATER:
                return NebulaApi.BASE_URL + "/library/watch-later";
            case SAVED_EPISODES:
                return NebulaApi.BASE_URL + "/library/saved-episodes";
            default:
                final String slug = NebulaCategories.slugOf(id);
                if (slug != null) {
                    return NebulaApi.BASE_URL + "/explore/" + slug;
                }
                throw new ParsingException("Unknown Nebula kiosk: " + id);
        }
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        try {
            getId(url);
            return true;
        } catch (final ParsingException e) {
            return false;
        }
    }
}
