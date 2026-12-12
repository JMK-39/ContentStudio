package dev.xyat.contentstudio.recipe.nativeedit;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;

/** TaCZ keeps custom stack quantities inside the stack and indexed product quantities beside their ID. */
public final class TaczRecipeDraft {
    public static final String TYPE = "tacz:gun_smith_table_crafting";
    private TaczRecipeDraft() {}

    public static int count(JsonObject object) {
        if (!object.has("count")) return 1;
        try { return object.get("count").getAsBigDecimal().intValueExact(); }
        catch (RuntimeException invalid) { return 0; }
    }

    private static JsonObject countOwner(JsonObject result) {
        return "custom".equals(string(result,"type")) && result.has("item") && result.get("item").isJsonObject()
                ? result.getAsJsonObject("item") : result;
    }

    public static int resultCount(JsonObject result) { return count(countOwner(result)); }

    public static JsonObject withResultCount(JsonObject result, int value) {
        if (value < 1) throw new IllegalArgumentException("Expected a positive quantity");
        var next = result.deepCopy();
        countOwner(next).addProperty("count",value);
        return next;
    }

    public static JsonObject withProduct(JsonObject old, JsonObject chosen) {
        var next=old.deepCopy();
        for (String key : List.of("id","type","item","count","extraData","nbt")) next.remove(key);
        chosen.entrySet().forEach(e -> next.add(e.getKey(),e.getValue().deepCopy()));
        int count = Math.max(1,resultCount(old));
        return withResultCount(next,count);
    }

    public static JsonObject packIngredient(String kind, String productId, String stackId) {
        String key = switch (kind) {
            case "gun" -> "GunId";
            case "ammo" -> "AmmoId";
            case "attachment" -> "AttachmentId";
            default -> throw new IllegalArgumentException("Unsupported indexed material");
        };
        var data=new JsonObject();
        data.addProperty(key,productId);
        var ingredient=new JsonObject();
        ingredient.addProperty("type","forge:partial_nbt");
        ingredient.addProperty("item",stackId);
        ingredient.add("nbt",data);
        return ingredient;
    }

    public static String string(JsonObject object,String key) {
        JsonElement value=object.get(key);
        return value!=null && value.isJsonPrimitive()?value.getAsString():"";
    }
}
