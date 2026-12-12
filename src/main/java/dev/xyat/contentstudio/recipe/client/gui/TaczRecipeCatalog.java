package dev.xyat.contentstudio.recipe.client.gui;

import com.google.gson.JsonObject;
import dev.xyat.contentstudio.recipe.nativeedit.NativeRecipeCompat;
import dev.xyat.kineticcore.api.resource.KineticResourceIds;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Reads the installed gun packs only while the user is choosing a product or inspecting workbenches. */
final class TaczRecipeCatalog {
    record Product(String kind,String id,Component name) {
        JsonObject json() {
            var result=new JsonObject();
            result.addProperty("type",kind);
            result.addProperty("id",id);
            return result;
        }
        ItemStack preview() { return NativeRecipeCompat.taczPreview(json()); }
    }
    record Tab(String id,Component name,ItemStack icon) {}
    record Bench(String id,Component name,boolean accepts,List<Tab> tabs) {
        boolean shows(String group) { return accepts && tabs.stream().anyMatch(tab->tab.id().equals(group)); }
    }
    private TaczRecipeCatalog() {}

    static List<Product> products(String kind) {
        String method=switch(kind) {
            case "gun" -> "getAllClientGunIndex";
            case "ammo" -> "getAllClientAmmoIndex";
            case "attachment" -> "getAllClientAttachmentIndex";
            default -> throw new IllegalArgumentException("Unknown TaCZ product type");
        };
        var result=new ArrayList<Product>();
        try {
            for(var entry:entries(method)) {
                String key=(String)call(entry.getValue(),"getName");
                String id=entry.getKey().toString();
                if(id.equals("tacz:empty"))continue;
                result.add(new Product(kind,id,translated(key,id)));
            }
        } catch(ReflectiveOperationException | LinkageError | RuntimeException unavailable) { }
        result.sort(Comparator.comparing((Product p)->p.name().getString()).thenComparing(Product::id));
        return List.copyOf(result);
    }

    static List<Bench> benches(String recipeId) {
        var recipeKey=KineticResourceIds.tryParse(recipeId);
        if(recipeKey==null)return List.of();
        var result=new ArrayList<Bench>();
        try {
            Object defaultId=Class.forName("com.tacz.guns.api.DefaultAssets").getField("DEFAULT_BLOCK_ID").get(null);
            Object setting=Class.forName("com.tacz.guns.config.sync.SyncConfig").getField("ENABLE_TABLE_FILTER").get(null);
            boolean useFilter=(boolean)call(setting,"get");
            for(var entry:entries("getAllCommonBlockIndex")) {
                Object index=entry.getValue();
                boolean fallback=entry.getKey().equals(defaultId) && !useFilter;
                boolean accepts=fallback || (boolean)Class.forName("com.tacz.guns.resource.filter.RecipeFilter")
                        .getMethod("contains",recipeKey.getClass()).invoke(call(index,"getFilter"),recipeKey);
                List<?> rawTabs=fallback?(List<?>)Class.forName("com.tacz.guns.resource.pojo.data.block.TabConfig")
                        .getField("DEFAULT_TABS").get(null):(List<?>)call(call(index,"getData"),"getTabs");
                var tabs=new ArrayList<Tab>();
                for(Object tab:rawTabs) tabs.add(new Tab(call(tab,"id").toString(),(Component)call(tab,"getName"),(ItemStack)call(tab,"icon")));
                String id=entry.getKey().toString();
                result.add(new Bench(id,translated((String)call(call(index,"getPojo"),"getName"),id),accepts,List.copyOf(tabs)));
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) { }
        result.sort(Comparator.comparing(Bench::id));
        return List.copyOf(result);
    }

    private static Component translated(String key,String fallback) {
        return key==null || key.isBlank()?Component.literal(fallback):dev.xyat.kineticcore.api.text.KineticI18n.translatable(key);
    }

    /** Index once per chosen family and target ID; a large pack never gets rescanned while switching between its products. */
    static Map<String,String> installedGroups(String kind,List<Bench> benches) {
        var level=dev.xyat.kineticcore.api.runtime.KineticClientRuntime.currentLevel();
        if(level==null)return Map.of();
        //? if >=26.1 {
        /*return installedGroups(kind,benches,dev.xyat.contentstudio.recipe.client.ClientRecipes.all().stream().map(holder->holder.value()).toList());
        *///?} else if >=1.21 {
        /*return installedGroups(kind,benches,level.getRecipeManager().getRecipes().stream().map(holder->holder.value()).toList());
        *///?} else {
        return installedGroups(kind,benches,level.getRecipeManager().getRecipes());
        //?}
    }

    static Map<String,String> installedGroups(String kind,List<Bench> benches,Iterable<?> recipes) {
        String itemFamily=switch(kind) {
            case "gun" -> "Gun";
            case "ammo" -> "Ammo";
            case "attachment" -> "Attachment";
            default -> "";
        };
        if(itemFamily.isEmpty())return Map.of();
        try {
            var api=Class.forName("com.tacz.guns.api.item.I"+itemFamily);
            var matcher=api.getMethod("getI"+itemFamily+"OrNull",ItemStack.class);
            var identify=api.getMethod("get"+itemFamily+"Id",ItemStack.class);
            var groups=new HashMap<String,TreeMap<String,Integer>>();
            var visibleGroups=new HashSet<String>();
            for(var bench:benches)if(bench.accepts())for(var tab:bench.tabs())visibleGroups.add(tab.id());
            var recipeClass=Class.forName("com.tacz.guns.crafting.GunSmithTableRecipe");
            var output=recipeClass.getMethod("getOutput");
            var tab=recipeClass.getMethod("getTab");
            for(var recipe:recipes) {
                if(!recipeClass.isInstance(recipe))continue;
                var stack=(ItemStack)output.invoke(recipe);
                if(stack==null || stack.isEmpty())continue;
                var type=matcher.invoke(null,stack);
                if(type==null)continue;
                String group=String.valueOf(tab.invoke(recipe));
                if(!visibleGroups.contains(group))continue;
                String id=String.valueOf(identify.invoke(type,stack));
                groups.computeIfAbsent(id,unused->new TreeMap<>()).merge(group,1,Integer::sum);
            }
            var index=new HashMap<String,String>();
            groups.forEach((id,values)->values.entrySet().stream().max(Map.Entry.comparingByValue()).ifPresent(e->index.put(id,e.getKey())));
            return Map.copyOf(index);
        } catch(ReflectiveOperationException | RuntimeException | LinkageError unavailable) { return Map.of(); }
    }

    private static Object call(Object object,String method) throws ReflectiveOperationException {
        return object.getClass().getMethod(method).invoke(object);
    }

    @SuppressWarnings("unchecked")
    private static Set<Map.Entry<?,?>> entries(String method) throws ReflectiveOperationException {
        return (Set<Map.Entry<?,?>>) Class.forName("com.tacz.guns.api.TimelessAPI").getMethod(method).invoke(null);
    }
}
