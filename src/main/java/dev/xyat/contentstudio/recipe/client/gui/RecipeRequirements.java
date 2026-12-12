package dev.xyat.contentstudio.recipe.client.gui;

import dev.xyat.contentstudio.recipe.RecipeRegistry.EditorType;

/** Mirrors the ordinary workstations' required ghost slots and server-side output bounds. */
final class RecipeRequirements {
    private RecipeRequirements() {}

    static String issue(EditorType type,int occupied,boolean output,Integer count,boolean unknownItem) {
        if(unknownItem)return "invalid_stack";
        if(type==EditorType.SMITHING) {
            if((occupied & 1)==0)return "need_template";
            if((occupied & 2)==0)return "need_base";
            if((occupied & 4)==0)return "need_addition";
        } else if(occupied==0)return "need_material";
        if(!output)return "need_product";
        return count==null || count<1 || count>64?"invalid_count":"";
    }
}
