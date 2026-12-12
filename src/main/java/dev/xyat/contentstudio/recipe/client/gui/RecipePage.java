package dev.xyat.contentstudio.recipe.client.gui;

import dev.xyat.kineticcore.api.text.KineticI18n;
import dev.xyat.kineticcore.api.client.gui.input.MouseInput;
import dev.xyat.kineticcore.api.client.gui.overlay.KineticOverlays;
import dev.xyat.kineticcore.api.client.gui.page.KineticContainerPage;
import dev.xyat.kineticcore.api.client.gui.render.KineticGraphics;
import dev.xyat.kineticcore.api.client.gui.render.KineticTexture;
import dev.xyat.kineticcore.api.client.gui.selector.KineticSelectors;
import dev.xyat.kineticcore.api.client.gui.theme.KineticTheme;
import dev.xyat.kineticcore.api.client.gui.ui.KineticUi;
import dev.xyat.kineticcore.api.client.gui.ui.NumberType;
import dev.xyat.kineticcore.api.client.gui.widget.KineticButton;
import dev.xyat.kineticcore.api.client.gui.widget.KineticNumberField;
import dev.xyat.kineticcore.api.runtime.KineticClientRuntime;
import dev.xyat.contentstudio.recipe.RecipeRecord;
import dev.xyat.contentstudio.recipe.RecipeRegistry;
import dev.xyat.contentstudio.recipe.UniversalRecipeMenu;
import dev.xyat.contentstudio.recipe.network.RecipeNetwork;
import dev.xyat.contentstudio.recipe.network.RecipeNetwork.RecipeChangePacket;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
//? if >=1.21 {
/*import dev.xyat.contentstudio.item.ItemData;
*///?}

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;

public class RecipePage extends KineticContainerPage<UniversalRecipeMenu> {
    private static final KineticTexture CRAFTING_BG = KineticTexture.of("minecraft", "textures/gui/container/crafting_table.png");
    private static final KineticTexture FURNACE_BG = KineticTexture.of("minecraft", "textures/gui/container/furnace.png");
    private static final KineticTexture SMITHING_BG = KineticTexture.of("minecraft", "textures/gui/container/smithing.png");
    private static final KineticTexture STONECUTTER_BG = KineticTexture.of("minecraft", "textures/gui/container/stonecutter.png");
    private static final int SIDE_WIDTH = 128;

    private boolean isShapeless = false;
    private final int[] inputNbtModes = new int[9];
    private boolean outputUseNbt = true;
    private String draftCountText = "1";
    /** 载入配方时的输出数量，作为数量框的默认值 / Output count when the recipe was loaded; the count field's default. */
    private String loadedCountText = "1";

    private KineticNumberField countInput;
    private KineticButton saveButton;
    private RecipeItemChoice productSlot;
    private final List<RecipeItemChoice> ingredientSlots = new ArrayList<>();
    private final ItemStack[] observed = new ItemStack[10];
    private int occupied;
    private String issue = "", observedCount = null;
    private StoredRecipe savedRecipe,pendingRecipe;
    private long retryAt;
    private boolean unchanged;

    public RecipePage(UniversalRecipeMenu menu, Component title) {
        super(menu, title);
        // 原 isPauseScreen() 返回 false / Former isPauseScreen() returned false.
        setPausesGame(false);
        setImageSize(176, 166);
        if(menu.editUuid==null || menu.editUuid.isBlank())menu.editUuid=java.util.UUID.randomUUID().toString();
        boolean editing=menu.clientRecordData!=null;
        loadInitialDraft();
        if(menu.type==RecipeRegistry.EditorType.SMITHING)outputUseNbt=false;
        if(editing)savedRecipe=currentRecipe(Integer.parseInt(draftCountText));
        configureStandaloneDraft(this::captureRecipeDraft, this::restoreRecipeDraft);
    }

    private record RecipeDraftSnapshot(
            List<CompoundTag> inputs,
            CompoundTag output,
            boolean shapeless,
            List<Integer> inputModes,
            boolean outputUseNbt,
            String countText
    ) {
    }

