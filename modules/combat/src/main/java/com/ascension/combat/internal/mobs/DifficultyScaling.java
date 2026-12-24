package com.ascension.combat.internal.mobs;

import com.ascension.combat.AscensionCombat;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;

/**
 * How much tougher or softer the world's difficulty makes a mob (docs/progression/balance.md
 * section 2), from data: {@code data/ascension_combat/mob_difficulty/<easy|normal|hard>.json}.
 *
 * <pre>
 * { "tiers": { "boss": { "health_percent": 75, "attack_damage_percent": 25 } },
 *   "types": { "minecraft:wither": { "health_total": 4225, "player_health_percent_a_hit": 22, "most_health_percent_a_hit": 60 } },
 *   "worlds": { "minecraft:the_end": { "damage_dealt_percent": 170 } } }
 * </pre>
 *
 * <p>Two levers for damage, never both on one mob: {@code attack_damage_percent} raises the attribute, so fists alone; {@code damage_dealt_percent} is put on
 * every hit, whatever it is made with ({@link MobBlows}). {@code player_health_percent_a_hit} adds a share of the struck player's own health to it, for a boss that
 * met both early and late: plain damage alone is either deadly early or nothing late. {@code worlds} is a second share for every hostile mob that is no boss, by where it fights; a type
 * with {@code "same_in_every_world": true} is left out of it.
 *
 * <p>A mob is scaled by its entry in {@code types}, else by its tier ({@code
 * #ascension_combat:tier/<name>}), else not at all. Percentages are of the mob's own base value, so
 * a 50 HP mob at +30% has 65. Files with the same name from other packs stack, one entry at a time,
 * the later pack winning. {@link MobStats} reads the result; this class only holds it, swapped whole
 * on each reload, with nothing from a world in it (ADR-0007).
 */
public final class DifficultyScaling extends SimpleJsonResourceReloadListener {

    public static final DifficultyScaling INSTANCE = new DifficultyScaling();
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Scale NONE = new Scale(0.0, 0.0, Double.NaN, 0.0, 0.0, Double.NaN, false);

    /**
     * What a difficulty does to a mob: percent changes to its own base health and attack damage, and
     * optionally a total health that replaces the mob's own ({@code health_total}, for bosses whose
     * health is written down as a number; NaN when absent, and then the percent applies). The last four are {@link MobBlows}'s: the share on every hit,
     * the part of the struck player's own maximum health that comes on top, the most of a player's health one hit may take (NaN: no limit), and whether the world's share passes it by.
     */
    public record Scale(double healthPercent, double attackDamagePercent, double healthTotal, double damageDealtPercent, double playerHealthPercentAHit, double mostHealthPercentAHit,
            boolean sameInEveryWorld) {
        public boolean hasHealthTotal() {
            return !Double.isNaN(healthTotal);
        }
    }

    private record Table(Map<String, Scale> tiers, Map<ResourceLocation, Scale> types, Map<ResourceLocation, Double> worlds) {
    }

    private volatile Map<Difficulty, Table> tables = Map.of();

    private DifficultyScaling() {
        super(new Gson(), "mob_difficulty");
    }

    /** What {@code type} gets at {@code difficulty}: its own entry, else its tier's, else nothing. */
    public Scale scaleFor(EntityType<?> type, Difficulty difficulty) {
        Table table = tables.get(difficulty);
        if (table == null) {
            return NONE;
        }
        Scale own = table.types().get(BuiltInRegistries.ENTITY_TYPE.getKey(type));
        if (own != null) {
            return own;
        }
        for (Map.Entry<String, Scale> tier : table.tiers().entrySet()) {
            TagKey<EntityType<?>> tag = TagKey.create(Registries.ENTITY_TYPE,
                    ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "tier/" + tier.getKey()));
            if (type.is(tag)) {
                return tier.getValue();
            }
        }
        return NONE;
    }

    /** The share {@code world} puts on the hits of its ordinary hostile mobs, in percent. */
    public double worldDamagePercent(ResourceKey<Level> world, Difficulty difficulty) {
        Table table = tables.get(difficulty);
        return table == null ? 0.0 : table.worlds().getOrDefault(world.location(), 0.0);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
        Map<Difficulty, Table> loaded = new HashMap<>();
        files.forEach((id, json) -> {
            Difficulty difficulty = difficultyNamed(id.getPath());
            if (difficulty == null) {
                LOGGER.error("[{}] mob_difficulty/{}: not a difficulty (peaceful, easy, normal, hard)",
                        AscensionCombat.MOD_ID, id.getPath());
                return;
            }
            try {
                Table table = loaded.computeIfAbsent(difficulty, d -> new Table(new HashMap<>(), new HashMap<>(), new HashMap<>()));
                JsonObject root = json.getAsJsonObject();
                if (root.has("tiers")) {
                    GsonHelper.getAsJsonObject(root, "tiers").entrySet()
                            .forEach(e -> table.tiers().put(e.getKey(), scale(e.getValue().getAsJsonObject())));
                }
                if (root.has("types")) {
                    GsonHelper.getAsJsonObject(root, "types").entrySet().forEach(e ->
                            table.types().put(ResourceLocation.parse(e.getKey()), scale(e.getValue().getAsJsonObject())));
                }
                if (root.has("worlds")) {
                    GsonHelper.getAsJsonObject(root, "worlds").entrySet().forEach(e -> table.worlds().put(ResourceLocation.parse(e.getKey()),
                            GsonHelper.getAsDouble(e.getValue().getAsJsonObject(), "damage_dealt_percent", 0.0)));
                }
            } catch (RuntimeException e) {
                LOGGER.error("[{}] bad mob_difficulty {}: {}", AscensionCombat.MOD_ID, id, e.getMessage());
            }
        });
        tables = Map.copyOf(loaded);
    }

    private static Scale scale(JsonObject object) {
        return new Scale(GsonHelper.getAsDouble(object, "health_percent", 0.0),
                GsonHelper.getAsDouble(object, "attack_damage_percent", 0.0),
                GsonHelper.getAsDouble(object, "health_total", Double.NaN),
                GsonHelper.getAsDouble(object, "damage_dealt_percent", 0.0),
                GsonHelper.getAsDouble(object, "player_health_percent_a_hit", 0.0),
                GsonHelper.getAsDouble(object, "most_health_percent_a_hit", Double.NaN),
                GsonHelper.getAsBoolean(object, "same_in_every_world", false));
    }

    private static Difficulty difficultyNamed(String name) {
        try {
            return Difficulty.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
