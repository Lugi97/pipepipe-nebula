package pipepipe.nebula;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.annotation.Nullable;

/**
 * The Explore categories of nebula.tv (content.api.nebula.app/categories/), slug to title.
 * Must match the values of the {@code explore_categories} setting in plugin.json.
 */
public final class NebulaCategories {

    private static final Map<String, String> CATEGORIES = new LinkedHashMap<>();

    static {
        put("animation", "Animation");
        put("arts", "Arts");
        put("coding", "Coding");
        put("comedy", "Comedy");
        put("creatortools", "Creator Tools");
        put("culture", "Culture");
        put("design", "Design");
        put("engineering", "Engineering");
        put("entertainment", "Entertainment");
        put("fashion", "Fashion");
        put("fiction", "Fiction");
        put("film-and-tv", "Film & TV");
        put("food", "Food");
        put("gaming", "Gaming");
        put("health", "Health");
        put("history", "History");
        put("makingthings", "Making Things");
        put("money", "Money");
        put("music", "Music");
        put("nebula-talks", "Nebula Talks");
        put("news", "News");
        put("originals", "Originals");
        put("production", "Production");
        put("productivity", "Productivity");
        put("science", "Science");
        put("sports", "Sports");
        put("storytelling", "Storytelling");
        put("technology", "Tech");
        put("travel", "Travel");
        put("truecrime", "True Crime");
        put("urbanism", "Urbanism");
    }

    private NebulaCategories() {
    }

    private static void put(final String slug, final String title) {
        CATEGORIES.put(slug, title);
    }

    /** @return slug to title, in the order nebula.tv lists them */
    public static Map<String, String> all() {
        return Collections.unmodifiableMap(CATEGORIES);
    }

    @Nullable
    public static String titleOf(final String slug) {
        return CATEGORIES.get(slug);
    }

    @Nullable
    public static String slugOf(final String title) {
        for (final Map.Entry<String, String> e : CATEGORIES.entrySet()) {
            if (e.getValue().equals(title)) {
                return e.getKey();
            }
        }
        return null;
    }
}
