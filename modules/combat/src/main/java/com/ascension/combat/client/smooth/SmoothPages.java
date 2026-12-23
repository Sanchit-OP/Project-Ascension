package com.ascension.combat.client.smooth;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Whether a page is drawn in the smooth style or as it was before. The old drawing stays in the game as the fallback: when
 * the smooth one fails for any reason, the page goes on in the old style until the game is restarted. To compare the two,
 * start the game with {@code -Dascension.oldPages=runes,skills,library,sheet} (or {@code all}).
 */
public final class SmoothPages {

    public enum Page { RUNES, SKILLS, LIBRARY, SHEET }

    /** Everything the pages of a player's own build are drawn from. */
    public static final SmoothSheet SHEET = new SmoothSheet("pages");
    /** The same for the Enchantment Library. */
    public static final SmoothSheet LIBRARY = new SmoothSheet("library");

    private static final Logger LOG = LoggerFactory.getLogger(SmoothPages.class);
    private static final Set<Page> OLD = EnumSet.noneOf(Page.class);

    static {
        String asked = System.getProperty("ascension.oldPages", "");
        for (Page page : Page.values()) {
            if (asked.equals("all") || Arrays.asList(asked.toUpperCase(Locale.ROOT).split(",")).contains(page.name())) {
                OLD.add(page);
            }
        }
    }

    private SmoothPages() {
    }

    public static void register(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener(SmoothBatch::registerShader);
        gameBus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            SHEET.release();
            LIBRARY.release();
        });
        gameBus.addListener((ClientTickEvent.Post event) -> {
            SHEET.releaseIfIdle();
            LIBRARY.releaseIfIdle();
        });
    }

    public static boolean smooth(Page page) {
        return !OLD.contains(page);
    }

    /** For the development checks: the old drawing or the new. */
    public static void choose(Page page, boolean smooth) {
        if (smooth) {
            OLD.remove(page);
        } else {
            OLD.add(page);
        }
    }

    public static void failed(Page page, RuntimeException why) {
        OLD.add(page);
        LOG.error("The smooth {} page failed; the old one is used until the game is restarted.", page, why);
    }
}
