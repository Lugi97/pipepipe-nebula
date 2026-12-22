package pipepipe.nebula.linkhandler;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import pipepipe.nebula.NebulaApi;

/**
 * Videos ({@code /videos/<slug>}), channel or podcast episodes ({@code /<channel>/<slug>}) and
 * class lessons ({@code /<class>/<n>}). The id is the path, which is also what the content API
 * expects at {@code /content/<path>/}.
 */
public final class NebulaStreamLinkHandlerFactory extends LinkHandlerFactory {

    private static final NebulaStreamLinkHandlerFactory INSTANCE =
            new NebulaStreamLinkHandlerFactory();

    public static NebulaStreamLinkHandlerFactory getInstance() {
        return INSTANCE;
    }

    @Override
    public String getId(final String url) throws ParsingException {
        final NebulaUrl parsed = NebulaUrl.parse(url);
        if (parsed == null || parsed.segments.size() != 2) {
            throw new ParsingException("Not a Nebula video url: " + url);
        }
        return parsed.segments.get(0) + "/" + parsed.segments.get(1);
    }

    @Override
    public String getUrl(final String id) {
        return NebulaApi.BASE_URL + "/" + id;
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        final NebulaUrl parsed = NebulaUrl.parse(url);
        if (parsed == null || parsed.segments.size() != 2 || parsed.isClassUrl()) {
            return false;
        }
        return "videos".equalsIgnoreCase(parsed.segments.get(0)) || !parsed.isReservedRoot();
    }
}
