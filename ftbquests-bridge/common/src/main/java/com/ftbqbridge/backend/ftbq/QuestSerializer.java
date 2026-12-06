package com.ftbqbridge.backend.ftbq;

import com.ftbqbridge.backend.ApiException;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import net.minecraft.core.HolderLookup;
import de.marhali.json5.Json5Object;
import dev.ftb.mods.ftblibrary.json5.Json5Ops;
import de.marhali.json5.Json5Element;

/**
 * Serializes FTB Quests objects to Gson for HTTP transport.
 *
 * <p>Serialization spike (resolved against ftb-quests 2101.1.27): an object's data is written via
 * {@code QuestObjectBase.writeData(Json5Object, HolderLookup.Provider)} — it is NBT-based, NOT the
 * Json5Object the plan speculated. We bridge NBT to Gson with a DataFixerUpper {@link Dynamic}
 * conversion ({@link NbtOps} -> {@link JsonOps}); this same bridge is reused on the write side.
 */
public final class QuestSerializer {
    private QuestSerializer() {}

    public static String hex(long id) { return String.format("%016X", id); }
    public static long parseHex(String s) {
        String t = s == null ? "" : (s.startsWith("#") ? s.substring(1) : s);
        try {
            return Long.parseUnsignedLong(t, 16);
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("invalid id: " + s); // -> 400, not a generic 500
        }
    }

    /** NBT -> Gson via DFU Dynamic conversion. */
    public static JsonElement nbtToJson(Json5Element tag) {
        return new Dynamic<>(Json5Ops.INSTANCE, tag).convert(JsonOps.INSTANCE).getValue();
    }

    /** Gson object -> NBT Json5Object via DFU Dynamic conversion (the write-side mirror of nbtToJson). */
    public static Json5Object jsonToNbt(JsonObject json) {
        Json5Element t = new Dynamic<>(JsonOps.INSTANCE, (JsonElement) json).convert(Json5Ops.INSTANCE).getValue();
        if (t instanceof Json5Object c) return c;
        throw ApiException.badRequest("expected a JSON object");
    }

    public static JsonObject objectSummary(QuestObjectBase o) {
        JsonObject j = new JsonObject();
        j.addProperty("id", hex(o.id));
        j.addProperty("type", o.getObjectType().name());
        j.addProperty("title", o.getRawTitle());
        return j;
    }

    /** Full object including its writeData NBT, converted to JSON for transport. */
    public static JsonObject objectFull(QuestObjectBase o, HolderLookup.Provider provider) {
        JsonObject j = objectSummary(o);
        Json5Object tag = new Json5Object();
        o.writeData(tag, provider);
        j.add("data", nbtToJson(tag));
        return j;
    }
}
