package pipepipe.nebula.extractors;

import static pipepipe.nebula.NebulaJson.firstStr;
import static pipepipe.nebula.NebulaJson.imageSrc;
import static pipepipe.nebula.NebulaJson.num;
import static pipepipe.nebula.NebulaJson.str;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.StreamInfoItemExtractor;
import org.schabi.newpipe.extractor.stream.StreamType;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import pipepipe.nebula.NebulaApi;
import pipepipe.nebula.NebulaJson;

/** A video episode, podcast episode or class lesson in a list. */
public class NebulaStreamInfoItemExtractor implements StreamInfoItemExtractor {

    private final JsonObject item;
    @Nullable
    private final Uploader fallbackUploader;

    /** Uploader shown for items that do not name one themselves (class lessons, playlists). */
    public static final class Uploader {
        @Nullable
        final String name;
        @Nullable
        final String url;
        @Nullable
        final String avatarUrl;
        @Nullable
        final String publishedAt;

        public Uploader(@Nullable final String name, @Nullable final String url,
                        @Nullable final String avatarUrl, @Nullable final String publishedAt) {
            this.name = name;
            this.url = url;
            this.avatarUrl = avatarUrl;
            this.publishedAt = publishedAt;
        }
    }

    public NebulaStreamInfoItemExtractor(@Nonnull final JsonObject item) {
        this(item, null);
    }

    public NebulaStreamInfoItemExtractor(@Nonnull final JsonObject item,
                                         @Nullable final Uploader fallbackUploader) {
        this.item = item;
        this.fallbackUploader = fallbackUploader;
    }

    public static boolean isStream(@Nullable final String type) {
        return "video_episode".equals(type) || "podcast_episode".equals(type)
                || "lesson".equals(type);
    }

    @Override
    public String getName() throws ParsingException {
        final String title = str(item, "title");
        if (title == null) {
            throw new ParsingException("Item has no title");
        }
        return title;
    }

    @Override
    public String getUrl() throws ParsingException {
        final String url = NebulaJson.webUrl(item);
        if (url == null) {
            throw new ParsingException("Item has no url");
        }
        return url;
    }

    @Override
    public String getThumbnailUrl() {
        return NebulaJson.contentThumbnail(item);
    }

    @Override
    public StreamType getStreamType() {
        return "podcast_episode".equals(str(item, "type"))
                ? StreamType.AUDIO_STREAM : StreamType.VIDEO_STREAM;
    }

    @Override
    public long getDuration() {
        return num(item, "duration", -1);
    }

    @Override
    public long getViewCount() {
        return -1; // Nebula exposes no view counts
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        final String name = str(item, "channel_title");
        if (name != null) {
            return name;
        }
        return fallbackUploader != null && fallbackUploader.name != null
                ? fallbackUploader.name : "";
    }

    @Override
    public String getUploaderUrl() {
        final String slug = str(item, "channel_slug");
        if (slug != null) {
            return NebulaApi.BASE_URL + "/" + slug;
        }
        return fallbackUploader != null && fallbackUploader.url != null
                ? fallbackUploader.url : "";
    }

    @Nullable
    @Override
    public String getUploaderAvatarUrl() {
        final String avatar = imageSrc(item, "channel_avatar");
        if (avatar != null) {
            return avatar;
        }
        return fallbackUploader != null ? fallbackUploader.avatarUrl : null;
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        final String date = str(item, "published_at");
        if (date != null) {
            return date;
        }
        return fallbackUploader != null ? fallbackUploader.publishedAt : null;
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        return NebulaJson.parseDate(getTextualUploadDate());
    }

    @Nullable
    @Override
    public String getShortDescription() {
        return firstStr(item, "short_description");
    }
}
