package pipepipe.nebula.extractors;

import static pipepipe.nebula.NebulaJson.imageSrc;
import static pipepipe.nebula.NebulaJson.num;
import static pipepipe.nebula.NebulaJson.str;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItemExtractor;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import pipepipe.nebula.NebulaApi;
import pipepipe.nebula.linkhandler.NebulaPlaylistLinkHandlerFactory;

/** A series / channel playlist ({@code video_playlist}) or a class in a list. */
public class NebulaPlaylistInfoItemExtractor implements PlaylistInfoItemExtractor {

    private final JsonObject playlist;
    @Nullable
    private final String fallbackUploaderName;
    @Nullable
    private final String fallbackUploaderUrl;

    public NebulaPlaylistInfoItemExtractor(@Nonnull final JsonObject playlist) {
        this(playlist, null, null);
    }

    public NebulaPlaylistInfoItemExtractor(@Nonnull final JsonObject playlist,
                                           @Nullable final String fallbackUploaderName,
                                           @Nullable final String fallbackUploaderUrl) {
        this.playlist = playlist;
        this.fallbackUploaderName = fallbackUploaderName;
        this.fallbackUploaderUrl = fallbackUploaderUrl;
    }

    public static boolean isPlaylist(@Nullable final String type) {
        return "video_playlist".equals(type) || "class".equals(type);
    }

    private boolean isClass() {
        return "class".equals(str(playlist, "type"));
    }

    @Override
    public String getName() throws ParsingException {
        final String title = str(playlist, "title");
        if (title == null) {
            throw new ParsingException("Playlist has no title");
        }
        return title;
    }

    @Override
    public String getUrl() throws ParsingException {
        if (isClass()) {
            final String slug = str(playlist, "slug");
            if (slug == null) {
                throw new ParsingException("Class has no slug");
            }
            return NebulaPlaylistLinkHandlerFactory.getInstance()
                    .getUrl(NebulaPlaylistLinkHandlerFactory.CLASS_PREFIX + slug);
        }
        final String id = str(playlist, "id");
        if (id == null) {
            throw new ParsingException("Playlist has no id");
        }
        return NebulaPlaylistLinkHandlerFactory.getInstance().getUrl(id);
    }

    @Override
    public String getThumbnailUrl() {
        return isClass()
                ? imageSrc(playlist, "featured", "banner", "thumbnail")
                : imageSrc(playlist, "cover", "cover_fallback", "thumbnail");
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        String name = isClass() ? str(playlist, "creator") : str(playlist, "video_channel_title");
        if (name == null) {
            name = fallbackUploaderName;
        }
        return name == null ? "" : name;
    }

    @Nullable
    @Override
    public String getUploaderUrl() {
        final String slug = str(playlist, "video_channel_slug");
        return slug != null ? NebulaApi.BASE_URL + "/" + slug : fallbackUploaderUrl;
    }

    @Override
    public long getStreamCount() {
        return isClass() ? num(playlist, "lesson_count", -1)
                : num(playlist, "episodes_count", -1);
    }
}
