package dev.xyat.contentstudio.recipe.client.gui;

import com.google.gson.JsonObject;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeRecipeStationMenuTest {
    private static JsonObject row(String mod, String type) {
        JsonObject row = new JsonObject();
        row.addProperty("owner", mod);
        row.addProperty("type", type);
        return row;
    }

    @Test void onlyCountsVisibleStationsForTheSelectedOwner() {
        var table = row("tacz", NativeRecipeBrowserPage.TACZ_TYPE);
        var other = row("tacz", "other:custom");
        var rows = List.of(other, row("pack", "tacz:another"), table);
        assertEquals(List.of(table), NativeRecipeStationMenu.route(rows, "tacz", "", false).choices());
        assertEquals(List.of(other, table), NativeRecipeStationMenu.route(rows, "tacz", "", true).choices());
        assertTrue(NativeRecipeStationMenu.route(rows, "pack", "", false).choices().isEmpty());
        assertEquals(List.of(other), NativeRecipeStationMenu.route(List.of(other), "tacz", "", true).choices());
    }

    @Test void skipCreateGroupOnlyWhenItOffersNoChoice() {
        var pressing = row("create", "create:pressing");
        var mixing = row("create", "create:mixing");
        var assembly = row("create", "create:sequenced_assembly");
        var basic = List.of(pressing, mixing);
        var all = List.of(pressing, mixing, assembly);
        assertEquals("basic", NativeRecipeStationMenu.route(basic, "create", "", true).group());
        assertEquals("", NativeRecipeStationMenu.route(all, "create", "", true).group());
        assertEquals(basic, NativeRecipeStationMenu.route(all, "create", "basic", true).choices());
        assertEquals(List.of(assembly), NativeRecipeStationMenu.route(all, "create", "sequence", true).choices());
    }
}
