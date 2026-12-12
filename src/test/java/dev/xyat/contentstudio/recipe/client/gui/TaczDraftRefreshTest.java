package dev.xyat.contentstudio.recipe.client.gui;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TaczDraftRefreshTest {
    private static NativeRecipeFieldsPage.Session session(boolean creating) {
        var body=JsonParser.parseString("{'recipe':{'type':'tacz:gun_smith_table_crafting','materials':[{'item':{'item':'minecraft:iron_ingot'},'count':12}],'result':{'type':'ammo','id':'tacz:9mm'}},'id':'contentstudio:original','revision':'old','catalog':2,'owner':'tacz','edited':false}").getAsJsonObject();
        body.addProperty("creating",creating);
        var session=new NativeRecipeFieldsPage.Session(body,()->{});
        session.target="pack:chosen";
        return session;
    }
    private static JsonObject refreshed() {
        return JsonParser.parseString("{'action':'new_tacz','creating':true,'id':'contentstudio:new_random','recipe':{},'catalog':3,'revision':'new'}").getAsJsonObject();
    }
    @Test void refreshOnlyChangesVersionsAndPreservesTargetAndEditedMaterials() {
        var draft=session(true);
        var before=draft.document.json();
        assertTrue(TaczRecipeEditorPage.refreshDraftVersion(draft,refreshed()));
        assertEquals("pack:chosen",draft.target);
        assertEquals("contentstudio:original",draft.id);
        assertEquals(before,draft.document.json());
        assertTrue(draft.creating);
        assertEquals(3,draft.catalog);
        assertEquals("new",draft.revision);
    }
    @Test void existingRecipeKeepsItsOriginalConcurrencyProtection() {
        var draft=session(false);
        assertFalse(TaczRecipeEditorPage.refreshDraftVersion(draft,refreshed()));
        assertEquals(2,draft.catalog);
        assertEquals("old",draft.revision);
    }
}
