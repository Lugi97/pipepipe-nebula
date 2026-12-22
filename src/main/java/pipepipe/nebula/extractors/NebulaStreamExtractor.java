package pipepipe.nebula.extractors;

import static pipepipe.nebula.NebulaJson.bool;
import static pipepipe.nebula.NebulaJson.imageSrc;
import static pipepipe.nebula.NebulaJson.num;
import static pipepipe.nebula.NebulaJson.obj;
import static pipepipe.nebula.NebulaJson.str;

import com.grack.nanojson.JsonObject;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.InfoItemExtractor;
import org.schabi.newpipe.extractor.InfoItemsCollector;
import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.NeedLoginException;
import org.schabi.newpipe.extractor.exceptions.PaidContentException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.Description;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItemsCollector;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.stream.SubtitlesStream;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import pipepipe.nebula.NebulaApi;
import pipepipe.nebula.NebulaJson;
import pipepipe.nebula.NebulaService;

/**
 * Video episodes and class lessons are served as HLS with a separate audio rendition: every
 * resolution becomes a video-only stream and the audio rendition an audio stream, which the
 * player merges. Podcast episodes are plain MP3 files.
 */
public class NebulaStreamExtractor extends StreamExtractor {

    private final NebulaApi api;
    private JsonObject content;
    private String type;

    @Nullable
    private String masterUrl;
    @Nullable
    private HlsPlaylist master;
    @Nullable
    private List<SubtitlesStream> subtitles;

    public NebulaStreamExtractor(@Nonnull final StreamingService service,
                                 @Nonnull final LinkHandler linkHandler,
                                 @Nonnull final NebulaApi api) {
        super(service, linkHandler);
        this.api = api;
    }

    @Override
    public void onFetchPage(@Nonnull final Downloader downloader)
            throws IOException, ExtractionException {
        content = api.getJson(
                NebulaApi.CONTENT_API + "/content/" + getLinkHandler().getId() + "/", true);
        type = str(content, "type");

        if (!NebulaStreamInfoItemExtractor.isStream(type)) {
            throw new ContentNotAvailableException("This Nebula link is a "
                    + (type == null ? "page" : type.replace('_', ' '))
                    + ", not a video or podcast episode");
        }

        if (isPodcast()) {
            if (str(content, "episode_url") == null) {
                throw restricted();
            }
        } else {
            if (isLesson() && !bool(content, "entitled", true)) {
                throw restricted();
            }
            loadManifest();
        }
        reportWatched();
    }

    /**
     * Optional: PipePipe does not tell plugins what is played, so with the setting enabled a
     * video counts as watched on Nebula once it is opened. Failures never block playback.
     */
    private void reportWatched() {
        if (!(getService() instanceof NebulaService)
                || !((NebulaService) getService()).isMarkWatchedEnabled()
                || !api.isLoggedIn()) {
            return;
        }
        final String contentId = str(content, "id");
        final long duration = num(content, "duration", 0);
        if (contentId == null || duration <= 0) {
            return;
        }
        final String kind = isPodcast() ? "podcast_episodes"
                : isLesson() ? "lessons" : "video_episodes";
        try {
            api.setProgress(kind, contentId, duration);
        } catch (final Exception ignored) {
            // watch history is best effort
        }
    }

    private void loadManifest() throws IOException, ExtractionException {
        final String contentId = str(content, "id");
        if (contentId == null) {
            throw new ParsingException("Nebula content has no id");
        }
        final String kind = isLesson() ? "lessons" : "video_episodes";

        Response response = null;
        String requestUrl = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            requestUrl = NebulaApi.CONTENT_API + "/" + kind + "/" + contentId
                    + "/manifest.m3u8?token=" + encode(api.getJwt(attempt > 0))
                    + "&app_version=" + encode(NebulaApi.APP_VERSION) + "&platform=web";
            response = NebulaApi.getPlain(requestUrl);
            if (response.responseCode() != 401 && response.responseCode() != 403) {
                break;
            }
        }
        api.checkResponse(response);

