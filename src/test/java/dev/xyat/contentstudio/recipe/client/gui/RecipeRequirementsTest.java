package dev.xyat.contentstudio.recipe.client.gui;

import dev.xyat.contentstudio.recipe.RecipeRegistry.EditorType;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecipeRequirementsTest {
    @Test void emptyCraftingGridIsIncompleteForBothLayouts() {
        assertEquals("need_material",RecipeRequirements.issue(EditorType.CRAFTING,0,true,1,false));
        assertEquals("",RecipeRequirements.issue(EditorType.CRAFTING,1<<7,true,1,false));
    }
    @Test void smithingRequiresTemplateBaseAndAdditionInTheirOwnSlots() {
        assertEquals("need_template",RecipeRequirements.issue(EditorType.SMITHING,6,true,1,false));
        assertEquals("need_base",RecipeRequirements.issue(EditorType.SMITHING,5,true,1,false));
        assertEquals("need_addition",RecipeRequirements.issue(EditorType.SMITHING,3,true,1,false));
        assertEquals("",RecipeRequirements.issue(EditorType.SMITHING,7,true,1,false));
    }
    @Test void countAndPlaceholderMatchServerRestrictions() {
        assertEquals("invalid_stack",RecipeRequirements.issue(EditorType.STONECUTTER,1,true,64,true));
        assertEquals("invalid_count",RecipeRequirements.issue(EditorType.STONECUTTER,1,true,65,false));
        assertEquals("need_product",RecipeRequirements.issue(EditorType.STONECUTTER,1,false,1,false));
    }
}
