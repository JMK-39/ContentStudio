package dev.xyat.contentstudio.recipe.client.gui;

import com.google.gson.*;
import dev.xyat.contentstudio.recipe.nativeedit.*;
import dev.xyat.kineticcore.api.client.gui.overlay.KineticOverlays;
import dev.xyat.kineticcore.api.client.gui.page.KineticPage;
import dev.xyat.kineticcore.api.client.gui.render.KineticGraphics;
import dev.xyat.kineticcore.api.client.gui.selector.KineticSelectors;
import dev.xyat.kineticcore.api.client.gui.theme.KineticTheme;
import dev.xyat.kineticcore.api.client.gui.ui.KineticUi;
import dev.xyat.kineticcore.api.client.gui.widget.KineticButton;
import dev.xyat.kineticcore.api.registry.KineticRegistries;
import dev.xyat.kineticcore.api.resource.KineticResourceIds;
import dev.xyat.kineticcore.api.text.KineticI18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import java.util.function.Consumer;

import static dev.xyat.contentstudio.recipe.client.gui.NativeRecipeBrowserPage.tr;

public final class TaczRecipeEditorPage extends KineticPage {
    private static final int PER_PAGE=5, MATERIAL_LIMIT=256;
    private static final int MATERIAL_X=49, RESULT_X=404, FIRST_ROW=108, COLUMN_PITCH=154, ROW_PITCH=32;
    private final NativeRecipeFieldsPage.Session session;
    private final Consumer<NativeRecipeNetwork.Response> callback=this::accept;
    private List<TaczRecipeCatalog.Bench> benches=List.of(), visibleBenches=List.of();
    private String benchKey="";
    private String recommendedGroup="";
    private final Map<String,Map<String,String>> installedGroups=new HashMap<>();
    private NativeRecipeCompat.TaczResult output=new NativeRecipeCompat.TaczResult(ItemStack.EMPTY,"");
    private Component groupName=Component.empty(), benchNames=Component.empty(), feedback=Component.empty();
    private boolean canSave, staleNew, validView;
    private JsonObject product=new JsonObject();
    private JsonObject savedProduct;
    private String savedGroup;
    private JsonArray materials=new JsonArray();
    private int page;
    private KineticButton save;

    public TaczRecipeEditorPage(JsonObject body,Runnable refresh) {
        super(label("title"));
        setPausesGame(false);
        session=new NativeRecipeFieldsPage.Session(body,refresh);
        session.visualOwner=true;
        savedProduct=readProduct();
        savedGroup=NativeRecipeCompat.taczResult(savedProduct).group();
    }

    public static boolean supports(JsonObject body) {
        if(!dev.xyat.kineticcore.api.runtime.KineticPlatform.isModLoaded("tacz") || !body.has("recipe") || !body.get("recipe").isJsonObject())return false;
        JsonElement view=body.get("recipe");
        if(body.has("view_path"))for(JsonElement key:body.getAsJsonArray("view_path")) {
            if(view==null)return false;
            view=view.isJsonArray()?view.getAsJsonArray().get(key.getAsInt()):view.getAsJsonObject().get(key.getAsString());
        }
        return view!=null && view.isJsonObject() && TaczRecipeDraft.TYPE.equals(TaczRecipeDraft.string(view.getAsJsonObject(),"type"));
    }

    static Component label(String key,Object... args) { return KineticI18n.translatable("gui.contentstudio.recipe.tacz."+key,args); }

    private List<String> path(String... keys) {
        var full=new ArrayList<>(session.viewPath);
        Collections.addAll(full,keys);
        return List.copyOf(full);
    }

