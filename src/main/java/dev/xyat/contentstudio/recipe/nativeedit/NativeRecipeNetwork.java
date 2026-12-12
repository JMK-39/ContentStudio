package dev.xyat.contentstudio.recipe.nativeedit;

import com.google.gson.*;
import dev.xyat.contentstudio.recipe.RecipeMemoryManager;
import dev.xyat.contentstudio.recipe.removal.OriginalRecipeCatalog;
import dev.xyat.kineticcore.api.network.*;
import dev.xyat.kineticcore.api.resource.KineticResourceIds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeManager;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/** Bounded on-demand recipe transport: no whole-catalog JSON broadcast. */
public final class NativeRecipeNetwork {
    private static final PacketChannel CHANNEL = PacketChannel.create(KineticResourceIds.of("contentstudio", "native_recipes"), "4", NetworkVersionPolicy.EXACT);
    private static final AtomicLong SEQUENCE = new AtomicLong();
    private static final Set<net.minecraft.server.MinecraftServer> RELOADING = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private record BrowserQuery(String action, String target, String query, long version, String revision) {}
    private record BrowserPages(BrowserQuery query, List<String> bodies) {
        String page(int index) { return bodies.get(Math.min(index, bodies.size() - 1)); }
    }
    // A rapid sequence of page requests shares one bounded snapshot. The manager can be collected when a world closes.
    private static final Map<RecipeManager, BrowserPages> BROWSER_PAGES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final int MAX_CACHED_CHARS = 8_000_000;
    private static boolean registered;
    private NativeRecipeNetwork() { }
    public static synchronized void register() {
        if (registered) return;
        CHANNEL.registerServerbound(0, Request.class, NetworkCodec.of(Request::encode, Request::new), NativeRecipeNetwork::handle);
        CHANNEL.registerClientbound(1, Response.class, NetworkCodec.of(Response::encode, Response::new), NativeRecipeClient::accept);
        registered = true;
    }
    public record Request(long sequence, String action, String id, String target, String query, int page,
                          long catalogVersion, String revision, String json) {
        public Request(NetworkBuffer b) { this(b.readLong(), b.readUtf(16), b.readUtf(256), b.readUtf(256), b.readUtf(256), b.readInt(), b.readLong(), b.readUtf(64), b.readUtf(NativeRecipeDocument.MAX_CHARS)); }
        public static void encode(NetworkBuffer b, Request p) {
            b.writeLong(p.sequence); b.writeUtf(p.action,16); b.writeUtf(p.id,256); b.writeUtf(p.target,256); b.writeUtf(p.query,256);
            b.writeInt(p.page); b.writeLong(p.catalogVersion); b.writeUtf(p.revision,64); b.writeUtf(p.json,NativeRecipeDocument.MAX_CHARS);
        }
    }
    public record Response(long sequence, boolean success, String body) {
        public Response(NetworkBuffer b) { this(b.readLong(), b.readBoolean(), b.readUtf(128_000)); }
        public static void encode(NetworkBuffer b, Response p) { b.writeLong(p.sequence); b.writeBoolean(p.success); b.writeUtf(p.body,128_000); }
    }
    public static long request(String action, String id, String target, String query, int page, long version, String revision, String json) {
        long sequence = SEQUENCE.incrementAndGet();
        CHANNEL.sendToServer(new Request(sequence, action, id, target, query, page, version, revision, json));
        return sequence;
    }
    public static void handle(Request packet, ServerPacketContext context) {
        ServerPlayer player = context.sender();
        if (!player.hasPermissions(2)) {
            JsonObject denied = new JsonObject();
            denied.addProperty("action", packet.action);
            denied.addProperty("message", "NO_PERMISSION");
            reply(player, packet.sequence, false, denied);
            return;
        }
        try {
            if (RELOADING.contains(player.getServer())) throw new IllegalArgumentException("BUSY");
            var manager = player.getServer().getRecipeManager();
            long version = RecipeMemoryManager.catalogVersion(manager);
            JsonObject local = NativeRecipeStore.local();
            String revision = NativeRecipeStore.revision(local);
            if (packet.action.equals("new_tacz")) {
                if (!net.minecraft.core.registries.BuiltInRegistries.RECIPE_SERIALIZER.containsKey(
                        KineticResourceIds.parse("tacz:gun_smith_table_crafting"))) {
                    throw new IllegalArgumentException("TACZ_UNAVAILABLE");
                }
                JsonObject draft = new JsonObject();
                draft.addProperty("type", "tacz:gun_smith_table_crafting");
                draft.add("materials", new JsonArray());
                draft.add("result", new JsonObject());
                JsonObject body = new JsonObject();
                body.addProperty("action", packet.action);
                body.addProperty("catalog", version);
                body.addProperty("revision", revision);
                body.addProperty("owner", "tacz");
                body.addProperty("added", false);
                body.add("view_path", new JsonArray());
                body.add("recipe", draft);
                reply(player, packet.sequence, true, NativeRecipeCreation.draft(body, newRecipeId()));
                return;
            }
            boolean listing = packet.action.equals("list") || packet.action.equals("saved");
            var queryKey = new BrowserQuery(packet.action, packet.target, packet.query, version, revision);
            if (listing || packet.action.equals("stations")) {
                if (packet.page < 0 || packet.page > 100_000) throw new IllegalArgumentException("Invalid page");
                var cached = BROWSER_PAGES.get(manager);
                if (cached != null && cached.query().equals(queryKey)) {
                    CHANNEL.sendToPlayer(player, new Response(packet.sequence, true, cached.page(packet.page)));
                    return;
                }
            }
            var catalog = RecipeMemoryManager.originalCatalog(manager);
            Map<ResourceLocation, JsonElement> source;
            if (listing || packet.action.equals("stations")) {
                source = packet.action.equals("saved") ? new HashMap<>() : catalog.sources();
                local.entrySet().forEach(e -> source.put(KineticResourceIds.parse(e.getKey()), e.getValue()));
            } else {
                source = new HashMap<>();
                includeSource(source, catalog, local, packet.id);
                if (!packet.target.equals(packet.id)) includeSource(source, catalog, local, packet.target);
            }
            var views=new HashMap<ResourceLocation,NativeRecipeView>();
            source.forEach((id,value)->{
                if(value.isJsonObject())try {
                    var view=NativeRecipeView.resolve(value.getAsJsonObject(),branch->RecipeMemoryManager.nativeConditionsMatch(manager,branch));
                    if(!NativeRecipeTypes.hidden(type(view.recipe())))views.put(id,view);
                }catch(RuntimeException inactive){ }
            });
            var owners=new HashMap<ResourceLocation,String>();
            views.forEach((id,view)->{
                ResourceLocation registered=null;
                var original=RecipeMemoryManager.originalCatalog(manager).entries().get(id);
                if(!local.has(id.toString()) && original!=null)registered=original.candidate().recipeType();
                else try {
                    var decoded=RecipeMemoryManager.decodeNative(manager,id,view.recipe());
                    //? if >=1.21 {
                    /*registered=dev.xyat.kineticcore.api.registry.KineticRegistries.recipeTypes().id(decoded.value().getType());
                    *///?} else {
                    registered=dev.xyat.kineticcore.api.registry.KineticRegistries.recipeTypes().id(decoded.getType());
                    //?}
                }catch(RuntimeException unavailable){ }
                owners.put(id,NativeRecipeTypes.owner(registered==null?null:registered.toString(),view.recipe()));
                NativeRecipeStore.recordType(id,registered);
            });
            JsonObject response = new JsonObject();
            response.addProperty("action", packet.action);
            response.addProperty("catalog", version);
            response.addProperty("revision", revision);
            switch (packet.action) {
                case "stations" -> {
                    var counts=new TreeMap<String,Integer>();
                    views.forEach((id,view)->counts.merge(owners.get(id)+"/"+type(view.recipe()),1,Integer::sum));
                    var representatives = new HashMap<String,OriginalRecipeCatalog.Entry>();
                    catalog.entries().forEach((id,entry)->{
                        var view=views.get(id);
                        if(view!=null && entry.recipe().isPresent())
                            representatives.putIfAbsent(owners.get(id)+"/"+type(view.recipe()),entry);
                    });
                    var batches=new ArrayList<JsonArray>();
                    var rows=new JsonArray();
                    for(String key:counts.keySet()) {
                        int split=key.indexOf('/');String owner=key.substring(0,split),type=key.substring(split+1);
                        var row=new JsonObject();row.addProperty("type",type);row.addProperty("owner",owner);
                        String icon=NativeRecipeStations.icon(type);
                        var entry=representatives.get(key);
                        if(icon.equals("minecraft:knowledge_book") && entry!=null) {
                            try {
                                //? if >=26.1 {
                                /*var stack=dev.xyat.contentstudio.recipe.RecipeView.station(entry.recipe().get().value(),player.getServer().registryAccess());
                                *///?} else if >=1.21 {
                                /*var stack=entry.recipe().get().value().getToastSymbol();
                                *///?} else {
                                var stack=entry.recipe().get().getToastSymbol();
                                //?}
                                if(!stack.isEmpty() && (!stack.is(net.minecraft.world.item.Items.CRAFTING_TABLE) || owner.equals("minecraft")))
                                    icon=dev.xyat.kineticcore.api.registry.KineticRegistries.items().id(stack.getItem()).toString();
                            }catch(RuntimeException unavailable){ }
                        }
                        if(rows.size()==24){batches.add(rows);rows=new JsonArray();}
                        row.addProperty("icon",icon);row.addProperty("count",counts.get(key));rows.add(row);
                    }
                    batches.add(rows);
                    String page=browserPage(manager,queryKey,response,batches,packet.page);
                    CHANNEL.sendToPlayer(player,new Response(packet.sequence,true,page));
                    return;
                }
                case "list", "saved" -> {
                    String query = packet.query.toLowerCase(Locale.ROOT);
                    String modFilter="";
                    if(query.startsWith("@")) {int end=query.indexOf(' ');modFilter=end<0?query.substring(1):query.substring(1,end);query=end<0?"":query.substring(end+1);}
                    final String filterMod=modFilter,filterQuery=query;
                    var mods=new JsonArray();views.entrySet().stream().filter(e->!packet.action.equals("saved")||local.has(e.getKey().toString()))
                            .map(e->owners.get(e.getKey())).distinct().sorted().forEach(mods::add);response.add("mods",mods);
                    var ids = source.entrySet().stream().filter(e -> e.getValue().isJsonObject())
                            .filter(e -> views.containsKey(e.getKey()))
                            .filter(e -> !packet.action.equals("saved")||local.has(e.getKey().toString()))
                            .filter(e -> matchesTarget(packet.target,owners.get(e.getKey()),type(views.get(e.getKey()).recipe())))
                            .filter(e -> filterMod.isEmpty()||owners.get(e.getKey()).equals(filterMod))
                            .filter(e -> filterQuery.isEmpty() || NativeRecipeSearch.matches(e.getKey().toString(),views.get(e.getKey()).recipe(),filterQuery))
                            .map(Map.Entry::getKey).sorted(Comparator.comparing(ResourceLocation::toString)).toList();
                    var batches=new ArrayList<JsonArray>();var rows=new JsonArray();int chars=0;
                    int rowBudget=120_000-mods.toString().length();
                    for (var id:ids) {
                        JsonObject row = new JsonObject();
                        var view=views.get(id);
                        row.addProperty("id", id.toString()); row.addProperty("type", type(view.recipe()));
                        row.addProperty("owner",owners.get(id));row.add("preview",NativeRecipeListIcon.preview(view.recipe()));
                        String icon=resultIcon(view.recipe());
                        var entry=RecipeMemoryManager.originalCatalog(manager).entries().get(id);
                        if(icon.equals("minecraft:knowledge_book") && entry!=null && entry.candidate().outputItemId()!=null)
                            icon=entry.candidate().outputItemId().toString();
                        row.addProperty("icon",icon);
                        row.addProperty("edited", local.has(id.toString()));
                        int length=row.toString().length()+1;
                        // The browser loads every batch into one list; larger batches mean fewer requests, still within one packet.
                        if(rows.size()>0 && (rows.size()>=512 || chars+length>rowBudget)) {batches.add(rows);rows=new JsonArray();chars=0;}
                        rows.add(row);chars+=length;
                    }
                    if(rows.size()>0||batches.isEmpty())batches.add(rows);
                    response.addProperty("total",ids.size());
                    String page=browserPage(manager,queryKey,response,batches,packet.page);
                    CHANNEL.sendToPlayer(player,new Response(packet.sequence,true,page));
                    return;
                }
                case "open", "template" -> {
                    ResourceLocation id = KineticResourceIds.parse(packet.id);
                    if (!source.containsKey(id)) throw new IllegalArgumentException("Recipe is not in the original datapack catalog");
                    JsonObject json = new NativeRecipeDocument(source.get(id).getAsJsonObject()).json();
                    response.addProperty("id", id.toString()); response.add("recipe", json);
                    response.addProperty("owner",owners.get(id));
                    var path=new JsonArray();views.get(id).path().forEach(path::add);response.add("view_path",path);
                    response.addProperty("edited", local.has(id.toString()));
                    if(packet.action.equals("template"))response=NativeRecipeCreation.draft(response,newRecipeId());
                    response.addProperty("added",catalog.source(id)==null);
                    response.addProperty("removed",dev.xyat.contentstudio.recipe.removal.RecipeRemovalManager.isRecipeRemoved(id));
                }
                case "save", "create", "restore" -> {
                    if (packet.catalogVersion != version || !packet.revision.equals(revision))
                        throw new IllegalArgumentException("STALE");
                    ResourceLocation id = KineticResourceIds.parse(packet.id);
                    boolean creating=packet.action.equals("create");
                    if (!creating&&!source.containsKey(id)) throw new IllegalArgumentException("Source recipe is no longer available");
                    ResourceLocation target = packet.target.isEmpty() ? id : KineticResourceIds.parse(packet.target);
                    if ((creating||!target.equals(id)) && (source.containsKey(target)
                            || RecipeMemoryManager.originalCatalog(manager).originalIds().contains(target)
                            || RecipeMemoryManager.containsRuntimeRecipe(manager, target))) throw new IllegalArgumentException("ID_EXISTS");
                    JsonObject draft = null;
                    if (packet.action.equals("save")||creating) {
                        draft = new NativeRecipeDocument(JsonParser.parseString(packet.json).getAsJsonObject()).json();
                        // The installed serializer, registry and condition context are authoritative.
                        var decoded=RecipeMemoryManager.decodeNative(manager, target, draft);
                        //? if >=1.21 {
                        /*NativeRecipeStore.recordType(target,dev.xyat.kineticcore.api.registry.KineticRegistries.recipeTypes().id(decoded.value().getType()));
                        *///?} else {
                        if ("tacz:gun_smith_table_crafting".equals(type(draft))) {
                            var materials = draft.get("materials");
                            if (materials == null || !materials.isJsonArray() || materials.getAsJsonArray().isEmpty())
                                throw new IllegalArgumentException("TACZ_MATERIALS_REQUIRED");
                            if (materials.getAsJsonArray().size() > 256)
                                throw new IllegalArgumentException("TACZ_MATERIAL_LIMIT");
                            if (decoded.getResultItem(player.level().registryAccess()).isEmpty())
                                throw new IllegalArgumentException("TACZ_RESULT_REQUIRED");
                        }
                        NativeRecipeStore.recordType(target,dev.xyat.kineticcore.api.registry.KineticRegistries.recipeTypes().id(decoded.getType()));
                        //?}
                        //? if >=26.1 {
                        /*dev.xyat.contentstudio.recipe.RecipeView.validateOutput(decoded.value());
                        *///?}
                    } else if (!local.has(id.toString())) throw new IllegalArgumentException("No saved override to restore");
                    NativeRecipeStore.update(target, draft, packet.revision);
                    var server=player.getServer();
                    // No datapack reload per save: a recipe type the game looks up directly is put into the running
                    // recipe manager now, any other waits for the one reload that runs when the editor is left.
                    boolean applied=RecipeMemoryManager.applyNativeInMemory(manager, target, draft);
                    dev.xyat.contentstudio.recipe.RecipeSaveManager.markPending(player, !applied);
                    {
                            {
                                JsonObject result = new JsonObject(); result.addProperty("action", packet.action);
                                result.addProperty("id", target.toString());
                                result.addProperty("message", "saved");result.addProperty("pending", !applied);
                                try {
                                    var saved=NativeRecipeStore.local();var reloaded=server.getRecipeManager();
                                    result.addProperty("catalog",RecipeMemoryManager.catalogVersion(reloaded));result.addProperty("revision",NativeRecipeStore.revision(saved));
                                    var original=RecipeMemoryManager.originalCatalog(reloaded).source(target);
                                    JsonElement current=saved.has(target.toString())?saved.get(target.toString()):original;
                                    result.addProperty("deleted",current==null);
                                    if(current!=null) {
                                        var json=current.getAsJsonObject();result.add("recipe",json.deepCopy());
                                        var view=NativeRecipeView.resolve(json,branch->RecipeMemoryManager.nativeConditionsMatch(reloaded,branch));
                                        var path=new JsonArray();view.path().forEach(path::add);result.add("view_path",path);
                                        result.addProperty("edited",saved.has(target.toString()));result.addProperty("added",original==null);
                                        var entry=RecipeMemoryManager.originalCatalog(reloaded).entries().get(target);
                                        result.addProperty("owner",!saved.has(target.toString())&&entry!=null?NativeRecipeTypes.owner(entry.candidate().recipeType()==null?null:entry.candidate().recipeType().toString(),view.recipe()):NativeRecipeStore.owner(target.toString(),view.recipe()));
                                    }
                                }catch(Exception hydrationError) {
                                    result.addProperty("message",Objects.toString(hydrationError.getMessage(),"reload_failed"));reply(player,packet.sequence,false,result);return;
                                }
                                reply(player, packet.sequence, true, result);
                            }
                    }
                    return;
                }
                case "disable", "enable" -> {
                    // Removing an original recipe uses the same exact-ID rule as the removal page, so both stay in step.
                    ResourceLocation id = KineticResourceIds.parse(packet.id);
                    if (catalog.source(id)==null)
                        throw new IllegalArgumentException("Only original recipes can be removed");
                    boolean removing = packet.action.equals("disable");
                    var server = player.getServer();
                    RELOADING.add(server);
                    try {
                        dev.xyat.contentstudio.recipe.removal.RecipeRemovalManager.setRecipeRemoved(player, id, removing).whenComplete((applied, error) -> {
                            RELOADING.remove(server);
                            server.execute(() -> {
                                JsonObject result = new JsonObject(); result.addProperty("action", packet.action);
                                result.addProperty("id", id.toString()); result.addProperty("removed", removing);
                                boolean ok = error == null && Boolean.TRUE.equals(applied);
                                result.addProperty("message", ok ? "saved" : "reload_failed");
                                result.addProperty("catalog", RecipeMemoryManager.catalogVersion(server.getRecipeManager()));
                                try { result.addProperty("revision", NativeRecipeStore.revision(NativeRecipeStore.local())); }
                                catch (java.io.IOException unreadable) { result.addProperty("revision", ""); }
                                reply(player, packet.sequence, ok, result);
                            });
                        });
                    } catch (RuntimeException error) { RELOADING.remove(server); throw error; }
                    return;
                }
                default -> throw new IllegalArgumentException("Unknown recipe action");
            }
            reply(player, packet.sequence, true, response);
        } catch (Exception error) {
            JsonObject result = new JsonObject(); result.addProperty("action", packet.action);
            String message = Objects.toString(error.getMessage(), error.getClass().getSimpleName());
            result.addProperty("message", message.substring(0, Math.min(512, message.length())));
            reply(player, packet.sequence, false, result);
        }
    }
    private static String type(JsonObject json) {
        try { return NativeRecipeDocument.serializerId(json); } catch (RuntimeException e) { return "?"; }
    }
    private static void includeSource(Map<ResourceLocation, JsonElement> selected, OriginalRecipeCatalog catalog,
                                      JsonObject local, String rawId) {
        if (rawId.isEmpty()) return;
        var id = KineticResourceIds.parse(rawId);
        var json = local.has(id.toString()) ? local.get(id.toString()) : catalog.source(id);
        if (json != null) selected.put(id, json);
    }
    private static boolean matchesTarget(String target, String owner, String type) {
        return switch (target) {
            case "" -> true;
            case "@vanilla" -> owner.equals("minecraft");
            case "@visual" -> owner.equals("minecraft") || type.equals("tacz:gun_smith_table_crafting");
            default -> target.equals(type);
        };
    }
    private static String browserPage(RecipeManager manager, BrowserQuery query, JsonObject response,
                                      List<JsonArray> batches, int requestedPage) {
        int page = Math.min(requestedPage, batches.size() - 1);
        response.addProperty("pages", batches.size());
        var bodies = new ArrayList<String>();
        int size = 0;
        for (int i = 0; i < batches.size(); i++) {
            response.addProperty("page", i);
            response.add("rows", batches.get(i));
            String json = response.toString();
            size += json.length();
            if (size > MAX_CACHED_CHARS) {
                response.addProperty("page", page);
                response.add("rows", batches.get(page));
                return response.toString();
            }
            bodies.add(json);
        }
        var cached = new BrowserPages(query, List.copyOf(bodies));
        BROWSER_PAGES.put(manager, cached);
        return cached.page(page);
    }
    private static String newRecipeId() {
        return "contentstudio:custom/" + UUID.randomUUID().toString().replace("-", "");
    }
    private static String resultIcon(JsonObject json) {
        return NativeRecipeListIcon.result(json);
    }
    private static void reply(ServerPlayer player, long sequence, boolean success, JsonObject body) {
        CHANNEL.sendToPlayer(player, new Response(sequence, success, body.toString()));
    }
}
