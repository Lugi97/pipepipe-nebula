package pipepipe.nebula;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ListExtractor.InfoItemsPage;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.StreamingService.LinkType;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.channel.ChannelTabExtractor;
import org.schabi.newpipe.extractor.exceptions.NeedLoginException;
import org.schabi.newpipe.extractor.kiosk.KioskExtractor;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.playlist.PlaylistExtractor;
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem;
import org.schabi.newpipe.extractor.plugin.PluginPreferences;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.search.filter.Filter;
import org.schabi.newpipe.extractor.search.filter.FilterItem;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.stream.SubtitlesStream;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** End-to-end checks against nebula.tv. Run with {@code ./gradlew test -Plive}. */
class NebulaLiveTest {

    private static NebulaService service;

    @BeforeAll
    static void setUp() {
        NewPipe.init(new TestDownloader());
        service = new NebulaService(100, new MapPreferences());
        final String cookie = System.getProperty("nebulaCookie", "");
        if (!cookie.isEmpty()) {
            service.setTokens(cookie);
        }
    }

    @Test
    void urlsAreClassified() throws Exception {
        assertEquals(LinkType.STREAM,
                service.getLinkTypeByUrl("https://nebula.tv/videos/some-video-slug/"));
        assertEquals(LinkType.STREAM,
                service.getLinkTypeByUrl("https://nebula.tv/500opentabs/history-of-the-saxophone"));
        assertEquals(LinkType.CHANNEL, service.getLinkTypeByUrl("https://nebula.tv/captainmidnight"));
        assertEquals(LinkType.PLAYLIST, service.getLinkTypeByUrl(
                "https://content.api.nebula.app/video_playlists/"
                        + "video_playlist:01588cae-2c50-4c72-b4f9-471d3d1274e3/video_episodes/"));
        assertEquals(LinkType.PLAYLIST,
                service.getLinkTypeByUrl("https://nebula.tv/library/watch-later"));
        assertEquals(LinkType.PLAYLIST, service.getLinkTypeByUrl(
                "https://nebula.tv/how-to-make-a-real-time-history-video/1?tab=lessons"));
        assertEquals(LinkType.NONE, service.getLinkTypeByUrl("https://nebula.tv/videos"));
        assertEquals(LinkType.NONE, service.getLinkTypeByUrl("https://example.com/videos/x"));
        assertEquals("videos/some-video-slug", service.getStreamLHFactory()
                .fromUrl("https://www.nebula.tv/videos/some-video-slug/?t=10").getId());
    }

    @Test
    void latestVideosKiosk() throws Exception {
        final KioskExtractor<?> kiosk = service.getKioskList().getDefaultKioskExtractor();
        kiosk.fetchPage();
        final InfoItemsPage<?> page = kiosk.getInitialPage();
        assertNoErrors(page);
        assertFalse(page.getItems().isEmpty());
        final StreamInfoItem first = (StreamInfoItem) page.getItems().get(0);
        System.out.println("Latest: " + first.getName() + " | " + first.getUrl() + " | "
                + first.getUploaderName() + " | " + first.getDuration() + "s");
        assertTrue(first.getUrl().startsWith("https://nebula.tv/"));
        assertNotNull(first.getUploadDate());
        assertTrue(page.hasNextPage());
        assertFalse(kiosk.getPage(page.getNextPage()).getItems().isEmpty());

        // Without a login, subscriber videos are marked paid and free samples are not
        if (!service.hasTokens()) {
            int paid = 0;
            for (final Object o : page.getItems()) {
                if (((StreamInfoItem) o).requiresMembership()) {
                    paid++;
                }
            }
            System.out.println("Paid: " + paid + " of " + page.getItems().size());
            assertTrue(paid > 0 && paid < page.getItems().size());
        }
    }

    @Test
    void exploreCategoryKiosks() throws Exception {
        final MapPreferences prefs = new MapPreferences();
        prefs.putStringSet(NebulaService.SETTING_EXPLORE_CATEGORIES,
                new HashSet<>(java.util.Arrays.asList("film-and-tv", "engineering")));
        final NebulaService withCategories = new NebulaService(101, prefs);
        // ordered as on nebula.tv, after the built-in kiosks
        assertEquals(java.util.Arrays.asList("Recently added", "Podcasts", "Engineering",
                "Film & TV"), new java.util.ArrayList<>(
                withCategories.getKioskList().getAvailableKiosks()));
        final KioskExtractor<?> kiosk =
                withCategories.getKioskList().getExtractorById("Film & TV", null);
        kiosk.fetchPage();
        assertEquals("https://nebula.tv/explore/film-and-tv", kiosk.getUrl());
        final InfoItemsPage<?> page = kiosk.getInitialPage();
        assertNoErrors(page);
        assertFalse(page.getItems().isEmpty());
        assertTrue(page.hasNextPage());
    }