    private void loadInitialDraft() {
        if (menu().clientRecordData == null) return;
        RecipeRecord record = RecipeRecord.loadFromNBT(menu().clientRecordData);
        isShapeless = record.isShapeless;
        outputUseNbt = record.outputUseNbt;
        java.util.Arrays.fill(inputNbtModes, 0);
        for (int i = 0; i < record.inputModes.size() && i < inputNbtModes.length; i++) {
            inputNbtModes[i] = record.inputModes.get(i);
        }
        for (int i = 0; i < menu().inputContainer.getContainerSize(); i++) {
            menu().inputContainer.setItem(i, i < record.inputs.size() ? record.inputs.get(i).copy() : ItemStack.EMPTY);
        }
        menu().outputContainer.setItem(0, record.output == null ? ItemStack.EMPTY : record.output.copy());
        draftCountText = Integer.toString(Math.max(1, record.output == null ? 1 : record.output.getCount()));
        loadedCountText = draftCountText;
        menu().clientRecordData = null;
    }

    private RecipeDraftSnapshot captureRecipeDraft() {
        List<CompoundTag> inputs = new ArrayList<>();
        for (int i = 0; i < menu().inputContainer.getContainerSize(); i++) {
            inputs.add(saveStack(menu().inputContainer.getItem(i)));
        }
        List<Integer> modes = new ArrayList<>(inputNbtModes.length);
        for (int mode : inputNbtModes) modes.add(mode);
        String countText = countInput == null ? draftCountText : countInput.textValue();
        draftCountText = countText;
        return new RecipeDraftSnapshot(
                List.copyOf(inputs),
                saveStack(menu().outputContainer.getItem(0)),
                isShapeless,
                List.copyOf(modes),
                outputUseNbt,
                countText
        );
    }

    private void restoreRecipeDraft(RecipeDraftSnapshot snapshot) {
        if (snapshot == null) return;
        for (int i = 0; i < menu().inputContainer.getContainerSize(); i++) {
            menu().inputContainer.setItem(i, i < snapshot.inputs().size() ? loadStack(snapshot.inputs().get(i)) : ItemStack.EMPTY);
        }
        menu().outputContainer.setItem(0, loadStack(snapshot.output()));
        isShapeless = snapshot.shapeless();
        java.util.Arrays.fill(inputNbtModes, 0);
        for (int i = 0; i < snapshot.inputModes().size() && i < inputNbtModes.length; i++) {
            inputNbtModes[i] = snapshot.inputModes().get(i);
        }
        outputUseNbt = snapshot.outputUseNbt();
        draftCountText = snapshot.countText();
        if (countInput != null) countInput.setTextValue(draftCountText);
        rebuildEditorWidgets();
    }

