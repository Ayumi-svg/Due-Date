package dev.namisan.duedate.client.ui;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Chunky button that lifts on hover and does a quick squash when pressed. */
public class CozyButton extends AbstractButton {
    public enum Style {
        WOOD(Cozy.WOOD_HI, 0xFFD69466, Cozy.WOOD_LO, Cozy.TEXT_LIGHT, true),
        GOLD(Cozy.GOLD, Cozy.GOLD_HI, Cozy.GOLD_LO, Cozy.TEXT, false),
        STEEL(Cozy.STEEL, Cozy.STEEL_HI, Cozy.STEEL_LO, Cozy.TEXT_LIGHT, true),
        GREEN(Cozy.GREEN, Cozy.GREEN_HI, Cozy.GREEN_LO, Cozy.TEXT_LIGHT, true),
        RED(Cozy.RED, Cozy.RED_HI, Cozy.RED_LO, Cozy.TEXT_LIGHT, true),
        CREAM(Cozy.CREAM, Cozy.CREAM_HI, Cozy.CREAM_LO, Cozy.TEXT, false),
        TAB(Cozy.WOOD_LO, Cozy.WOOD, Cozy.WOOD_DEEP, Cozy.CREAM_LO, true);
        final int fill, hi, lo, text; final boolean shadow;
        Style(int f, int h, int l, int t, boolean s) { fill = f; hi = h; lo = l; text = t; shadow = s; }
    }

    private final Runnable action;
    public Style style;
    public ItemStack icon = ItemStack.EMPTY;
    int iconGap=2;
    // Keep the press alive when a packet or a tab switch rebuilds this widget.
    private static java.lang.ref.WeakReference<Object> pressedScreen = new java.lang.ref.WeakReference<>(null);
    private static int pressX, pressY, pressW, pressH;
    private static long pressedAt = -1000;
    public boolean selected;

    public CozyButton(int x, int y, int w, int h, Component label, Style style, Runnable action) {
        super(x, y, w, h, label);
        this.style = style;
        this.action = action;
    }

    public CozyButton icon(ItemStack s) { icon = s; return this; }

    @Override
    public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { UiPops.press(); }

    @Override
    public void onPress() {
        pressedScreen = new java.lang.ref.WeakReference<>(Minecraft.getInstance().screen);
        pressX=getX(); pressY=getY(); pressW=width; pressH=height;
        pressedAt = Util.getMillis();
        action.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        Font font = Minecraft.getInstance().font;
        Style s = active ? style : null;
        int fill = s != null ? s.fill : Cozy.GREY, hi = s != null ? s.hi : Cozy.GREY_HI, lo = s != null ? s.lo : Cozy.GREY_LO;
        int txt = s != null ? s.text : 0xFFF1E8DE;
        if (selected) { fill = Cozy.WOOD; hi = Cozy.WOOD_HI; lo = Cozy.WOOD_LO; txt = Cozy.TEXT_LIGHT; }
        UiPops.hover(getX(),getY(),active && isHovered());
        boolean hover = active && isHoveredOrFocused();
        boolean pressed = pressedScreen.get()==Minecraft.getInstance().screen
            && getX()==pressX && getY()==pressY && width==pressW && height==pressH;
        float t = pressed ? (Util.getMillis()-pressedAt)/330f : 1;
        float squash = t>=1 ? 0 : t<0.22f ? (float)Math.sin(t*Math.PI/0.44)
            : (float)(Math.cos((t-.22)*Math.PI*4.5)*Math.pow((1-t)/.78,2));
        int lift = hover && t >= 1 ? 1 : 0;
        int x = getX(), y = getY() - lift, w = width, h = height;

        g.pose().pushPose();
        float cx = x + w / 2f, cy = y + h;
        g.pose().translate(cx, cy, 0);
        g.pose().scale(1 + Math.min(.09f, 2f/w) * squash, 1 - .21f * squash, 1);
        g.pose().translate(-cx, -cy, 0);

        Cozy.round(g, x, y + 1 + lift, w, h, 0x30000000);
        Cozy.round(g, x, y, w, h, Cozy.OUT);
        Cozy.round(g, x + 1, y + 1, w - 2, h - 2, lo);
        Cozy.round(g, x + 1, y + 1, w - 2, h - 4, hover ? Cozy.blend(fill, hi, 0.35f) : fill);
        g.fill(x + 3, y + 2, x + w - 3, y + 3, hi);

        // Keep item sprites square while the button shell compresses.
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().translate(0, Math.round(squash * 1.5f), 0);
        int textW = font.width(getMessage());
        int iconW = icon.isEmpty() ? 0 : textW==0 ? 14 : 12+iconGap;
        if(textW+iconW>w-5 && textW>0) iconW=0;
        float fit=Math.min(1f,(w-4f)/Math.max(1,textW+iconW));
        g.pose().translate(cx, y+h/2f,0);
        g.pose().scale(fit,fit,1);
        g.pose().translate(-cx,-y-h/2f,0);
        int tx = x + (w - textW - iconW) / 2 + iconW;
        int ty = y + (h - 3) / 2 - 3;
        if (iconW>0) {
            g.pose().pushPose();
            int size = textW == 0 ? 14 : 12;
            g.pose().translate(textW==0 ? x+(w-size)/2f : tx-iconW, y+(h-size-2)/2f, 0);
            g.pose().scale(size/16f, size/16f, size/16f);
            g.renderItem(icon, 0, 0);
            g.pose().popPose();
        }
        if (s != null && s.shadow) g.drawString(font, getMessage(), tx + 1, ty + 1, Cozy.darken(lo, 0.25f), false);
        g.drawString(font, getMessage(), tx, ty, txt, false);
        g.pose().popPose();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
}