    @Test
    void podcastKiosk() throws Exception {
        final KioskExtractor<?> kiosk = service.getKioskList()
                .getExtractorById("Podcasts", null);
        kiosk.fetchPage();
        final InfoItemsPage<?> page = kiosk.getInitialPage();
        assertNoErrors(page);
        final StreamInfoItem first = (StreamInfoItem) page.getItems().get(0);
        assertEquals(StreamType.AUDIO_STREAM, first.getStreamType());
    }

    @Test
    void searchAllAndPaginate() throws Exception {
        final SearchExtractor search = service.getSearchExtractor("history");
        search.fetchPage();
        final InfoItemsPage<InfoItem> page = search.getInitialPage();
        assertNoErrors(page);
        final Set<InfoItem.InfoType> types = new HashSet<>();
        for (final InfoItem item : page.getItems()) {
            types.add(item.getInfoType());
        }
        System.out.println("Search 'history': " + page.getItems().size() + " items, " + types);
        assertTrue(types.contains(InfoItem.InfoType.STREAM));
        assertTrue(types.contains(InfoItem.InfoType.CHANNEL));
        assertTrue(page.hasNextPage());
        assertFalse(search.getPage(page.getNextPage()).getItems().isEmpty());
    }

    @Test
    void searchPlaylistsAndOpenThem() throws Exception {
        final SearchExtractor search = service.getSearchExtractor("history",
                Collections.singletonList(new FilterItem(Filter.ITEM_IDENTIFIER_UNKNOWN,
                        "Playlists")), null);
        search.fetchPage();
        final InfoItemsPage<InfoItem> page = search.getInitialPage();
        assertNoErrors(page);
        boolean openedClass = false;
        boolean openedSeries = false;
        for (final InfoItem item : page.getItems()) {
            final PlaylistInfoItem playlist = (PlaylistInfoItem) item;
            final boolean isClass = playlist.getUrl().contains("tab=lessons");
            if ((isClass && openedClass) || (!isClass && openedSeries)) {
                continue;
            }
            final PlaylistExtractor extractor = service.getPlaylistExtractor(playlist.getUrl());
            extractor.fetchPage();
            final InfoItemsPage<StreamInfoItem> items = extractor.getInitialPage();
            assertNoErrors(items);
            System.out.println((isClass ? "Class: " : "Series: ") + extractor.getName() + " by "
                    + extractor.getUploaderName() + ", " + items.getItems().size() + " items, "
                    + playlist.getUrl());
            assertFalse(items.getItems().isEmpty());
            if (isClass) {
                openedClass = true;
            } else {
                openedSeries = true;
            }
        }
        assertTrue(openedClass && openedSeries, "expected both a class and a series");
    }

    @Test
    void videoChannelWithPlaylistTab() throws Exception {
        final ChannelExtractor channel =
                service.getChannelExtractor("https://nebula.tv/captainmidnight");
        channel.fetchPage();
        assertEquals("Captain Midnight", channel.getName());
        assertNotNull(channel.getAvatarUrl());
        assertNotNull(channel.getBannerUrl());
        final InfoItemsPage<StreamInfoItem> videos = channel.getInitialPage();
        assertNoErrors(videos);
        assertFalse(videos.getItems().isEmpty());
        assertTrue(videos.hasNextPage());

        assertFalse(channel.getTabs().isEmpty());
        final ListLinkHandler tab = channel.getTabs().get(0);
        final ChannelTabExtractor tabExtractor = service.getChannelTabExtractor(
                service.getChannelTabLHFactory().fromUrl(tab.getUrl()));
        tabExtractor.fetchPage();
        final InfoItemsPage<InfoItem> playlists = tabExtractor.getInitialPage();
        assertNoErrors(playlists);
        assertFalse(playlists.getItems().isEmpty());
        final InfoItem firstPlaylist = playlists.getItems().get(0);
        System.out.println("Channel playlist: " + firstPlaylist.getName() + " "
                + firstPlaylist.getUrl());

        final PlaylistExtractor playlist = service.getPlaylistExtractor(firstPlaylist.getUrl());
        playlist.fetchPage();
        assertFalse(playlist.getInitialPage().getItems().isEmpty());
        assertEquals("Captain Midnight", playlist.getUploaderName());
    }