    private void syncPreview() {
        var view=readView();
        validView=TaczRecipeDraft.TYPE.equals(TaczRecipeDraft.string(view,"type"));
        product=view.has("result") && view.get("result").isJsonObject()?view.getAsJsonObject("result"):new JsonObject();
        materials=view.has("materials") && view.get("materials").isJsonArray()?view.getAsJsonArray("materials"):new JsonArray();
        output=NativeRecipeCompat.taczResult(product);
        if(!benchKey.equals(session.target)) {
            benchKey=session.target;
            benches=TaczRecipeCatalog.benches(benchKey);
            installedGroups.clear();
        }
        visibleBenches=benches.stream().filter(bench->bench.shows(output.group())).toList();
        var names=Component.empty();
        for(int i=0;i<visibleBenches.size();i++) {
            if(i>0)names.append(", ");
            names.append(visibleBenches.get(i).name());
        }
        benchNames=visibleBenches.isEmpty()?label(output.stack().isEmpty()?"after_product":"no_match"):names;
        groupName=benches.stream().flatMap(bench->bench.tabs().stream()).filter(tab->tab.id().equals(output.group()))
                .map(TaczRecipeCatalog.Tab::name).findFirst().orElse(output.group().isBlank()?label("auto_group"):label("unknown_group"));
    }

    private JsonObject readProduct() {
        var view=readView();
        return view.has("result") && view.get("result").isJsonObject()?view.getAsJsonObject("result"):new JsonObject();
    }

    private JsonObject readView() {
        try { return NativeRecipeView.at(session.document,session.viewPath).recipe(); }
        catch(IllegalArgumentException | IllegalStateException | IndexOutOfBoundsException invalid) { return new JsonObject(); }
    }

    private boolean changedOutputQuantity() {
        if(session.creating || TaczRecipeDraft.resultCount(savedProduct)!=TaczRecipeDraft.resultCount(product))return true;
        for(String key:List.of("type","id","item"))if(!Objects.equals(savedProduct.get(key),product.get(key)))return true;
        return false;
    }

    @Override protected void build(KineticUi ui) {
        save=null;
        syncPreview();
        page=Math.min(page,Math.max(0,(materials.size()-1)/PER_PAGE));
        ui.button(12,8,48).text(tr("back")).onClick(this::close).build();
        ui.button(474,8,74).text(label("more")).enabled(!session.busy).onClick(this::more).build();
        save=ui.button(552,8,76).text(staleNew?label("refresh_draft"):tr("save"))
                .onClick(()->send(staleNew?"new_tacz":"save")).build();
        var resultIcon=new RecipeItemChoice(RESULT_X,FIRST_ROW,output.stack(),
                output.stack().isEmpty()?label("choose_product"):output.stack().getHoverName(),
                this::chooseProduct);
        resultIcon.setEnabled(!session.busy);
        ui.add(resultIcon);
        quantity(ui,-1,RESULT_X+33,FIRST_ROW+1,94);

        int start=page*PER_PAGE, shown=visibleMaterials();
        for(int slot=0;slot<shown;slot++) {
            int index=start+slot, x=materialX(slot), y=materialY(slot);
            var row=materials.get(index);
            JsonElement ingredient=row.isJsonObject()?row.getAsJsonObject().get("item"):null;
            var choices=ingredient==null?List.<ItemStack>of():NativeRecipeStacks.read(ingredient);
            ItemStack icon=choices.isEmpty()?ItemStack.EMPTY:choices.get(0);
            Component name=ingredient==null?label("native_ingredient"):RecipeIngredientNames.describe(ingredient,choices);
            var choice=new RecipeItemChoice(x,y,icon,name,()->chooseMaterial(index));
            choice.setEnabled(!session.busy);
            ui.add(choice);
            quantity(ui,index,x+24,y+1,91);
            ui.button(x+119,y+1,19).compact().text(Component.literal("×")).tooltip(label("remove_material"))
                    .enabled(!session.busy).onClick(()->remove(index)).build();
        }
        if(materials.size()<MATERIAL_LIMIT) {
            int x=materialX(shown), y=materialY(shown);
            var add=new RecipeItemChoice(x,y,ItemStack.EMPTY,label("add_ingredient"),()->chooseMaterial(-1));
            add.setEnabled(!session.busy);
            ui.add(add);
        }
        if(materials.size()>PER_PAGE) {
            int y=pagerY();
            ui.button(49,y,28).compact().text(Component.literal("<")).enabled(page>0).onClick(()->{page--;rebuild();}).build();
            ui.button(163,y,28).compact().text(Component.literal(">")).enabled((page+1)*PER_PAGE<materials.size())
                    .onClick(()->{page++;rebuild();}).build();
        }
        ui.button(475,benchTop()+15,114).text(label("choose_group")).enabled(!session.busy)
                .onClick(()->openChild(new TaczStationPage(benches,output.group(),this::chooseGroup,
                        ()->openChild(new NativeRecipeFieldsPage(session,List.of()))))).build();
        validateDraft();
    }

