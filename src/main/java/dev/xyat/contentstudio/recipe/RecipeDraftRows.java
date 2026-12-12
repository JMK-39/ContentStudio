package dev.xyat.contentstudio.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Maintains one config row per editor draft and preserves extension fields and unrelated recipes. */
final class RecipeDraftRows {
    private RecipeDraftRows() {}

    static void replaceOrAppend(JsonArray entries,JsonObject draft) {
        String id=draft.get("uuid").getAsString();
        for(JsonElement entry:entries) {
            if(!entry.isJsonObject())continue;
            var existing=entry.getAsJsonObject();
            var uuid=existing.get("uuid");
            if(uuid!=null && uuid.isJsonPrimitive() && id.equals(uuid.getAsString())) {
                draft.entrySet().forEach(field->existing.add(field.getKey(),field.getValue().deepCopy()));
                return;
            }
        }
        entries.add(draft.deepCopy());
    }
}