    @Test
    void podcastChannelAndEpisode() throws Exception {
        final ChannelExtractor channel =
                service.getChannelExtractor("https://nebula.tv/500opentabs");
        channel.fetchPage();
        final InfoItemsPage<StreamInfoItem> episodes = channel.getInitialPage();
        assertNoErrors(episodes);
        final StreamInfoItem first = episodes.getItems().get(0);
        assertEquals(StreamType.AUDIO_STREAM, first.getStreamType());

        final StreamExtractor stream = service.getStreamExtractor(first.getUrl());
        stream.fetchPage();
        assertEquals(StreamType.AUDIO_STREAM, stream.getStreamType());
        final AudioStream audio = stream.getAudioStreams().get(0);
        System.out.println("Podcast: " + stream.getName() + " -> " + audio.getContent());
        assertTrue(audio.getContent().startsWith("http"));
        assertTrue(stream.getVideoOnlyStreams().isEmpty());
    }

    /** Free sample videos play with the anonymous token. */
    @Test
    void playFreeSampleVideo() throws Exception {
        final StreamExtractor stream = service.getStreamExtractor(findFreeSampleUrl());
        stream.fetchPage();
        System.out.println("Video: " + stream.getName() + " by " + stream.getUploaderName()
                + ", " + stream.getLength() + "s, uploaded " + stream.getTextualUploadDate());
        assertFalse(stream.getUploaderUrl().isEmpty());
        assertFalse(stream.getThumbnailUrl().isEmpty());
        assertTrue(stream.getVideoStreams().isEmpty());
        assertFalse(stream.getVideoOnlyStreams().isEmpty());
        for (final VideoStream v : stream.getVideoOnlyStreams()) {
            System.out.println("  video " + v.getResolution() + " " + v.getCodec() + " "
                    + v.getContent());
        }
        final AudioStream audio = stream.getAudioStreams().get(0);
        System.out.println("  audio " + audio.getContent());

        // the media playlists must be reachable as given
        final String videoPlaylist =
                NebulaApi.getText(stream.getVideoOnlyStreams().get(0).getContent());
        assertTrue(videoPlaylist.startsWith("#EXTM3U"));
        assertTrue(NebulaApi.getText(audio.getContent()).startsWith("#EXTM3U"));

        for (final SubtitlesStream s : stream.getSubtitlesDefault()) {
            System.out.println("  subtitles " + s.getLanguageTag() + " " + s.getContent());
            assertTrue(NebulaApi.getText(s.getContent()).startsWith("WEBVTT"));
        }
        assertNotNull(stream.getRelatedItems());
        assertFalse(stream.getRelatedItems().getItems().isEmpty());
    }

    /** Without a login, subscriber videos must ask for one instead of failing. */
    @Test
    void subscriberVideoNeedsLogin() throws Exception {
        if (service.hasTokens()) {
            return;
        }
        final StreamExtractor stream = service.getStreamExtractor(findVideoUrl(false));
        try {
            stream.fetchPage();
            throw new AssertionError("expected NeedLoginException");
        } catch (final NeedLoginException expected) {
            System.out.println("Subscriber video without login: " + expected.getMessage());
        }
    }

    @Nonnull
    private static String findFreeSampleUrl() throws Exception {
        return findVideoUrl(true);
    }

    @Nonnull
    private static String findVideoUrl(final boolean freeSample) throws Exception {
        final com.grack.nanojson.JsonObject response = new NebulaApi(service).getJson(
                NebulaApi.CONTENT_API + "/video_episodes/?ordering=-published_at&page_size=50",
                false);
        for (final Object o : response.getArray("results")) {
            final com.grack.nanojson.JsonObject item = (com.grack.nanojson.JsonObject) o;
            if (item.getArray("attributes").contains("free_sample_eligible") == freeSample) {
                return NebulaJson.webUrl(item);
            }
        }
        throw new AssertionError("no matching video in the latest videos");
    }

    private static void assertNoErrors(final InfoItemsPage<?> page) {
        if (!page.getErrors().isEmpty()) {
            final Throwable error = page.getErrors().get(0);
            throw new AssertionError("Item extraction failed: " + error, error);
        }
    }

    private static final class MapPreferences implements PluginPreferences {
        private final Map<String, Object> values = new HashMap<>();

        @Nullable
        @Override
        public String getString(@Nonnull final String key) {
            return (String) values.get(key);
        }

        @Override
        public boolean getBoolean(@Nonnull final String key) {
            return Boolean.TRUE.equals(values.get(key));
        }

        @SuppressWarnings("unchecked")
        @Nonnull
        @Override
        public Set<String> getStringSet(@Nonnull final String key) {
            final Object v = values.get(key);
            return v == null ? Collections.emptySet() : (Set<String>) v;
        }

        @Override
        public void putString(@Nonnull final String key, @Nullable final String value) {
            values.put(key, value);
        }

        @Override
        public void putBoolean(@Nonnull final String key, final boolean value) {
            values.put(key, value);
        }

        @Override
        public void putStringSet(@Nonnull final String key, @Nonnull final Set<String> value) {
            values.put(key, value);
        }

        @Override
        public void addChangeListener(@Nonnull final ChangeListener listener) {
        }
    }
}