    private List<String> countPath(int index) {
        if(index>=0)return path("materials",Integer.toString(index),"count");
        return "custom".equals(TaczRecipeDraft.string(product,"type"))?path("result","item","count"):path("result","count");
    }

    private int currentCount(int index) {
        if(index<0)return TaczRecipeDraft.resultCount(product);
        var row=materials.get(index);
        return row.isJsonObject()?TaczRecipeDraft.count(row.getAsJsonObject()):0;
    }

    private void quantity(KineticUi ui,int index,int x,int y,int width) {
        var field=countPath(index);
        int value=currentCount(index);
        boolean enabled=!session.busy && (index>=0?materials.get(index).isJsonObject():!output.stack().isEmpty());
        ui.button(x,y,20).text(Component.literal("−")).tooltip(label("decrease")).enabled(enabled)
                .onClick(()->step(index,-1)).build();
        ui.textField(x+23,y,width-46).maxLength(10).enabled(enabled)
                .value(session.invalid.getOrDefault(field,Integer.toString(value)))
                .validator(this::positive).onChange(text->updateCount(index,text)).build();
        ui.button(x+width-20,y,20).text(Component.literal("+")).tooltip(label("increase")).enabled(enabled)
                .onClick(()->step(index,1)).build();
    }

    private boolean positive(String text) {
        try { return !text.isEmpty() && text.chars().allMatch(c->c>='0' && c<='9') && Integer.parseInt(text)>0; }
        catch(NumberFormatException invalid) {return false;}
    }

    private void step(int index,int delta) {
        long next=(long)currentCount(index)+delta;
        updateCount(index,Long.toString(Math.max(1,Math.min(Integer.MAX_VALUE,next))));
        rebuild();
    }

    private void updateCount(int index,String text) {
        var field=countPath(index);
        if(!positive(text))session.invalid.put(field,text);
        else try {
            int count=Integer.parseInt(text);
            if(currentCount(index)!=count) {
                if(index<0) {
                    var next=TaczRecipeDraft.withResultCount(product,count);
                    session.document.setValue(path("result"),next);
                    product=next;
                    if(!output.stack().isEmpty())output.stack().setCount(count);
                } else {
                    var next=materials.get(index).getAsJsonObject().deepCopy();
                    next.addProperty("count",count);
                    session.document.setValue(path("materials",Integer.toString(index)),next);
                    materials.set(index,next);
                }
            }
            session.invalid.remove(field);
        } catch(IllegalArgumentException invalid) {session.invalid.put(field,text);}
        validateDraft();
    }

    private void validateDraft() {
        String issue=null;
        if(!validView)issue="invalid_view";
        else if(!session.invalid.isEmpty())issue="invalid_count";
        else if(KineticResourceIds.tryParse(session.target)==null)issue="invalid_id";
        else if(output.stack().isEmpty())issue="need_product";
        else if(materials.isEmpty())issue="need_material";
        else if(materials.size()>MATERIAL_LIMIT)issue="material_limit";
        else if(TaczRecipeDraft.resultCount(product)<1)issue="invalid_count";
        else if(TaczRecipeDraft.resultCount(product)>output.stack().getMaxStackSize() && changedOutputQuantity())issue="over_stack";
        else if(visibleBenches.isEmpty() && (session.creating || !session.target.equals(session.id) || !output.group().equals(savedGroup)))issue="no_bench";
        else for(JsonElement row:materials) {
            if(!row.isJsonObject() || !row.getAsJsonObject().has("item") || TaczRecipeDraft.count(row.getAsJsonObject())<1) {
                issue="invalid_material";break;
            }
        }
        boolean changed=session.creating || !session.id.equals(session.target) || !session.original.equals(session.document.json().toString());
        canSave=issue==null && changed && !session.busy && !staleNew;
        if(staleNew)feedback=label("stale_new");
        else if(issue!=null)feedback=label(issue,output.stack().isEmpty()?1:output.stack().getMaxStackSize());
        else if(session.busy)feedback=label("saving");
        else if(!changed)feedback=label("up_to_date");
        else feedback=label(visibleBenches.isEmpty()?"existing_hidden":"ready");
        if(save!=null)save.setEnabled(canSave || staleNew && !session.busy);
    }

