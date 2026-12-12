package dev.xyat.contentstudio.recipe.client.gui;

import dev.xyat.kineticcore.api.client.gui.page.KineticPage;
import dev.xyat.kineticcore.api.client.gui.render.KineticGraphics;
import dev.xyat.kineticcore.api.client.gui.theme.KineticTheme;
import dev.xyat.kineticcore.api.client.gui.ui.KineticUi;
import dev.xyat.kineticcore.api.client.gui.widget.KineticButton;
import dev.xyat.kineticcore.api.client.search.KineticSearch;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import java.util.function.Consumer;

import static dev.xyat.contentstudio.recipe.client.gui.TaczRecipeEditorPage.label;

/** Searchable real pack variants; only the visible page instantiates native item previews. */
final class TaczProductPage extends KineticPage {
    private static final List<String> KINDS=List.of("gun","ammo","attachment");
    private static final int COLUMNS=18, PAGE_SIZE=COLUMNS*3;
    private final Map<String,List<TaczRecipeCatalog.Product>> catalog=new HashMap<>();
    private final Map<TaczRecipeCatalog.Product,ItemStack> icons=new LinkedHashMap<>(32,0.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<TaczRecipeCatalog.Product,ItemStack> eldest) {
            return size()>PAGE_SIZE*2;
        }
    };
    private final Consumer<TaczRecipeCatalog.Product> onPick;
    private final Runnable otherItems;
    private final List<RecipeItemChoice> rows=new ArrayList<>();
    private KineticButton previous,next;
    private List<TaczRecipeCatalog.Product> shown=List.of();
    private String kind,query="";
    private int page;

    TaczProductPage(String initialKind,Consumer<TaczRecipeCatalog.Product> onPick,Runnable otherItems) {
        super(label("choose_product"));
        setPausesGame(false);
        kind=KINDS.contains(initialKind)?initialKind:"gun";
        this.onPick=onPick;
        this.otherItems=otherItems;
    }

    @Override protected void build(KineticUi ui) {
        rows.clear();
        ui.button(12,8,48).text(NativeRecipeBrowserPage.tr("back")).onClick(this::close).build();
        ui.textField(18,44,294).value(query).placeholder(label("search")).maxLength(120)
                .onChange(value->{query=value;page=0;filter();}).build();
        for(int i=0;i<KINDS.size();i++) {
            String value=KINDS.get(i);
            ui.button(18+i*92,74,88).text(label(value)).enabled(!value.equals(kind))
                    .onClick(()->{kind=value;page=0;rebuild();}).build();
        }
        ui.button(500,44,120).text(label("other")).onClick(()->{close();otherItems.run();}).build();
        for(int i=0;i<PAGE_SIZE;i++) {
            int slot=i;
            var cell=new RecipeItemChoice(34+i%COLUMNS*32,108+i/COLUMNS*28,ItemStack.EMPTY,null,()->pick(slot));
            ui.add(cell);
            rows.add(cell);
        }
        previous=ui.button(232,205,46).text(Component.literal("<")).onClick(()->{page--;updateRows();}).build();
        next=ui.button(362,205,46).text(Component.literal(">")).onClick(()->{page++;updateRows();}).build();
        filter();
    }

    private void pick(int slot) {
        int index=page*PAGE_SIZE+slot;
        if(index>=shown.size())return;
        var product=shown.get(index);
        close();
        onPick.accept(product);
    }

    private void filter() {
        shown=catalog.computeIfAbsent(kind,TaczRecipeCatalog::products).stream()
                .filter(p->query.isBlank() || KineticSearch.match(p.name().getString()+" "+p.id(),query)).toList();
        if(rows.size()==PAGE_SIZE)updateRows();
    }

    private void updateRows() {
        page=Math.max(0,Math.min(page,Math.max(0,(shown.size()-1)/PAGE_SIZE)));
        for(int i=0;i<rows.size();i++) {
            int index=page*PAGE_SIZE+i;
            var row=rows.get(i);
            row.setControlVisible(index<shown.size());
            row.setEnabled(index<shown.size());
            if(index>=shown.size())continue;
            var p=shown.get(index);
            row.setItem(icons.computeIfAbsent(p,TaczRecipeCatalog.Product::preview),p.name().copy().append("\n").append(p.id()));
        }
        previous.setControlVisible(shown.size()>PAGE_SIZE);
        next.setControlVisible(shown.size()>PAGE_SIZE);
        previous.setEnabled(page>0);
        next.setEnabled((page+1)*PAGE_SIZE<shown.size());
    }

    @Override protected void renderBackground(KineticGraphics g,int mx,int my,float pt) {
        KineticTheme.canvasBackground(g,width(),height());
        var colors=KineticTheme.current();
        g.scrollingTextCentered(title(),width()/2,14,470,colors.text(),false);
        KineticTheme.panel(g,10,36,620,157);
        if(shown.isEmpty())g.scrollingTextCentered(label("no_products"),320,139,540,colors.mutedText(),false);
        if(shown.size()>PAGE_SIZE)g.scrollingTextCentered(Component.literal((page+1)+" / "+((shown.size()+PAGE_SIZE-1)/PAGE_SIZE)),
                320,211,70,colors.mutedText(),false);
    }
}
