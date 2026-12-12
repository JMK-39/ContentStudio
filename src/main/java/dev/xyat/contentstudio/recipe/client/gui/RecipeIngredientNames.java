package dev.xyat.contentstudio.recipe.client.gui;

import com.google.gson.JsonElement;
import dev.xyat.kineticcore.api.resource.KineticResourceIds;
import dev.xyat.kineticcore.api.text.KineticI18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

import static dev.xyat.contentstudio.recipe.client.gui.NativeRecipeBrowserPage.tr;

final class RecipeIngredientNames {
    private RecipeIngredientNames() {}

    static Component describe(JsonElement ingredient, List<ItemStack> choices) {
        if (ingredient != null && ingredient.isJsonPrimitive() && ingredient.getAsJsonPrimitive().isString()
                && ingredient.getAsString().startsWith("#")) {
            return tag(ingredient.getAsString(), choices);
        }
        if (ingredient != null && ingredient.isJsonObject()) {
            var object = ingredient.getAsJsonObject();
            var tag = object.get("tag");
            if (tag != null && tag.isJsonPrimitive() && tag.getAsJsonPrimitive().isString()
                    && !object.has("type") && !object.has("item") && !object.has("id")) {
                return tag(tag.getAsString(), choices);
            }
        }
        if (choices.isEmpty()) return tr("material_unavailable");
        var example = choices.get(0).getHoverName();
        if (choices.size() > 1) return tr("material_example", example);
        return example;
    }

    static Component tag(String id, List<ItemStack> members) {
        var name = translatedTag(id);
        if (name != null) return tr("any_material", name);
        if (!members.isEmpty()) return tr("material_example", members.get(0).getHoverName());
        return tr("empty_material_group");
    }

    /** A resource pack's tag translation takes precedence over the fallback supplied for common metals. */
    static Component translatedTag(String value) {
        var id = KineticResourceIds.tryParse(value.startsWith("#") ? value.substring(1) : value);
        if (id == null) return null;
        String key = id.getNamespace() + "." + id.getPath().replace('/', '.');
        for (String prefix : List.of("tag.item.", "tag.items.")) {
            if (KineticI18n.hasTranslation(prefix + key)) return KineticI18n.translatable(prefix + key);
        }
        if ((id.getNamespace().equals("forge") || id.getNamespace().equals("c"))
                && id.getPath().startsWith("ingots/")) {
            String metal = id.getPath().substring("ingots/".length());
            if (!metal.contains("/")) {
                String itemKey = "item.minecraft." + metal + "_ingot";
                if (KineticI18n.hasTranslation(itemKey)) return KineticI18n.translatable(itemKey);
            }
        }
        return null;
    }
}
