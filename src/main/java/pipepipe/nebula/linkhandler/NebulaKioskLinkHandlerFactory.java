package pipepipe.nebula.linkhandler;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import java.util.List;

import pipepipe.nebula.NebulaApi;

/** Maps the kiosk ids to the nebula.tv pages showing the same content. */
public final class NebulaKioskLinkHandlerFactory extends ListLinkHandlerFactory {

    /*
     * The app picks a kiosk's title and icon from its id, plugins cannot set icons. These ids
     * are ones the app knows: "Recently added" gets a translated title and the add icon,
     * "Recommended Podcasts" the microphone icon, "Featured" the star icon (and the translated
     * title "Featured", there is no id with a star and a "Watch later" title), "Recommended
     * Lives" the TV icon. Unknown ids get a flame icon.
     */
    public static final String LATEST_VIDEOS = "Recently added";
    public static final String LATEST_PODCASTS = "Recommended Podcasts";
    public static final String WATCH_LATER = "Featured";
    public static final String SAVED_EPISODES = "Recommended Lives";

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
