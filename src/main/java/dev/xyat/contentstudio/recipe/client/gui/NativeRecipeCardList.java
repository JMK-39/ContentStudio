package dev.xyat.contentstudio.recipe.client.gui;

import dev.xyat.kineticcore.api.client.gui.input.*;
import dev.xyat.kineticcore.api.client.gui.render.KineticGraphics;
import dev.xyat.kineticcore.api.client.gui.scroll.KineticScrollController;
import dev.xyat.kineticcore.api.client.gui.theme.KineticTheme;
import dev.xyat.kineticcore.api.client.gui.widget.KineticCustomControl;
import dev.xyat.kineticcore.api.client.gui.widget.list.ItemSelectionItem;
import dev.xyat.kineticcore.api.client.input.KineticKeyBindings.Key;
import net.minecraft.network.chat.Component;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** Displays only the current viewport. Large recipe packs do not need a widget or decoded item per recipe. */
final class NativeRecipeCardList extends KineticCustomControl {
    private static final int COLUMNS=3, PITCH=34, GAP=3, BAR=8;
    private final KineticScrollController scroll=new KineticScrollController();
    private final IntFunction<ItemSelectionItem> entry;
    private final IntConsumer open;
    private int count,selected=-1,pendingOffset=-1;

    NativeRecipeCardList(int x,int y,int width,int height,int count,int offset,IntFunction<ItemSelectionItem> entry,IntConsumer open) {
        super(x,y,width,height);
        this.entry=entry;
        this.open=open;
        setCount(count);
        setScrollOffset(offset);
        scroll.bindSelection(()->selected,index->index/COLUMNS-controlHeight()/PITCH/2);
    }
    int scrollOffset() {return scroll.offset();}
    int restoreOffset() {return pendingOffset<0?scroll.offset():pendingOffset;}
    void setScrollOffset(int offset) {
        pendingOffset=offset>scroll.maxOffset()?offset:-1;
        if(scroll.offset()!=Math.min(offset,scroll.maxOffset()))scroll.setOffset(offset);
    }
    void setCount(int next) {
        int desired=restoreOffset();
        count=next;
        selected=Math.min(selected,count-1);
        scroll.updateContent(Math.max(0,((count+COLUMNS-1)/COLUMNS)*PITCH-GAP),controlHeight(),PITCH);
        setScrollOffset(desired);
    }
    void endBatch() {pendingOffset=-1;}
    private int cellPitch() {return (controlWidth()-BAR)/COLUMNS;}
    int itemAt(double mx,double my) {
        int px=(int)Math.floor(mx-controlX()),py=(int)Math.floor(my-controlY());
        if(px<0||py<0||py>=controlHeight()||px>=cellPitch()*COLUMNS)return -1;
        int localY=py+scroll.visualShift(PITCH);
        if(px%cellPitch()>=cellPitch()-GAP||localY%PITCH>=PITCH-GAP)return -1;
        int index=(scroll.smoothIndexOffset()+localY/PITCH)*COLUMNS+px/cellPitch();
        return index<count?index:-1;
    }
    @Override protected void render(KineticGraphics g,int mx,int my,float partialTick) {
        int x=controlX(),y=controlY(),h=controlHeight(),pitch=cellPitch(),hovered=itemAt(mx,my);
        setTooltip(hovered<0?null:entry.apply(hovered).tooltip());
        int first=scroll.smoothIndexOffset(),shift=scroll.visualShift(PITCH);
        g.scissor(x,y,x+COLUMNS*pitch,y+h);
        try {
            for(int row=first,top=y-shift;row*COLUMNS<count && top<y+h;row++,top+=PITCH) {
                for(int col=0;col<COLUMNS && row*COLUMNS+col<count;col++) {
                    int i=row*COLUMNS+col,left=x+col*pitch;
                    var recipe=entry.apply(i);
                    KineticTheme.button(g,left,top,pitch-GAP,PITCH-GAP,Component.empty(),i==hovered,true,i==selected);
                    KineticTheme.itemSlot(g,left+4,top+6,RecipeItemChoice.SIZE,false);
                    KineticTheme.item(g,recipe.stack(),left+4,top+6,RecipeItemChoice.SIZE,1f,false);
                    g.scrollingText(recipe.label(),left+27,top+4,pitch-34,KineticTheme.current().text(),false);
                    g.scrollingText(recipe.secondaryLabel(),left+27,top+17,pitch-34,KineticTheme.current().mutedText(),false);
                }
            }
        } finally {g.endScissor();}
        scroll.render(g,mx,my,x+controlWidth()-4,y,4,h,16);
    }
    @Override protected boolean onMouseClick(MouseInput e) {
        if(scroll.beginDrag(e.x(),e.y(),e.button(),controlX()+controlWidth()-4,controlY(),4,controlHeight(),16,2)) {pendingOffset=-1;return true;}
        int i=itemAt(e.x(),e.y());
        if(i<0||!e.isLeft())return false;
        selected=i;playClickSound();open.accept(i);return true;
    }
    @Override protected boolean onMouseScroll(ScrollInput e) {pendingOffset=-1;return scroll.scroll(e.deltaY());}
    @Override protected boolean onMouseDrag(MouseDragInput e) {return scroll.drag(e.y(),controlY(),controlHeight(),16);}
    @Override protected boolean onMouseRelease(MouseInput e) {return scroll.release(e.button());}
    @Override protected boolean isFocusable() {return true;}
    @Override protected boolean onKeyPress(KeyInput e) {
        if(count==0)return false;
        int step=e.is(Key.RIGHT)?1:e.is(Key.LEFT)?-1:e.is(Key.DOWN)?COLUMNS:e.is(Key.UP)?-COLUMNS:0;
        if(e.isEnter()||e.is(Key.SPACE)) {selected=Math.max(0,selected);open.accept(selected);return true;}
        if(step==0)return false;
        pendingOffset=-1;
        selected=selected<0?Math.min(count-1,scroll.offset()*COLUMNS):Math.max(0,Math.min(count-1,selected+step));
        int row=selected/COLUMNS,visible=Math.max(1,controlHeight()/PITCH);
        if(row<scroll.offset())scroll.setOffset(row);
        else if(row>=scroll.offset()+visible)scroll.setOffset(row-visible+1);
        return true;
    }
    @Override protected Component narration() {
        return selected>=0?entry.apply(selected).tooltip():NativeRecipeBrowserPage.tr("title");
    }
}