    private static CompoundTag saveStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return new CompoundTag();
//? if >=1.21 {
/*
        return ItemData.save(stack);
*///?} else {
        return stack.save(new CompoundTag());
//?}
    }

    private static ItemStack loadStack(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return ItemStack.EMPTY;
//? if >=1.21 {
/*
        return ItemData.load(tag.copy());
*///?} else {
        return ItemStack.of(tag.copy());
//?}
    }

    private void rebuildEditorWidgets() {
        if (!isAttached()) return;
        String preservedCount = draftCountText;
        rebuild();
        draftCountText = preservedCount;
        if (countInput != null) countInput.setTextValue(preservedCount);
    }

    public void showToast(Component msg) {
        KineticOverlays.toast(msg);
    }

    private void showToast(String key, Object... args) {
        showToast(KineticI18n.translatable(key, args));
    }

    private static Component guide(String key,Object... args) {
        return KineticI18n.translatable("gui.contentstudio.recipe.guide."+key,args);
    }

    private int leftCard() { return leftPos()-SIDE_WIDTH-12; }
    private int rightCard() { return leftPos()+imageWidth()+12; }
    private int cardTop() { return topPos()-27; }
    private int inputSlots() {
        return menu().type==RecipeRegistry.EditorType.CRAFTING?9:menu().type==RecipeRegistry.EditorType.SMITHING?3:1;
    }

    @Override protected void build(KineticUi ui) {
        if(menu().type==RecipeRegistry.EditorType.SMITHING)outputUseNbt=false;
        int left=leftCard(), right=rightCard(), top=cardTop();
        ui.button(12,8,52).text(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.back"))
                .layer(1).onClick(this::returnFromRecipeEditor).build();
        saveButton=ui.button(width()-98,8,86).text(KineticI18n.translatable("gui.contentstudio.recipe.native.save"))
                .layer(1).onClick(this::handleSave).build();

        ingredientSlots.clear();
        for(int i=0;i<inputSlots();i++) {
            int index=i;
            var choice=new RecipeItemChoice(left+12+(i%3)*22,top+30+(i/3)*22,ItemStack.EMPTY,guide("add_material"),
                    ()->openItemSelectorForSlot(index,menu().inputContainer,true));
            ingredientSlots.add(choice);
            ui.add(choice);
        }
        productSlot=new RecipeItemChoice(right+12,top+30,ItemStack.EMPTY,guide("select_product"),
                ()->openItemSelectorForSlot(0,menu().outputContainer,false));
        ui.add(productSlot);
        if(countInput!=null)draftCountText=countInput.textValue();
        ui.button(right+12,top+78,20).text(Component.literal("−")).layer(1).onClick(()->stepCount(-1)).build();
        countInput=ui.numberField(right+36,top+78,56,NumberType.INT).allowNegative(false).range(1,64).build();
        countInput.limitTextLength(3);
        countInput.setTextValue(draftCountText);
        countInput.setDefaultText(loadedCountText);
        countInput.onTextChange(value->{draftCountText=value;refreshGuide(false);});
        ui.button(right+96,top+78,20).text(Component.literal("+")).layer(1).onClick(()->stepCount(1)).build();
        if(menu().type==RecipeRegistry.EditorType.CRAFTING) {
            ui.toggle(right+12,top+124,SIDE_WIDTH-24).value(isShapeless)
                    .labels(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.mode.shapeless"),
                            KineticI18n.translatable("gui.contentstudio.recipe.recipehud.mode.shaped"))
                    .layer(1).onChange(value->{isShapeless=value;refreshGuide(true);}).build();
        }
        refreshGuide(true);
    }

    private void stepCount(int amount) {
        Integer current=countInput.getIntValue();
        countInput.setTextValue(Integer.toString(Math.max(1,Math.min(64,(current==null?1:current)+amount))));
    }

    @Override protected void onTick() {
        if(pendingRecipe!=null && System.nanoTime()>=retryAt) {
            pendingRecipe=null;
            refreshGuide(true);
        } else refreshGuide(false);
    }

    private void refreshGuide(boolean force) {
        if(countInput==null || productSlot==null || saveButton==null)return;
        boolean changed=force || !countInput.textValue().equals(observedCount);
        for(int i=0;i<inputSlots();i++) {
            var stack=menu().inputContainer.getItem(i);
            if(observed[i]!=stack){observed[i]=stack;changed=true;}
        }
        var out=menu().outputContainer.getItem(0);
        Integer quantity=countInput.getIntValue();
        if(!out.isEmpty() && quantity!=null && quantity>=1 && quantity<=64 && out.getCount()!=quantity) {
            out=out.copy();
            out.setCount(quantity);
            menu().outputContainer.setItem(0,out);
        }
        if(observed[9]!=out){observed[9]=out;changed=true;}
        if(!changed)return;
        observedCount=countInput.textValue();
        occupied=0;
        for(int i=0;i<inputSlots();i++) {
            ItemStack stack=observed[i];
            var name=guide("add_material");
            if(!stack.isEmpty()) {
                occupied |= 1<<i;
                String tag=ingredientTag(stack);
                name=stack.getHoverName();
                if(!tag.isEmpty()) {
                    var choices=tagPreview(tag);
                    name=RecipeIngredientNames.tag(tag,choices);
                    if(!choices.isEmpty())stack=choices.get(0);
                }
            }
            Component hint=guide("slot",i+1,name);
            if(menu().type==RecipeRegistry.EditorType.SMITHING) {
                String role=switch(i) {case 0 -> "template"; case 1 -> "base"; default -> "addition";};
                hint=NativeRecipeBrowserPage.tr("field."+role).copy().append("\n").append(name);
            }
            if(!stack.isEmpty())hint=hint.copy().append("\n").append(guide("slot_actions"));
            ingredientSlots.get(i).setItem(stack,hint);
        }
        productSlot.setItem(out,out.isEmpty()?guide("select_product"):out.getHoverName().copy().append("\n").append(guide("slot_actions")));
        issue=RecipeRequirements.issue(menu().type,occupied,!out.isEmpty(),quantity,containsInvalidPlaceholder());
        unchanged=savedRecipe!=null && issue.isEmpty() && savedRecipe.equals(currentRecipe(countInput.getIntValue()));
        saveButton.setEnabled(issue.isEmpty() && !unchanged && pendingRecipe==null);
    }

    private StoredRecipe currentRecipe(int count) {
        var inputs=new ArrayList<ItemStack>();
        var modes=new ArrayList<Integer>();
        for(int i=0;i<inputSlots();i++) { inputs.add(menu().inputContainer.getItem(i));modes.add(inputNbtModes[i]); }
        var output=menu().outputContainer.getItem(0).copy();
        if(!output.isEmpty())output.setCount(count);
        return StoredRecipe.of(menu().type.name(),isShapeless,outputUseNbt,inputs,modes,output);
    }

    /** Saved tag materials may use another item as their display carrier on the server. */
    private record StoredRecipe(String type,boolean shapeless,boolean outputData,List<CompoundTag> inputs,
                                List<Integer> modes,CompoundTag output) {
        static StoredRecipe of(String type,boolean shapeless,boolean outputData,List<ItemStack> inputs,List<Integer> modes,ItemStack output) {
            List<CompoundTag> values=inputs.stream().map(stack->{
                String id=ingredientTag(stack);
                if(id.isEmpty())return saveStack(stack);
                var value=new CompoundTag();
                value.putString("ingredient_tag",id);
                return value;
            }).toList();
            return new StoredRecipe(type,shapeless,outputData,values,List.copyOf(modes),saveStack(output));
        }
    }

    /** Confirms the exact row that the server read back from disk, including quantity and item data. */
    public boolean confirmSavedRecords(List<RecipeRecord> records) {
        if(pendingRecipe==null)return true;
        for(var record:records) {
            if(record.invalidConfig || !menu().editUuid.equals(record.uuid))continue;
            var stored=StoredRecipe.of(record.editorType,record.isShapeless,record.outputUseNbt,record.inputs,record.inputModes,record.output);
            if(!pendingRecipe.equals(stored))continue;
            savedRecipe=stored;
            pendingRecipe=null;
            if(isAttached())refreshGuide(true);
            return true;
        }
        return false;
    }

    private Component statusText() {
        if(pendingRecipe!=null)return guide("saving");
        if(!issue.isEmpty())return guide(issue);
        return guide(unchanged?"up_to_date":"ready");
    }

    public boolean rejectFailedSave(Component message) {
        if(pendingRecipe==null || !(message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text))return false;
        if(!java.util.Set.of("gui.contentstudio.recipe.recipehud.err.save_failed_plain","gui.contentstudio.recipe.recipehud.err.invalid_data",
                "gui.contentstudio.recipe.recipehud.err.input_empty","gui.contentstudio.recipe.recipehud.err.output_empty").contains(text.getKey()))return false;
        pendingRecipe=null;
        if(isAttached())refreshGuide(true);
        return true;
    }

    private void handleItemSelectorResult(KineticSelectors.ItemSelection selection, int slotIdx, Container container, boolean allowTag) {
        if(selection==null)return;
        if (selection.isTag()) {
            if (!allowTag) return;
            String tagId = "#" + selection.value();
            var members=tagPreview(tagId);
            ItemStack dummy = members.isEmpty()?new ItemStack(Items.PAPER):members.get(0).copy();
            dummy.setCount(1);
//? if >=1.21 {
/*
            ItemData.updateCustomData(dummy, tag -> tag.putString("kt_tag", tagId));
            dummy.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, KineticI18n.translatable("gui.contentstudio.recipe.recipehud.tooltip.tag_item.colored", Component.literal(tagId)));
*///?} else {
            dummy.getOrCreateTag().putString("kt_tag", tagId);
            dummy.setHoverName(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.tooltip.tag_item.colored", Component.literal(tagId)));
//?}
            container.setItem(slotIdx, dummy);
            return;
        }
        if (!selection.isItem()) {showToast(guide("item_or_tag"));return;}
        ItemStack stack = selection.stack().copy();
        container.setItem(slotIdx, stack.isEmpty() || stack.is(Items.AIR) ? ItemStack.EMPTY : stack);
    }

    // Tag ingredients keep their paper carrier; the slot shows the tag's real items cycling with a # badge instead.
    private final java.util.Map<String,List<ItemStack>> tagPreviews=new java.util.HashMap<>();
    private static String ingredientTag(ItemStack stack) {
        if(stack.isEmpty())return "";
        //? if >=1.21 {
        /*return ItemData.customData(stack).getString("kt_tag");
        *///?} else {
        return stack.hasTag()?stack.getTag().getString("kt_tag"):"";
        //?}
    }
    private List<ItemStack> tagPreview(String id) {
        return tagPreviews.computeIfAbsent(id,key->NativeRecipeStacks.read(new com.google.gson.JsonPrimitive(key)));
    }
    @Override protected void renderForeground(KineticGraphics graphics,int mouseX,int mouseY,float partialTick) {
        graphics.push();
        try {
            graphics.raise(1);
            for(var slot:menu().slots) {
                if(slot.container!=menu().inputContainer)continue;
                String id=ingredientTag(slot.getItem());if(id.isEmpty())continue;
                var frame=NativeRecipeStacks.frame(tagPreview(id),System.currentTimeMillis());
                if(frame.isEmpty())continue;
                int x=leftPos()+slot.x-1,y=topPos()+slot.y-1;
                RecipeSlots.draw(graphics,x,y,18);
                graphics.item(frame,x+1,y+1);
                RecipeSlots.tagMarker(graphics,x,y,18,slot.getItem().getCount());
            }
        }finally{graphics.pop();}
    }

    private boolean isInvalidPlaceholder(ItemStack stack) {
        return stack != null
                && !stack.isEmpty()
//? if >=1.21 {
/*
                && ItemData.customData(stack).getBoolean("contentstudio_invalid_placeholder");
*///?} else {
                && stack.getTag() != null
                && stack.getTag().getBoolean("contentstudio_invalid_placeholder");
//?}
    }

    private boolean containsInvalidPlaceholder() {
        if (isInvalidPlaceholder(menu().outputContainer.getItem(0))) {
            return true;
        }
        int inputCount = menu().type == RecipeRegistry.EditorType.CRAFTING
                ? 9
                : (menu().type == RecipeRegistry.EditorType.SMITHING ? 3 : 1);
        for (int i = 0; i < inputCount; i++) {
            if (isInvalidPlaceholder(menu().inputContainer.getItem(i))) {
                return true;
            }
        }
        return false;
    }

    private void openItemSelectorForSlot(int slotIdx, Container container, boolean allowTag) {
        if(allowTag)KineticSelectors.openItemSelector(selection->handleItemSelectorResult(selection,slotIdx,container,true));
        else KineticSelectors.openItemSelectorWithOptions(KineticSelectors.ItemSelectorOptions.itemsOnly(null,List.of(),stack->!stack.isEmpty()),
                selection->handleItemSelectorResult(selection,slotIdx,container,false));
    }

    private List<KineticOverlays.MenuItem> slotMenu(int slotIdx,Container container) {
        return List.of(KineticOverlays.MenuItem.action(guide("choose_item"),()->openItemSelectorForSlot(slotIdx,container,container==menu().inputContainer)),
                KineticOverlays.MenuItem.danger(guide("remove_item"),()->container.setItem(slotIdx,ItemStack.EMPTY)));
    }

    @Override
    protected boolean onMouseClickCapture(MouseInput input) {
        // 原 containerMouseClicked 在槽位与控件之前处理 / The old containerMouseClicked ran before slots and controls.
        double mouseX = input.x();
        double mouseY = input.y();
        if(input.isRight()) {
            for(int i=0;i<ingredientSlots.size();i++) {
                if(ingredientSlots.get(i).contains(mouseX,mouseY) && !menu().inputContainer.getItem(i).isEmpty()) {
                    openContextMenu(mouseX,mouseY,slotMenu(i,menu().inputContainer),180);
                    return true;
                }
            }
            if(productSlot!=null && productSlot.contains(mouseX,mouseY) && !menu().outputContainer.getItem(0).isEmpty()) {
                openContextMenu(mouseX,mouseY,slotMenu(0,menu().outputContainer),180);
                return true;
            }
        }
        Slot hoveredSlot = hoveredSlot();
        boolean editableSlot = hoveredSlot != null && (hoveredSlot.container == menu().inputContainer
                || hoveredSlot.container == menu().outputContainer);
        if(input.isRight() && editableSlot && hoveredSlot.hasItem() && menu().getCarried().isEmpty()
                && (KineticClientRuntime.shiftModifierDown() || !ingredientTag(hoveredSlot.getItem()).isEmpty())) {
            openContextMenu(mouseX,mouseY,slotMenu(hoveredSlot.getContainerSlot(),hoveredSlot.container),180);
            return true;
        }
        if (countInput != null) {
            if (countInput.contains(mouseX, mouseY)) {
                focus(countInput);
            } else {
                blur(countInput);
            }
        }

        if (input.isLeft()
                && hoveredSlot != null
                && isInvalidPlaceholder(hoveredSlot.getItem())
                && menu().getCarried().isEmpty()) {
            if (editableSlot) {
                int slotIdx = hoveredSlot.getContainerSlot();
                Container container = hoveredSlot.container;
                boolean isInput = container == menu().inputContainer;
                openItemSelectorForSlot(slotIdx, container, isInput);
                return true;
            }
        }

        // Shift+左键有物品：直接召唤全屏统一 NBT 编辑器
        if (input.isLeft() && KineticClientRuntime.shiftModifierDown() && hoveredSlot != null && hoveredSlot.hasItem() && menu().getCarried().isEmpty()) {
            if (editableSlot) {
                int slotIdx = hoveredSlot.getContainerSlot();
                Container container = hoveredSlot.container;
                ItemStack stack = hoveredSlot.getItem();
//? if >=1.21 {
/*
                String components = ItemData.format(stack);
                String itemId = dev.xyat.kineticcore.api.registry.KineticRegistries.items().id(stack.getItem()).toString();
                if (isAttached()) {
                    ItemData.edit(itemId, components, saved -> {
                        try {
                            ItemStack updated = ItemData.compile(itemId, saved);
                            updated.setCount(stack.getCount());
                            container.setItem(slotIdx, updated);
                            refreshGuide(true);
                            showToast("msg.contentstudio.recipe.saved");
                        } catch (IllegalArgumentException ignored) {
                        }
                    });
                }
*///?} else {
                String initNbt = (stack.hasTag() && stack.getTag() != null) ? stack.getTag().toString() : "";

                if (isAttached()) {
                    KineticSelectors.openNbtEditor(initNbt, (savedNbt) -> {
                        try {
                            if (savedNbt == null || savedNbt.trim().isEmpty() || savedNbt.trim().equals("{}")) {
                                stack.setTag(null);
                            } else {
                                stack.setTag(net.minecraft.nbt.TagParser.parseTag(savedNbt));
                            }
                            container.setItem(slotIdx, stack);
                            refreshGuide(true);
                            showToast("msg.contentstudio.recipe.saved");
                        } catch (Exception ignored) {
                        }
                    });
                }

//?}
                return true;
            }
        }

        if (input.isLeft() && editableSlot && menu().getCarried().isEmpty()) {
            openItemSelectorForSlot(hoveredSlot.getContainerSlot(),hoveredSlot.container,hoveredSlot.container==menu().inputContainer);
            return true;
        }

        // 右键输入槽有物品：切换NBT匹配模式（tag物品不可切换）
        if (input.isRight() && hoveredSlot != null && hoveredSlot.hasItem()) {
            if (hoveredSlot.container == menu().inputContainer) {
                int slotIdx = hoveredSlot.getContainerSlot();
                ItemStack stack = hoveredSlot.getItem();
//? if >=1.21 {
/*
                if (ItemData.customData(stack).contains("kt_tag")) return true;
*///?} else {
                if (stack.getTag() != null && stack.hasTag() && stack.getTag().contains("kt_tag")) return true;
//?}
                inputNbtModes[slotIdx] = (inputNbtModes[slotIdx] + 1) % 3;
                refreshGuide(true);
                return true;
            } else if (hoveredSlot.container == menu().outputContainer) {
                if (menu().type != RecipeRegistry.EditorType.SMITHING) outputUseNbt = !outputUseNbt;
                refreshGuide(true);
                return true;
            }
        }

        return false;
    }

    // 原 getTooltipFromContainerItem 覆写：仅供本页自绘提示使用；首行取物品原版提示首行（名称）
    // Former getTooltipFromContainerItem override: only used by this page's own tooltip; the first line is the item's
    // vanilla tooltip first line (its name).
    /** Says whether an editor slot is an input (material) or the output (result), as in the third-party editor. */
    private static Component slotRole(boolean output) {
        return KineticI18n.translatable(output ? "gui.contentstudio.recipe.native.slot_role.output" : "gui.contentstudio.recipe.native.slot_role.input").copy()
                .withStyle(output ? net.minecraft.ChatFormatting.GOLD : net.minecraft.ChatFormatting.AQUA);
    }

    private List<Component> editorSlotTooltip(ItemStack stack, Slot hoveredSlot) {
//? if >=1.21 {
/*
        List<Component> original = stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(KineticClientRuntime.currentLevel()), KineticClientRuntime.localPlayer(), TooltipFlag.NORMAL);
*///?} else {
        List<Component> original = stack.getTooltipLines(KineticClientRuntime.localPlayer(), TooltipFlag.NORMAL);
//?}
        if (isInvalidPlaceholder(stack)) {
            List<Component> invalidTooltip = new ArrayList<>();
            invalidTooltip.add(stack.getHoverName());
            invalidTooltip.add(Component.empty());
            invalidTooltip.add(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.tooltip.invalid_placeholder_replace.colored"));
            return invalidTooltip;
        }
        if (hoveredSlot != null && hoveredSlot.getItem() == stack
                && (hoveredSlot.container == menu().inputContainer || hoveredSlot.container == menu().outputContainer)) {
            List<Component> cleaned = new ArrayList<>();
            if (!original.isEmpty()) cleaned.add(original.get(0));
            cleaned.add(slotRole(hoveredSlot.container == menu().outputContainer));
            cleaned.add(Component.empty());
            if (hoveredSlot.container == menu().inputContainer) {
//? if >=1.21 {
/*
                if (ItemData.customData(stack).contains("kt_tag")) {
*///?} else {
                if (stack.getTag() != null && stack.hasTag() && stack.getTag().contains("kt_tag")) {
//?}
                    String tag=ingredientTag(stack);
                    cleaned.add(RecipeIngredientNames.tag(tag,tagPreview(tag)));
                    cleaned.add(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.tooltip.lclick_remove.tag.colored"));
                    return cleaned;
                }
                int mode = inputNbtModes[hoveredSlot.getContainerSlot()];
                Component statusPrefix = KineticI18n.translatable("gui.contentstudio.recipe.recipehud.status.nbt.colored");
                if (mode == 1) {
                    cleaned.add(statusPrefix.copy().append(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.mode.weak.colored")));
                    cleaned.add(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.mode.weak.desc.colored"));
                } else if (mode == 2) {
                    cleaned.add(statusPrefix.copy().append(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.mode.strong.colored")));
                    cleaned.add(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.mode.strong.desc.colored"));
                } else {
                    cleaned.add(statusPrefix.copy().append(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.mode.none.colored")));
                    cleaned.add(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.mode.none.desc.colored"));
                }
                cleaned.add(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.tooltip.rclick_toggle.colored"));
            } else {
                Component statusPrefix = KineticI18n.translatable("gui.contentstudio.recipe.recipehud.status.nbt_output.colored");
                if (menu().type == RecipeRegistry.EditorType.SMITHING) {
                    cleaned.add(statusPrefix.copy().append(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.mode.off.colored")));
                    cleaned.add(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.mode.none.desc.colored"));
                } else {
                    cleaned.add(statusPrefix.copy().append(KineticI18n.translatable(outputUseNbt ? "gui.contentstudio.recipe.recipehud.mode.on.colored" : "gui.contentstudio.recipe.recipehud.mode.off.colored")));
                    cleaned.add(KineticI18n.translatable(outputUseNbt ? "gui.contentstudio.recipe.recipehud.mode.on.desc.colored" : "gui.contentstudio.recipe.recipehud.mode.off.desc.colored"));
                    cleaned.add(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.tooltip.rclick_toggle.colored"));
                }
            }
            cleaned.add(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.tooltip.shift_edit_nbt.colored"));
            cleaned.add(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.tooltip.lclick_remove.slot.colored"));
            return cleaned;
        }
        return null;
    }

    private void handleSave() {
        refreshGuide(true);
        if(!saveButton.isEnabled()){showToast(statusText());return;}
        ItemStack originalOut = menu().outputContainer.getItem(0);
        int count = countInput.getIntValue();
        ItemStack outStack = originalOut.copy();
        outStack.setCount(count);
        List<ItemStack> inputs = new ArrayList<>();
        List<Integer> modes = new ArrayList<>();
        int inputCount = inputSlots();
        for (int i = 0; i < inputCount; i++) {
            inputs.add(menu().inputContainer.getItem(i));
            modes.add(inputNbtModes[i]);
        }
        String uuidToSend = menu().editUuid == null ? "" : menu().editUuid;
        pendingRecipe=StoredRecipe.of(menu().type.name(),isShapeless,outputUseNbt,inputs,modes,outStack);
        retryAt=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
        dev.xyat.contentstudio.recipe.network.RecipeNetworkClient.trackSave(this);
        refreshGuide(true);
        RecipeNetwork.sendRecipeChange(new RecipeChangePacket(uuidToSend, menu().editConfigIndex, menu().type.name(), isShapeless, modes, menu().type != RecipeRegistry.EditorType.SMITHING && outputUseNbt, 0, inputs, outStack));
        RecipeEditSessionState.markPendingRecipeApply();
        draftCountText = countInput.textValue();
        commitDraft();
        showToast("gui.contentstudio.recipe.recipehud.msg.saving_only");
    }

    private void returnFromRecipeEditor() {
        close();
    }

    @Override
    protected boolean onCloseRequested() {
        RecipeEditSessionState.applyPendingAndClear();
        if (RecipePreviewState.returnToPreview && KineticClientRuntime.localPlayer() != null) {
            RecipeNetwork.requestRecipeRecords();
        }
        return false;
    }

    @Override
    protected void renderContainerBackground(KineticGraphics g, int mouseX, int mouseY, float partialTick) {
        KineticTheme.canvasBackground(g,width(),height());
        int left=leftCard(),right=rightCard(),top=cardTop();
        var palette=KineticTheme.current();
        g.scrollingText(menu().type.getTitle(),77,15,width()-200,palette.text(),false);
        KineticTheme.separator(g,12,36,width()-24);
        g.scrollingText(statusText(),left,45,width()-2*left,palette.text(),false);
        boolean crafting=menu().type==RecipeRegistry.EditorType.CRAFTING;
        KineticTheme.panel(g,left,top,SIDE_WIDTH,crafting?104:62);
        KineticTheme.panel(g,right,top,SIDE_WIDTH,crafting?152:106);
        g.scrollingText(guide("materials",Integer.bitCount(occupied)),left+12,top+12,SIDE_WIDTH-24,palette.text(),false);
        g.scrollingText(guide("product"),right+12,top+12,SIDE_WIDTH-24,palette.text(),false);
        g.scrollingText(guide("quantity"),right+12,top+63,SIDE_WIDTH-24,palette.mutedText(),false);
        if(crafting)g.scrollingText(guide("layout"),right+12,top+109,SIDE_WIDTH-24,palette.mutedText(),false);
        g.scrollingText(guide("preview"),leftPos(),topPos()-15,imageWidth(),palette.mutedText(),false);
        KineticTexture t = switch (menu().type) {
            case CRAFTING -> CRAFTING_BG;
            case SMITHING -> SMITHING_BG;
            case STONECUTTER -> STONECUTTER_BG;
            default -> FURNACE_BG;
        };
        g.texture(t, leftPos(), topPos(), 0, 0, imageWidth(), imageHeight());
    }

    /**
     * 原 requestContainerTooltips 为空、提示在 renderScreenOverlay 中按屏幕坐标请求；此处在提示阶段按页面坐标显示同样内容。
     * The old requestContainerTooltips was empty and tooltips were requested in renderScreenOverlay at screen
     * coordinates; the same content is shown here in the tooltip pass.
     */
    @Override
    protected void renderTooltips(int mouseX, int mouseY) {
        if (saveButton != null && saveButton.contains(mouseX, mouseY)) {
            showTooltip(List.of(statusText()));
            return;
        }

        if (countInput != null && countInput.contains(mouseX, mouseY)) {
            showTooltip(List.of(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.tooltip.count_input")));
            return;
        }

        Slot hoveredSlot = hoveredSlot();
        if (hoveredSlot == null || !menu().getCarried().isEmpty()) {
            return;
        }

        if (hoveredSlot.hasItem()) {
            ItemStack stack = hoveredSlot.getItem();
            String tag = ingredientTag(stack);
            ItemStack shown = tag.isEmpty() ? stack : NativeRecipeStacks.frame(tagPreview(tag), System.currentTimeMillis());
            if (isInvalidPlaceholder(stack) || shown.isEmpty()) {
                List<Component> custom = editorSlotTooltip(stack, hoveredSlot);
                if (custom != null) showTooltip(custom);
            } else {
                List<Component> custom = editorSlotTooltip(stack, hoveredSlot);
                showItemTooltip(shown, custom == null || custom.size() < 2 ? List.of() : custom.subList(1, custom.size()));
            }
            return;
        }

        if (hoveredSlot.container != menu().inputContainer
                && hoveredSlot.container != menu().outputContainer) {
            return;
        }

        List<Component> tooltip = new ArrayList<>();
        tooltip.add(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.tooltip.empty_slot_title.colored"));
        tooltip.add(slotRole(hoveredSlot.container == menu().outputContainer));
        tooltip.add(KineticI18n.translatable("gui.contentstudio.recipe.recipehud.tooltip.lclick_search.colored"));
        showTooltip(tooltip);
    }
}
