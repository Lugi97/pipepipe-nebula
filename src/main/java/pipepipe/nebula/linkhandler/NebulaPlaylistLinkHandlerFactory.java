package pipepipe.nebula.linkhandler;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.search.filter.FilterItem;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import pipepipe.nebula.NebulaApi;

/**
 * Playlists. The url formats follow the Grayjay plugin so links are interchangeable:
 * <ul>
 *     <li>series / channel playlists:
 *     {@code https://content.api.nebula.app/video_playlists/<id>/video_episodes/},
 *     id {@code video_playlist:<uuid>}</li>
 *     <li>library: {@code https://nebula.tv/library/watch-later} and
 *     {@code .../saved-episodes}, id {@code watch-later} / {@code saved-episodes}</li>
 *     <li>classes: {@code https://nebula.tv/<class>/1?tab=lessons}, id {@code class:<slug>}</li>
 * </ul>
 */
public final class NebulaPlaylistLinkHandlerFactory extends ListLinkHandlerFactory {

    public static final String WATCH_LATER = "watch-later";
    public static final String SAVED_EPISODES = "saved-episodes";
    public static final String CLASS_PREFIX = "class:";

    private static final Pattern API_PLAYLIST = Pattern.compile(
            "^https?://content\\.api\\.nebula\\.app/video_playlists/(video_playlist:[0-9a-fA-F-]+)"
                    + "(?:/(?:video_episodes/?)?)?(?:\\?.*)?$");

    private static final NebulaPlaylistLinkHandlerFactory INSTANCE =
            new NebulaPlaylistLinkHandlerFactory();

    public static NebulaPlaylistLinkHandlerFactory getInstance() {
        return INSTANCE;
    }

    @Override
    public String getId(final String url) throws ParsingException {
        final Matcher m = API_PLAYLIST.matcher(url);
        if (m.matches()) {
            return m.group(1);
        }
        final NebulaUrl parsed = NebulaUrl.parse(url);
        if (parsed != null) {
            if (isLibrary(parsed)) {
                return parsed.segments.get(1);
            }
            if (parsed.isClassUrl()) {
                return CLASS_PREFIX + parsed.segments.get(0);
            }
        }
        throw new ParsingException("Not a Nebula playlist url: " + url);
    }

    @Override
    public String getUrl(final String id,
                         final List<FilterItem> contentFilter,
                         final List<FilterItem> sortFilter) throws ParsingException {
        if (id.startsWith("video_playlist:")) {
            return NebulaApi.CONTENT_API + "/video_playlists/" + id + "/video_episodes/";
        }
        if (WATCH_LATER.equals(id) || SAVED_EPISODES.equals(id)) {
            return NebulaApi.BASE_URL + "/library/" + id;
        }
        if (id.startsWith(CLASS_PREFIX)) {
            return NebulaApi.BASE_URL + "/" + id.substring(CLASS_PREFIX.length())
                    + "/1?tab=lessons";
        }
        throw new ParsingException("Unknown Nebula playlist id: " + id);
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        if (url == null) {
            return false;
        }
        if (API_PLAYLIST.matcher(url).matches()) {
            return true;
        }
        final NebulaUrl parsed = NebulaUrl.parse(url);
        return parsed != null && (isLibrary(parsed) || parsed.isClassUrl());
    }

    private static boolean isLibrary(final NebulaUrl parsed) {
        return parsed.segments.size() == 2
                && "library".equalsIgnoreCase(parsed.segments.get(0))
                && (WATCH_LATER.equals(parsed.segments.get(1))
                || SAVED_EPISODES.equals(parsed.segments.get(1)));
    }
}