    private static boolean selectable(ItemStack stack) {
        if(stack.isEmpty())return false;
        //? if <1.21 {
        // Registry defaults for these pack-backed items have no model or usable variant.
        if(!stack.hasTag()) {
            var id=KineticRegistries.items().id(stack.getItem());
            if(id!=null && "tacz".equals(id.getNamespace()))return switch(id.getPath()) {
                case "modern_kinetic_gun","ammo","attachment","workbench_a","workbench_b","workbench_c" -> false;
                default -> true;
            };
        }
        //?}
        return true;
    }

    private void chooseProduct() {
        // Select the sidebar category only: a query containing @tacz would hide other mods after switching.
        var preset=new KineticSelectors.ItemSelectorPreset(KineticSelectors.ItemSource.ALL,
                KineticSelectors.ItemFilter.NONE,"","mod:tacz","");
        var options=KineticSelectors.ItemSelectorOptions.itemsOnly(preset,List.of(),TaczRecipeEditorPage::selectable);
        KineticSelectors.openItemSelectorWithOptions(options,selection->{
            if(selection==null || !selection.isItem())return;
            var stack=selection.stack();
            var indexed=TaczRecipeCatalog.identify(stack);
            if(indexed!=null) {
                changeProduct(indexed.json());
                return;
            }
            var next=new JsonObject();
            next.addProperty("type","custom");
            next.add("item",NativeRecipeStacks.encode(stack));
            changeProduct(next);
        });
    }

    private void changeProduct(JsonObject chosen) {
        mutate(()->{
            JsonObject replacement=TaczRecipeDraft.withProduct(product,chosen);
            if(!recommendedGroup.isEmpty() && recommendedGroup.equals(TaczRecipeDraft.string(replacement,"group")))replacement.remove("group");
            var resolved=NativeRecipeCompat.taczResult(replacement);
            if(resolved.stack().isEmpty())throw new IllegalArgumentException("unrecognized product");
            String suggestion="";
            if(!replacement.has("group")) {
                var kind=TaczRecipeDraft.string(chosen,"type");
                suggestion=installedGroups.computeIfAbsent(kind,key->TaczRecipeCatalog.installedGroups(key,benches))
                        .getOrDefault(TaczRecipeDraft.string(chosen,"id"),"");
                if(!suggestion.isEmpty() && !suggestion.equals(resolved.group()))replacement.addProperty("group",suggestion);
            }
            putField("result",replacement);
            recommendedGroup=suggestion;
            clearInvalid(path("result"));
        });
    }

    private void chooseGroup(String group) {
        mutate(()->{
            var next=product.deepCopy();
            if(group.isBlank())next.remove("group");else next.addProperty("group",group);
            putField("result",next);
            recommendedGroup="";
        });
    }

    private void chooseMaterial(int row) {
        var options=KineticSelectors.ItemSelectorOptions.filtered(null,List.of(),TaczRecipeEditorPage::selectable);
        KineticSelectors.openItemSelectorWithOptions(options,selection->{
            if(selection==null)return;
            if(selection.isMod()){KineticOverlays.toast(label("select_item_tag"));return;}
            var ingredient=new JsonObject();
            if(selection.isTag())ingredient.addProperty("tag",selection.value());
            else if(selection.isItem()) {
                var stack=selection.stack();
                var indexed=TaczRecipeCatalog.identify(stack);
                if(indexed!=null) {
                    var item=KineticRegistries.items().id(stack.getItem()).toString();
                    setMaterial(row,TaczRecipeDraft.packIngredient(indexed.kind(),indexed.id(),item));
                    return;
                }
                ingredient=NativeRecipeStacks.encode(stack);
                ingredient.remove("count");
                if(ingredient.has("id"))ingredient.add("item",ingredient.remove("id"));
                if(ingredient.has("nbt"))ingredient.addProperty("type","forge:nbt");
            } else return;
            setMaterial(row,ingredient);
        });
    }