        // Child playlists are relative to the CDN url the manifest redirected to
        final String latest = response.latestUrl();
        masterUrl = latest == null || latest.isEmpty() ? requestUrl : latest;
        master = HlsPlaylist.parseMaster(response.responseBody(), masterUrl);
        if (master.variants.isEmpty()) {
            throw new ExtractionException("Nebula returned no video streams");
        }
    }

    private ExtractionException restricted() {
        if (!api.isLoggedIn()) {
            return new NeedLoginException("This content is only available to Nebula "
                    + "subscribers. Log in to Nebula in the plugin's account settings.");
        }
        return new PaidContentException("This content requires an active Nebula subscription.");
    }

    private boolean isPodcast() {
        return "podcast_episode".equals(type);
    }

    private boolean isLesson() {
        return "lesson".equals(type);
    }

    @Nonnull
    private static String encode(@Nonnull final String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (final UnsupportedEncodingException e) {
            return s;
        }
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Metadata
    //////////////////////////////////////////////////////////////////////////*/

    @Nonnull
    @Override
    public String getName() throws ParsingException {
        final String title = str(content, "title");
        if (title == null) {
            throw new ParsingException("Nebula content has no title");
        }
        return title;
    }

    @Nonnull
    @Override
    public String getThumbnailUrl() {
        final String url = NebulaJson.contentThumbnail(content);
        return url == null ? "" : url;
    }

    @Nonnull
    @Override
    public Description getDescription() {
        String description = str(content, "description");
        if (description == null) {
            description = str(obj(content, "class"), "description");
        }
        return description == null ? Description.EMPTY_DESCRIPTION
                : new Description(description, Description.PLAIN_TEXT);
    }

    @Override
    public long getLength() {
        return Math.max(0, num(content, "duration", 0));
    }

    @Nullable
    @Override
    public String getTextualUploadDate() {
        final String date = str(content, "published_at");
        return date != null ? date : str(obj(content, "class"), "published_at");
    }

    @Nullable
    @Override
    public DateWrapper getUploadDate() {
        return NebulaJson.parseDate(getTextualUploadDate());
    }

    @Nonnull
    @Override
    public String getUploaderUrl() {
        final String slug = str(content, "channel_slug");
        return slug == null ? "" : NebulaApi.BASE_URL + "/" + slug;
    }

    @Nonnull
    @Override
    public String getUploaderName() {
        String name = str(content, "channel_title");
        if (name == null) {
            name = str(obj(content, "class"), "creator");
        }
        return name == null ? "" : name;
    }

    @Nonnull
    @Override
    public String getUploaderAvatarUrl() {
        final String url = imageSrc(content, "channel_avatar");
        return url == null ? "" : url;
    }

    @Nonnull
    @Override
    public String getCategory() {
        final String category = str(content, "genre_category_title");
        return category == null ? "" : category;
    }

    @Override
    public StreamType getStreamType() {
        return isPodcast() ? StreamType.AUDIO_STREAM : StreamType.VIDEO_STREAM;
    }

    @Override
    public boolean isSupportComments() {
        return false;
    }

    @Override
    public boolean isSupportBulletComments() {
        return false;
    }

    @Override
    public boolean isSupportRelatedItems() {
        return "video_episode".equals(type);
    }

    @Nullable
    @Override
    public InfoItemsCollector<? extends InfoItem, ? extends InfoItemExtractor> getRelatedItems()
            throws IOException, ExtractionException {
        if (!"video_episode".equals(type)) {
            return null;
        }
        final String contentId = str(content, "id");
        final JsonObject response = api.getJson(NebulaApi.CONTENT_API + "/video_episodes/"
                + contentId + "/more/?context_view=featured&page_size=20", false);
        final StreamInfoItemsCollector collector = new StreamInfoItemsCollector(getServiceId());
        NebulaItems.collectStreams(api.isLoggedIn(), collector, response, null);
        return collector;
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Streams
    //////////////////////////////////////////////////////////////////////////*/

    @Nonnull
    @Override
    public String getHlsUrl() {
        return masterUrl == null ? "" : masterUrl;
    }

    private boolean hasSeparateAudio() {
        if (master == null) {
            return false;
        }
        for (final HlsPlaylist.Rendition r : master.renditions) {
            if ("AUDIO".equals(r.type)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public List<AudioStream> getAudioStreams() {
        final List<AudioStream> streams = new ArrayList<>();
        if (isPodcast()) {
            streams.add(new AudioStream.Builder()
                    .setId("mp3")
                    .setContent(str(content, "episode_url"), true)
                    .setMediaFormat(MediaFormat.MP3)
                    .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                    .setAverageBitrate(128)
                    .build());
            return streams;
        }
        if (master == null) {
            return streams;
        }
        for (final HlsPlaylist.Rendition r : master.renditions) {
            if (!"AUDIO".equals(r.type)) {
                continue;
            }
            final String language = r.language == null ? "en" : r.language;
            streams.add(new AudioStream.Builder()
                    .setId("hls-audio-" + language)
                    .setContent(r.url, true)
                    .setMediaFormat(MediaFormat.M4A)
                    .setDeliveryMethod(DeliveryMethod.HLS)
                    .setAverageBitrate(AudioStream.UNKNOWN_BITRATE)
                    .setCodec("mp4a")
                    .build());
        }
        return streams;
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        return hasSeparateAudio() ? Collections.emptyList() : buildVideoStreams(false);
    }

    @Override
    public List<VideoStream> getVideoOnlyStreams() {
        return hasSeparateAudio() ? buildVideoStreams(true) : Collections.emptyList();
    }

    @Nonnull
    private List<VideoStream> buildVideoStreams(final boolean videoOnly) {
        final List<VideoStream> streams = new ArrayList<>();
        if (master == null) {
            return streams;
        }
        final List<HlsPlaylist.Variant> variants = new ArrayList<>(master.variants);
        Collections.sort(variants, new Comparator<HlsPlaylist.Variant>() {
            @Override
            public int compare(final HlsPlaylist.Variant a, final HlsPlaylist.Variant b) {
                if (a.height != b.height) {
                    return Integer.compare(b.height, a.height);
                }
                return Long.compare(b.bandwidth, a.bandwidth);
            }
        });
        final List<String> seen = new ArrayList<>();
        for (final HlsPlaylist.Variant v : variants) {
            final String resolution = resolutionOf(v);
            final String codec = videoCodecOf(v.codecs);
            final String key = resolution + "|" + codec;
            if (seen.contains(key)) {
                continue; // same quality from another rendition group
            }
            seen.add(key);
            final VideoStream.Builder builder = new VideoStream.Builder()
                    .setId("hls-" + resolution)
                    .setContent(v.url, true)
                    .setIsVideoOnly(videoOnly)
                    .setResolution(resolution)
                    .setMediaFormat(MediaFormat.MPEG_4)
                    .setDeliveryMethod(DeliveryMethod.HLS);
            if (codec != null) {
                builder.setCodec(codec);
            }
            if (v.bandwidth > 0) {
                builder.setBitrate((int) Math.min(Integer.MAX_VALUE, v.bandwidth));
            }
            if (v.width > 0 && v.height > 0) {
                builder.setWidth(v.width).setHeight(v.height);
            }
            if (v.frameRate > 0) {
                builder.setFps((int) Math.round(v.frameRate));
            }
            streams.add(builder.build());
        }
        return streams;
    }

    @Nonnull
    private static String resolutionOf(@Nonnull final HlsPlaylist.Variant v) {
        if (v.height <= 0) {
            return v.bandwidth > 0 ? (v.bandwidth / 1000) + "kbps" : "";
        }
        final long fps = Math.round(v.frameRate);
        return v.height + "p" + (fps > 30 ? String.valueOf(fps) : "");
    }

    @Nullable
    private static String videoCodecOf(@Nullable final String codecs) {
        if (codecs == null) {
            return null;
        }
        for (final String codec : codecs.split(",")) {
            final String c = codec.trim().toLowerCase(Locale.ROOT);
            if (c.startsWith("avc") || c.startsWith("hvc") || c.startsWith("hev")
                    || c.startsWith("av01") || c.startsWith("vp")) {
                return codec.trim();
            }
        }
        return null;
    }

    @Nonnull
    @Override
    public List<SubtitlesStream> getSubtitlesDefault() {
        if (subtitles != null) {
            return subtitles;
        }
        final List<SubtitlesStream> result = new ArrayList<>();
        if (master != null) {
            for (final HlsPlaylist.Rendition r : master.renditions) {
                if (!"SUBTITLES".equals(r.type)) {
                    continue;
                }
                try {
                    // The subtitle playlist holds a single WebVTT file covering the whole video
                    final List<String> segments =
                            HlsPlaylist.segmentUrls(NebulaApi.getText(r.url), r.url);
                    if (segments.size() != 1) {
                        continue;
                    }
                    result.add(new SubtitlesStream.Builder()
                            .setContent(segments.get(0), true)
                            .setMediaFormat(MediaFormat.VTT)
                            .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                            .setLanguageCode(r.language == null ? "en" : r.language)
                            .setAutoGenerated(r.url.contains("/aai/"))
                            .build());
                } catch (final Exception ignored) {
                    // subtitles are optional
                }
            }
        }
        subtitles = result;
        return result;
    }

    @Nonnull
    @Override
    public List<SubtitlesStream> getSubtitles(final MediaFormat format) {
        final List<SubtitlesStream> result = new ArrayList<>();
        for (final SubtitlesStream s : getSubtitlesDefault()) {
            if (s.getFormat() == format) {
                result.add(s);
            }
        }
        return result;
    }

    @Nonnull
    @Override
    public String getId() throws ParsingException {
        return getLinkHandler().getId();
    }
}
