package dev.xyat.contentstudio.recipe.client.gui;

import com.google.gson.*;
import dev.xyat.contentstudio.recipe.nativeedit.*;
import dev.xyat.kineticcore.api.client.gui.page.KineticPage;
import dev.xyat.kineticcore.api.client.gui.render.KineticGraphics;
import dev.xyat.kineticcore.api.client.gui.theme.KineticTheme;
import dev.xyat.kineticcore.api.client.gui.ui.KineticUi;
import dev.xyat.kineticcore.api.client.gui.widget.list.ItemSelectionItem;
import dev.xyat.kineticcore.api.registry.KineticRegistries;
import dev.xyat.kineticcore.api.resource.KineticResourceIds;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import dev.xyat.kineticcore.api.client.gui.overlay.KineticOverlays;
import dev.xyat.kineticcore.api.text.KineticI18n;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.util.function.Consumer;

/** Discovered native serializers; no mod-specific dependency or replacement of workstation pages. */
public final class NativeRecipeBrowserPage extends KineticPage {
    private String query = "";
    private int page, pages = 1, total, scrollRow;
    private NativeRecipeCardList recipeList;
    private final Map<Integer,ItemSelectionItem> previews=new LinkedHashMap<>(96,0.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Integer,ItemSelectionItem> entry) {return size()>96;}
    };
    private boolean started;
    private boolean listPending, resumeList;
    private String listingQuery="";
    private JsonArray rows = new JsonArray();
    private final Consumer<NativeRecipeNetwork.Response> callback = this::accept;
    private final String serializer;
    private final boolean savedOnly;
    private final boolean creating;
    private boolean startBlank;
    static final String TACZ_TYPE = "tacz:gun_smith_table_crafting";
    private String mod="";
    // Live search: the list reloads once typing has paused for this long (the server sends it in batches).
    private static final long SEARCH_DELAY_MS = 300;
    private long searchDue;
    private JsonArray mods=new JsonArray();
    public NativeRecipeBrowserPage() { this(""); }
    public NativeRecipeBrowserPage(String serializer) {this(serializer,false,false);}
    NativeRecipeBrowserPage(String serializer,boolean savedOnly,boolean creating) { super(tr(savedOnly?"saved_recipes":creating?"choose_template":"title"));this.serializer=serializer;this.savedOnly=savedOnly;this.creating=creating;setPausesGame(false); }
    NativeRecipeBrowserPage forMod(String owner) {mod=owner;return this;}
    static NativeRecipeBrowserPage newTacz() {
        var page = new NativeRecipeBrowserPage(TACZ_TYPE).forMod("tacz");
        page.startBlank = true;
        return page;
    }
    private boolean taczWorkbench() {
        return TACZ_TYPE.equals(serializer) || serializer.isEmpty() && "tacz".equals(mod);
    }
    public static NativeRecipeBrowserPage saved() {return new NativeRecipeBrowserPage("",true,false);}
    static Component tr(String suffix, Object... args) { return KineticI18n.translatable("gui.contentstudio.recipe.native." + suffix, args); }
    @Override protected void build(KineticUi ui) {
        ui.textField(8,32,282).value(query).maxLength(220).placeholder(tr("search")).onChange(value -> {
            query = value;
            searchDue = System.currentTimeMillis() + SEARCH_DELAY_MS;
        }).build();
        ui.button(296,32,138).expands().text(mod.isEmpty()?tr("all_mods"):NativeRecipeStationMenu.modLabel(mod)).onClick(()-> {
            var choices=new ArrayList<KineticOverlays.MenuItem>();
            choices.add(KineticOverlays.MenuItem.action(tr("all_mods"),()->changeFilter("")));
            for(var entry:mods) {String id=entry.getAsString();if(!dev.xyat.contentstudio.recipe.client.RecipeJeiBridge.jeiAvailable()&&!NativeRecipeCreation.vanilla(id+":")&&!id.equals("tacz"))continue;
                choices.add(KineticOverlays.MenuItem.action(NativeRecipeStationMenu.modLabel(id),()->changeFilter(id)));}
            openContextMenu(296,52,choices,180);
        }).build();
        recipeList = new NativeRecipeCardList(8,58,624,294,rows.size(),scrollRow,this::displayRow,
                i -> send(creating ? "template" : "open", rows.get(i).getAsJsonObject().get("id").getAsString()));
        ui.add(recipeList);
        ui.button(4,4,40).text(tr("back")).onClick(this::close).build();
        if(savedOnly)RecipeManagementTabs.build(ui,348,4,288,RecipeManagementTabs.THIRD_PARTY,this);
        if(!savedOnly && !creating) {
            if(taczWorkbench()) {
                ui.button(500,4,132).text(tr("new_tacz")).onClick(()->send("new_tacz","")).build();
                ui.button(394,4,102).text(tr("copy_recipe")).onClick(this::chooseTemplate).build();
            } else {
                ui.button(508,4,124).text(tr("new_recipe")).tooltip(tr("new_recipe_hint")).onClick(this::chooseTemplate).build();
            }
        }
        if(!started) {
            started=true;
            if(startBlank) {startBlank=false;send("new_tacz","");} else refresh();
        }
        else resumePendingList();
    }
    private void chooseTemplate() {
        var child = new NativeRecipeBrowserPage(serializer,false,true).forMod(mod);
        child.query=query;
        openChild(child);
    }
    private void changeFilter(String owner) {
        mod=owner;
        scrollRow=0;
        if(recipeList!=null)recipeList.setScrollOffset(0);
        refresh();
        rebuild();
    }
    private ItemSelectionItem displayRow(int index) {
        return previews.computeIfAbsent(index,key->{
            var row=rows.get(key).getAsJsonObject();
            var choices=row.has("preview")&&!row.get("preview").isJsonNull()?NativeRecipeStacks.read(row.get("preview")):List.<ItemStack>of();
            var id=KineticResourceIds.tryParse(row.has("icon")?row.get("icon").getAsString():"minecraft:knowledge_book");
            var stack=!choices.isEmpty()?choices.get(0):id==null?ItemStack.EMPTY:new ItemStack(KineticRegistries.items().get(id));
            if(stack.isEmpty())stack=new ItemStack(Items.KNOWLEDGE_BOOK);
            var tooltip=stack.getHoverName().copy().append("\n").append(Component.literal(row.get("id").getAsString()).withStyle(net.minecraft.ChatFormatting.GRAY))
                    .append("\n").append(tr("recipe_type",row.get("type").getAsString()));
            String idText = row.get("id").getAsString();
            String owner=row.has("owner")?row.get("owner").getAsString():idText.contains(":")?idText.substring(0,idText.indexOf(':')):"minecraft";
            Component secondary = NativeRecipeStationMenu.modLabel(owner);
            if(row.get("edited").getAsBoolean()) secondary = tr("saved_row",secondary);
            // Multiple recipes can make the same item; their exact IDs remain visible on hover.
            return new ItemSelectionItem(stack,stack.getHoverName(),secondary,tooltip,true,false);
        });
    }
    // The server sends the list in batches; refresh loads all of them into the one scrolling grid.
    public void refresh() {
        page=0;
        listingQuery=(mod.isEmpty()?"":"@"+mod+" ")+query;
        requestListBatch();
    }
    private String listAction() { return savedOnly?"saved":"list"; }
    private void requestListBatch() {
        // A hidden parent's listener can be preempted by another editor request without removing it again.
        // Keep that batch eligible until its reply arrives or the parent becomes visible and re-requests it.
        resumeList=!isOpen();
        listPending=true;
        send(listAction(),"");
    }
    private void resumePendingList() {
        if(resumeList && isOpen())requestListBatch();
    }
    private void send(String action,String id) {
        boolean listing=Set.of("list","saved").contains(action);
        // The client has one expected reply. Opening a row preempts the next list batch until Back.
        if(!listing && listPending)resumeList=true;
        String target=serializer;
        if (target.isEmpty()&&!dev.xyat.contentstudio.recipe.client.RecipeJeiBridge.jeiAvailable())
            target=taczWorkbench()?TACZ_TYPE:"@visual";
        NativeRecipeClient.expect(NativeRecipeNetwork.request(action,id,target,listing?listingQuery:(mod.isEmpty()?"":"@"+mod+" ")+query,page,0,"",""),callback);
    }
    private void accept(NativeRecipeNetwork.Response packet) {
        if(!isAttached()) return;
        var body=JsonParser.parseString(packet.body()).getAsJsonObject();
        String action=body.get("action").getAsString();
        boolean listing=Set.of("list","saved").contains(action);
        // An editor refreshes its attached parent while it is hidden; only the displayed page can open a child.
        if(!listing&&!isOpen()) return;
        if(listing) {
            if(!listPending || !action.equals(listAction()))return;
            if(packet.success() && body.get("page").getAsInt()!=page) {
                // A reload can shrink the catalog while a child is open. The server clamps that request to its
                // last batch; reload from zero with the submitted criteria rather than leaving a partial list.
                if(body.get("page").getAsInt()<page && body.get("pages").getAsInt()<=page) {
                    page=0;requestListBatch();
                }
                return;
            }
            listPending=false;
            resumeList=false;
        }
        if(!packet.success()) {
            if(isOpen())notifyError(body);
            if(listing)resumeList=true;
            else if(action.equals("new_tacz") && rows.isEmpty() && !listPending)refresh();
            else resumePendingList();
            return;
        }
        if(listing) {
            mods=body.getAsJsonArray("mods");
            int batch=body.get("page").getAsInt();
            if(batch==0){rows=new JsonArray();previews.clear();}
            JsonArray received=body.getAsJsonArray("rows");
            rows.addAll(received);pages=body.get("pages").getAsInt();total=body.get("total").getAsInt();
            if(batch+1<pages) {page=batch+1;requestListBatch();}
            // Keep the field and its focus even when the initial response arrives between keystrokes.
            if(recipeList!=null) {
                recipeList.setCount(rows.size());
                if(batch==0 && searchUpdate) {recipeList.setScrollOffset(0);scrollRow=0;}
                if(batch+1>=pages)recipeList.endBatch();
            }
            if(batch==0)searchUpdate=false;
        } else if(Set.of("open","template","new_tacz").contains(action)) {
            if(action.equals("new_tacz") && rows.isEmpty() && !listPending)started=false;
            var editor=NativeRecipeEditorPage.create(body,this::refresh);if(editor!=null)openChild(editor);
        }
    }
    private boolean searchUpdate;

    @Override protected void onTick() {
        if (searchDue != 0 && System.currentTimeMillis() >= searchDue) {
            searchDue = 0;
            page = 0;
            searchUpdate = recipeList != null;
            refresh();
        }
    }

    @Override protected void onRemoved() {
        if(recipeList!=null)scrollRow=recipeList.restoreOffset();
        if(listPending)resumeList=true;
        NativeRecipeClient.cancel(callback);
    }
    static void notifyError(JsonObject body) {
        String message=body.has("message") ? body.get("message").getAsString() : "Unknown error";
        Component detail=message.startsWith("DERIVED_ID:") ? tr("derived_id",message.substring("DERIVED_ID:".length()))
                : switch(message) {
                    case "STALE" -> tr("stale");
                    case "ID_EXISTS" -> tr("id_exists");
                    case "BUSY" -> tr("busy");
                    case "NO_PERMISSION" -> tr("no_permission");
                    case "reload_failed" -> tr("reload_failed");
                    case "TACZ_UNAVAILABLE" -> tr("tacz_unavailable");
                    case "TACZ_MATERIALS_REQUIRED" -> TaczRecipeEditorPage.label("need_material");
                    case "TACZ_RESULT_REQUIRED" -> TaczRecipeEditorPage.label("need_product");
                    case "TACZ_MATERIAL_LIMIT" -> TaczRecipeEditorPage.label("material_limit");
                    default -> Component.literal(message);
                };
        KineticOverlays.toast(tr("error",detail));
    }
    @Override protected void renderBackground(KineticGraphics g,int mx,int my,float pt) {
        KineticTheme.panel(g,0,0,640,360);
        g.scrollingText(creating?tr("copy_from"):title(),54,9,286,KineticTheme.current().text(),false);
        KineticTheme.separator(g,8,27,624);
        g.scrollingTextRight(tr("recipe_count",rows.size()<total?rows.size()+" / "+total:String.valueOf(total)),
                630,37,186,KineticTheme.current().text(),false);
    }
    @Override protected void renderForeground(KineticGraphics g,int mx,int my,float pt) {
        if(rows.isEmpty())g.scrollingTextCentered(tr(listPending||!started?"loading_recipes":"no_recipes_match"),
                320,172,500,KineticTheme.current().text(),false);
    }
}