    private void setMaterial(int row,JsonObject ingredient) {
        mutate(()->{
            if(row<0) {
                if(materials.size()>=MATERIAL_LIMIT)throw new IllegalArgumentException("material limit");
                var wrapper=new JsonObject();
                wrapper.add("item",ingredient);
                wrapper.addProperty("count",1);
                var next=materials.deepCopy();
                next.add(wrapper);
                putField("materials",next);
                page=(next.size()-1)/PER_PAGE;
            } else {
                var original=materials.get(row);
                var next=original.isJsonObject()?original.getAsJsonObject().deepCopy():new JsonObject();
                next.add("item",ingredient);
                session.document.setValue(path("materials",Integer.toString(row)),next);
            }
        });
    }

    private void remove(int row) {
        if(session.invalid.keySet().stream().anyMatch(key->!key.equals(countPath(row)))){KineticOverlays.toast(label("invalid_count"));return;}
        mutate(()->{
            clearInvalid(path("materials",Integer.toString(row)));
            session.document.remove(path("materials",Integer.toString(row)));
        });
    }

    private void clearInvalid(List<String> prefix) {
        session.invalid.keySet().removeIf(key->key.size()>=prefix.size() && key.subList(0,prefix.size()).equals(prefix));
    }

    private void putField(String field,JsonElement value) {
        if(session.document.children(session.viewPath).contains(field))session.document.setValue(path(field),value);
        else session.document.add(session.viewPath,field,value);
    }

    private void mutate(Runnable edit) {
        if(session.busy)return;
        if(!validView){KineticOverlays.toast(label("invalid_view"));return;}
        try { edit.run(); }catch(IllegalArgumentException error){KineticOverlays.toast(tr("invalid"));}
        rebuild();
    }

    private void more() {
        var menu=new ArrayList<KineticOverlays.MenuItem>();
        menu.add(KineticOverlays.MenuItem.action(tr("advanced"),()->openChild(new NativeRecipeFieldsPage(session,List.of()))));
        if(!session.creating && !session.added)menu.add(KineticOverlays.MenuItem.action(tr(session.removed?"enable_recipe":"disable_recipe"),
                ()->send(session.removed?"enable":"disable")));
        if(!session.creating && session.edited)menu.add(KineticOverlays.MenuItem.danger(tr(session.added?"delete_recipe":"restore"),()->
                openDialog(tr(session.added?"delete_recipe":"restore"),tr(session.added?"delete_recipe_confirm":"restore_confirm"),
                        tr(session.added?"delete_recipe":"restore"),tr("back"),()->send("restore"),()->{})));
        openContextMenu(459,30,menu,165);
    }

    private static int materialX(int slot) { return MATERIAL_X+slot%2*COLUMN_PITCH; }
    private static int materialY(int slot) { return FIRST_ROW+slot/2*ROW_PITCH; }
    private int visibleMaterials() { return Math.min(PER_PAGE,materials.size()-page*PER_PAGE); }

    private int pagerY() {
        int slots=visibleMaterials()+(materials.size()<MATERIAL_LIMIT?1:0);
        return FIRST_ROW+((slots+1)/2)*ROW_PITCH;
    }
    private int benchTop() {
        return Math.max(186,pagerY()+(materials.size()>PER_PAGE?36:14));
    }

