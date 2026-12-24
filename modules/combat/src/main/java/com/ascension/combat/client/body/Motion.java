package com.ascension.combat.client.body;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * One move of the body, read from {@code assets/<namespace>/body_motion/<name>.json}: moments in ticks, and at each the numbers that change
 * ({@link Stance.Channel}). What a moment does not name goes on from the last one that did to the next one that does.
 *
 * <p>{@code ease} says how the numbers arrive at a moment: {@code in} (slow, then fast: a blow), {@code out} (fast, then slow: a stop), {@code both}
 * (the usual one), {@code even}, {@code still} (not at all until then).
 */
public final class Motion {

    private enum Ease {
        BOTH, IN, OUT, EVEN, STILL;

        float of(float t) {
            return switch (this) {
                case BOTH -> t * t * (3.0f - 2.0f * t);
                case IN -> t * t * t;
                case OUT -> 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
                case EVEN -> t;
                case STILL -> t < 1.0f ? 0.0f : 1.0f;
            };
        }
    }

    private record Key(float at, Ease ease, float[] value) {
    }

    /** By {@link Stance.Channel}, each in order of time; none for a channel no moment names. */
    private final List<List<Key>> tracks = new ArrayList<>();
    private final float length;
    private final float in;
    private final float out;

    private Motion(float length, float in, float out) {
        this.length = length;
        this.in = in;
        this.out = out;
        for (int i = 0; i < Stance.Channel.values().length; i++) {
            tracks.add(new ArrayList<>());
        }
    }

    public static Motion read(JsonObject file) {
        Motion motion = new Motion(file.get("length").getAsFloat(), file.get("in").getAsFloat(), file.get("out").getAsFloat());
        float last = -1.0f;
        for (JsonElement element : file.getAsJsonArray("moments")) {
            JsonObject moment = element.getAsJsonObject();
            float at = moment.get("at").getAsFloat();
            if (at <= last) {
                throw new JsonParseException("moment " + at + " does not come after " + last);
            }
            last = at;
            Ease ease = moment.has("ease") ? Ease.valueOf(moment.get("ease").getAsString().toUpperCase(java.util.Locale.ROOT)) : Ease.BOTH;
            for (Map.Entry<String, JsonElement> entry : moment.entrySet()) {
                if (!entry.getKey().equals("at") && !entry.getKey().equals("ease") && !entry.getKey().equals("why")) {
                    motion.key(entry.getKey(), at, ease, entry.getValue());
                }
            }
        }
        return motion;
    }

    private void key(String name, float at, Ease ease, JsonElement numbers) {
        for (Stance.Channel channel : Stance.Channel.values()) {
            if (channel.id.equals(name)) {
                float[] value = new float[channel.size];
                if (channel.size == 1) {
                    value[0] = numbers.getAsFloat();
                } else {
                    JsonArray array = numbers.getAsJsonArray();
                    if (array.size() != channel.size) {
                        throw new JsonParseException(name + " has " + channel.size + " numbers, not " + array.size());
                    }
                    for (int i = 0; i < value.length; i++) {
                        value[i] = array.get(i).getAsFloat();
                    }
                }
                tracks.get(channel.ordinal()).add(new Key(at, ease, value));
                return;
            }
        }
        throw new JsonParseException("no such part of a body: " + name);
    }

    public float length() {
        return length;
    }

    /** How much of the body is this motion's at this moment, 0 to 1: it comes in and goes out over a few ticks. */
    float weight(float time) {
        if (time < 0.0f || time >= length) {
            return 0.0f;
        }
        return Ease.BOTH.of(Math.min(1.0f, Math.min(in <= 0.0f ? 1.0f : time / in, out <= 0.0f ? 1.0f : (length - time) / out)));
    }

    Stance at(float time) {
        Stance stance = new Stance();
        for (Stance.Channel channel : Stance.Channel.values()) {
            List<Key> track = tracks.get(channel.ordinal());
            Key before = null;
            Key after = null;
            for (Key key : track) {
                if (key.at <= time) {
                    before = key;
                } else {
                    after = key;
                    break;
                }
            }
            for (int i = 0; i < channel.size; i++) {
                float value;
                if (before == null) {
                    value = after == null ? channel.usual[i] : after.value[i];
                } else if (after == null) {
                    value = before.value[i];
                } else {
                    value = before.value[i] + (after.value[i] - before.value[i]) * after.ease.of((time - before.at) / (after.at - before.at));
                }
                stance.value[channel.at + i] = value;
            }
        }
        return stance;
    }
}
