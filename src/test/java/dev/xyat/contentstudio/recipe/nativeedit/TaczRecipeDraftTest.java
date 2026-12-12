package dev.xyat.contentstudio.recipe.nativeedit;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TaczRecipeDraftTest {
    private static JsonObject json(String value) { return JsonParser.parseString(value).getAsJsonObject(); }
    @Test void quantityForCustomOutputLivesInsideItemWithoutTouchingNbt() {
        var custom = json("{'type':'custom','item':{'item':'minecraft:stone','nbt':'{x:7}','count':2},'group':'parts','pack_ext':42}");
        var changed = TaczRecipeDraft.withResultCount(custom, 15);
        assertEquals(15, changed.getAsJsonObject("item").get("count").getAsInt());
        assertFalse(changed.has("count"));
        assertEquals("{x:7}", changed.getAsJsonObject("item").get("nbt").getAsString());
        assertEquals(42, changed.get("pack_ext").getAsInt());
        assertEquals(2,TaczRecipeDraft.resultCount(custom));
    }
    @Test void productSwitchRetainsGroupAndCountAndClearsPreviousItemData() {
        var original = json("{'type':'custom','item':{'item':'minecraft:stone','nbt':'{x:7}','count':2},'group':'parts','pack_ext':42}");
        var result=TaczRecipeDraft.withProduct(original,json("{'type':'ammo','id':'tacz:12g'}"));
        assertFalse(result.has("item"));
        assertEquals("parts",result.get("group").getAsString());
        assertEquals(2,TaczRecipeDraft.resultCount(result));
        assertEquals(42,result.get("pack_ext").getAsInt());
    }
    @Test void identityMaterialMatchesVariantWithAdditionalData() {
        var result=TaczRecipeDraft.packIngredient("gun","tacz:ak47","tacz:modern_kinetic_gun");
        assertEquals("forge:partial_nbt",result.get("type").getAsString());
        assertEquals("tacz:ak47",result.getAsJsonObject("nbt").get("GunId").getAsString());
        assertFalse(result.getAsJsonObject("nbt").has("GunCurrentAmmoCount"));
    }
}