    @Override protected void renderBackground(KineticGraphics g,int mx,int my,float pt) {
        var t=KineticTheme.current();
        KineticTheme.canvasBackground(g,width(),height());
        g.scrollingTextCentered(title(),width()/2,14,288,t.text(),false);
        KineticTheme.separator(g,12,35,616);
        g.scrollingText(feedback,36,46,560,canSave?t.mutedText():t.text(),false);

        int bench=benchTop();
        KineticTheme.panel(g,35,68,570,bench-76);
        g.scrollingText(label("materials",materials.size()),MATERIAL_X,82,280,t.text(),false);
        g.scrollingText(label("product"),RESULT_X,82,177,t.text(),false);
        KineticTheme.separator(g,MATERIAL_X,99,292);
        KineticTheme.separator(g,RESULT_X,99,182);
        g.scrollingTextCentered(Component.literal("→"),373,FIRST_ROW+4,25,t.mutedText(),false);
        if(materials.size()>PER_PAGE)g.scrollingTextCentered(Component.literal((page+1)+" / "+((materials.size()+PER_PAGE-1)/PER_PAGE)),
                119,pagerY()+5,78,t.mutedText(),false);

        KineticTheme.panel(g,35,bench,570,58);
        g.scrollingText(label("benches"),49,bench+10,385,t.mutedText(),false);
        g.scrollingText(benchNames,49,bench+26,413,t.text(),false);
        if(!output.stack().isEmpty() && !visibleBenches.isEmpty())g.scrollingText(groupName,49,bench+41,413,t.mutedText(),false);
    }

    private void send(String action) {
        if(session.busy || action.equals("save") && !canSave)return;
        if(action.equals("save") && session.creating)action="create";
        session.busy=true;
        rebuild();
        String json=action.equals("create") || action.equals("save")?session.document.json().toString():"";
        NativeRecipeClient.expect(NativeRecipeNetwork.request(action,session.id,action.equals("restore")?session.id:session.target,
                "",0,session.catalog,session.revision,json),callback);
    }

    private void accept(NativeRecipeNetwork.Response response) {
        if(!isAttached())return;
        session.busy=false;
        var body=JsonParser.parseString(response.body()).getAsJsonObject();
        String action=TaczRecipeDraft.string(body,"action");
        if(!response.success()) {
            if(session.creating && action.equals("create") && "STALE".equals(TaczRecipeDraft.string(body,"message"))) {
                staleNew=true;
                KineticOverlays.toast(label("stale_new"));
            } else NativeRecipeBrowserPage.notifyError(body);
            rebuild();return;
        }
        if(action.equals("new_tacz")) {
            if(staleNew && refreshDraftVersion(session,body)) {
                staleNew=false;benchKey="";
                KineticOverlays.toast(label("refreshed"));
            }
            rebuild();return;
        }
        RecipeEditSessionState.markPendingRecipeApply();
        if(action.equals("enable") || action.equals("disable")) {
            session.removed=body.get("removed").getAsBoolean();
            session.catalog=body.get("catalog").getAsLong();
            session.revision=body.get("revision").getAsString();
            KineticOverlays.toast(tr(session.removed?"disabled":"enabled"));
        } else {
            KineticOverlays.toast(tr(body.has("pending") && body.get("pending").getAsBoolean()?"saved_pending":"saved"));
            if(body.has("deleted") && body.get("deleted").getAsBoolean()){session.refresh.run();navigateBack();return;}
            session.saved(body);
            savedProduct=readProduct();
            savedGroup=NativeRecipeCompat.taczResult(savedProduct).group();
        }
        session.refresh.run();
        rebuild();
    }

    /** A fresh blank draft only grants new concurrency tokens; the form and its chosen ID belong to the player. */
    static boolean refreshDraftVersion(NativeRecipeFieldsPage.Session session,JsonObject body) {
        if(!session.creating || !"new_tacz".equals(TaczRecipeDraft.string(body,"action")) ||
                !body.has("creating") || !body.get("creating").getAsBoolean())return false;
        long catalog=body.get("catalog").getAsLong();
        String revision=body.get("revision").getAsString();
        session.catalog=catalog;
        session.revision=revision;
        return true;
    }

    @Override protected boolean onCloseRequested() {
        if(session.busy)return true;
        if(!session.invalid.isEmpty() || !session.original.equals(session.document.json().toString()) || !session.target.equals(session.id)) {
            openDialog(tr("discard"),tr("discard_confirm"),tr("discard"),tr("back"),this::navigateBack,()->{});
            return true;
        }
        return false;
    }
}
