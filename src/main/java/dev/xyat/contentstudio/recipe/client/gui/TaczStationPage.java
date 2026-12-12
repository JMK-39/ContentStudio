package dev.xyat.contentstudio.recipe.client.gui;

import dev.xyat.kineticcore.api.client.gui.page.KineticPage;
import dev.xyat.kineticcore.api.client.gui.render.KineticGraphics;
import dev.xyat.kineticcore.api.client.gui.theme.KineticTheme;
import dev.xyat.kineticcore.api.client.gui.ui.KineticUi;
import dev.xyat.kineticcore.api.client.gui.widget.list.SelectionItem;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.util.function.Consumer;
import static dev.xyat.contentstudio.recipe.client.gui.TaczRecipeEditorPage.label;

/** Shows the actual tabs accepted by each loaded gun pack's recipe filter. A group may reach several benches. */
final class TaczStationPage extends KineticPage {
    private final List<TaczRecipeCatalog.Bench> benches;
    private final String current;
    private final Consumer<String> choose;
    private final Runnable advanced;
    private final boolean filtersPresent;
    TaczStationPage(List<TaczRecipeCatalog.Bench> benches,String current,Consumer<String> choose,Runnable advanced) {
        super(label("choose_group"));
        setPausesGame(false);
        this.benches=benches.stream().sorted(Comparator.comparing((TaczRecipeCatalog.Bench bench)->!bench.accepts() || bench.tabs().isEmpty())
                .thenComparing(bench->!bench.shows(current))).toList();
        this.current=current;
        this.choose=choose;
        this.advanced=advanced;
        filtersPresent=benches.stream().anyMatch(bench->!bench.accepts());
    }
    @Override protected void build(KineticUi ui) {
        ui.button(12,8,48).text(NativeRecipeBrowserPage.tr("back")).onClick(this::close).build();
        ui.button(20,66,148).text(label("auto_group")).onClick(()->select("")).build();
        if(filtersPresent)ui.button(515,66,104).text(NativeRecipeBrowserPage.tr("advanced")).onClick(()->{close();advanced.run();}).build();
        var rows=new ArrayList<SelectionItem>();
        var groups=new ArrayList<String>();
        for(var bench:benches) {
            if(!bench.accepts() || bench.tabs().isEmpty()) {
                rows.add(new SelectionItem(bench.name(),label(bench.accepts()?"no_tabs":"filter_excludes"),null,false,false));
                groups.add("");
            } else for(var tab:bench.tabs()) {
                rows.add(new SelectionItem(tab.name(),bench.name(),null,true,false));
                groups.add(tab.id());
            }
        }
        var list=ui.selectionList(20,95,600,230,rows).textRows()
                .onSelect(index->{if(index>=0 && index<groups.size() && !groups.get(index).isEmpty())select(groups.get(index));}).build();
        if(!current.isBlank())list.setSelectedIndex(groups.indexOf(current));
    }
    private void select(String group) { close();choose.accept(group); }

    @Override protected void renderBackground(KineticGraphics g,int mx,int my,float pt) {
        KineticTheme.canvasBackground(g,width(),height());
        var colors=KineticTheme.current();
        g.scrollingTextCentered(title(),width()/2,14,500,colors.text(),false);
        KineticTheme.panel(g,10,36,620,299);
        g.scrollingText(label(filtersPresent?"station_filter_guide":"group_hint"),20,47,595,colors.mutedText(),false);
    }
}
