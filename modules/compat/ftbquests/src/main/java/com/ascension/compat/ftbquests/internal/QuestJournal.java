package com.ascension.compat.ftbquests.internal;

import com.ascension.core.api.journal.Journal;
import dev.architectury.event.Event;
import dev.architectury.event.EventActor;
import dev.architectury.event.EventResult;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tells the server's journal when a quest is done (ADR-0045).
 *
 * <p>Only loaded when {@code ascension_core} is there. This jar compiles against nothing of Quests' (see its build script), so the
 * event is found by name and read by name: if Quests moves it, the log says so once and quests are missing from the journal,
 * which is all that depends on it.
 */
public final class QuestJournal {

    private static final Logger LOGGER = LoggerFactory.getLogger(QuestJournal.class);
    private static final String EVENT = "dev.ftb.mods.ftbquests.events.ObjectCompletedEvent";

    private QuestJournal() {
    }

    public static void register() {
        try {
            Class<?> completed = Class.forName(EVENT);
            Method object = completed.getMethod("getObject");
            Method members = completed.getMethod("getOnlineMembers");
            Method id = Class.forName("dev.ftb.mods.ftbquests.quest.QuestObjectBase").getMethod("getCodeString");
            Method title = Class.forName("dev.ftb.mods.ftbquests.quest.QuestObjectBase").getMethod("getRawTitle");
            @SuppressWarnings("unchecked")
            Event<EventActor<Object>> quest = (Event<EventActor<Object>>) completed.getField("QUEST").get(null);
            quest.register(event -> {
                if (Journal.isOpen()) {
                    try {
                        Object done = object.invoke(event);
                        List<String> who = ((List<?>) members.invoke(event)).stream()
                                .filter(ServerPlayer.class::isInstance).map(each -> ((ServerPlayer) each).getScoreboardName()).toList();
                        Journal.entry(Journal.Mark.GOOD, "quest_done").put("quest", id.invoke(done)).put("title", title.invoke(done)).put("team", who).write();
                    } catch (ReflectiveOperationException | RuntimeException unread) {
                        LOGGER.debug("A finished quest could not be read for the journal", unread);
                    }
                }
                return EventResult.pass();
            });
        } catch (ReflectiveOperationException | LinkageError moved) {
            LOGGER.warn("FTB Quests' completion event is not where it was ({}); the server's journal will not list quests", moved.toString());
        }
    }
}
