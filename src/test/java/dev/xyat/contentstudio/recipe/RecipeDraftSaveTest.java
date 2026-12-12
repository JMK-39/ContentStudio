package dev.xyat.contentstudio.recipe;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecipeDraftSaveTest {
    @Test void repeatedSaveUpdatesTheSameDraftAndPreservesNeighbourAndCustomFields() {
        var rows=JsonParser.parseString("[{'uuid':'other','pack':7}]").getAsJsonArray();
        var draft=JsonParser.parseString("{'uuid':'current','quantity':1}").getAsJsonObject();
        RecipeDraftRows.replaceOrAppend(rows,draft);
        rows.get(1).getAsJsonObject().addProperty("comment","kept");
        draft.addProperty("quantity",4);
        RecipeDraftRows.replaceOrAppend(rows,draft);
        assertEquals(2,rows.size());
        assertEquals(7,rows.get(0).getAsJsonObject().get("pack").getAsInt());
        assertEquals(4,rows.get(1).getAsJsonObject().get("quantity").getAsInt());
        assertEquals("kept",rows.get(1).getAsJsonObject().get("comment").getAsString());
    }
}
