package pipepipe.nebula.extractors;

import static pipepipe.nebula.NebulaJson.str;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.channel.ChannelInfoItemExtractor;
import org.schabi.newpipe.extractor.exceptions.ParsingException;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import pipepipe.nebula.NebulaApi;
import pipepipe.nebula.NebulaJson;

/** A video or podcast channel in a list. */
public class NebulaChannelInfoItemExtractor implements ChannelInfoItemExtractor {

    private final JsonObject channel;

    public NebulaChannelInfoItemExtractor(@Nonnull final JsonObject channel) {
        this.channel = channel;
    }

    public static boolean isChannel(@Nullable final String type) {
        return "video_channel".equals(type) || "podcast_channel".equals(type);
    }

    @Override
    public String getName() throws ParsingException {
        final String title = str(channel, "title");
        if (title == null) {
            throw new ParsingException("Channel has no title");
        }
        return title;
    }

    @Override
    public String getUrl() throws ParsingException {
        final String slug = str(channel, "slug");
        if (slug != null) {
            return NebulaApi.BASE_URL + "/" + slug;
        }
        final String url = NebulaJson.webUrl(channel);
        if (url == null) {
            throw new ParsingException("Channel has no url");
        }
        return url;
    }

    @Override
    public String getThumbnailUrl() {
        return NebulaJson.channelAvatar(channel);
    }

    @Override
    public String getDescription() {
        final String description = str(channel, "description");
        return description == null ? "" : description;
    }

    @Override
    public long getSubscriberCount() {
        return -1;
    }

    @Override
    public long getStreamCount() {
        return -1;
    }

    @Override
    public boolean isVerified() {
        return false;
    }
}
