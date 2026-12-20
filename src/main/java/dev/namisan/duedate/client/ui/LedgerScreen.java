package dev.namisan.duedate.client.ui;

import dev.namisan.duedate.DueData;
import dev.namisan.duedate.Restart;
import dev.namisan.duedate.client.DueClientState;
import dev.namisan.duedate.net.DueNet;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/** The bill book: this bill, past bills, and the rules (set up / change by the host or ops). */
public class LedgerScreen extends Screen {
    static final int W = 300, H = 222;
    private int tab;
    private boolean display, records;
    private long openedAt, tabAt;
    private int x0, y0;

    public LedgerScreen() {
        super(Component.literal("Due Date"));
    }

    private CompoundTag d() { return DueClientState.data == null ? new CompoundTag() : DueClientState.data; }

    private void send(int action, int arg) { PacketDistributor.sendToServer(new DueNet.Action(action, arg)); }

    private void set(int field, int delta) { send(DueNet.SET, field * 1000 + delta + 500); }

    public void refresh() { rebuild(); }

    public void showDisplay(boolean b) { display = b; rebuild(); }

    public void setTab(int t) { tab = t; tabAt = 0; rebuild(); }

    @Override
    protected void init() {
        if (openedAt == 0) {
            openedAt = Util.getMillis();
            if (!d().getBoolean("Started")) tab = 3;
        }
        rebuild();
    }

    private void rebuild() {
        clearWidgets();
        x0 = (width - W) / 2;
        y0 = (height - H) / 2;
        // display settings (per player): gear in the header
        CozyButton gear = new CozyButton(x0 + W - 30, y0 + 8, 20, 18, Component.literal(""), display ? CozyButton.Style.GOLD : CozyButton.Style.WOOD, () -> { display = !display; rebuild(); });
        gear.icon(new ItemStack(Items.COMPARATOR));
        addRenderableWidget(gear);
        if (display) {
            int px=x0+28, py=y0+42;

            var mode = dev.namisan.duedate.ClientConfig.POPUPS.get();
            addRenderableWidget(new CozyButton(px+138,py+32,94,18, Component.literal(mode.label()),
                    mode == dev.namisan.duedate.ClientConfig.PopupMode.OFF ? CozyButton.Style.CREAM : CozyButton.Style.GREEN, () -> {
                var next = dev.namisan.duedate.ClientConfig.PopupMode.values()[(mode.ordinal() + 1) % 3];
                dev.namisan.duedate.ClientConfig.POPUPS.set(next); dev.namisan.duedate.ClientConfig.SPEC.save(); rebuild(); }));
            boolean chip = dev.namisan.duedate.ClientConfig.CHIP.get();
            addRenderableWidget(new CozyButton(px+138,py+56,94,18, Component.literal(chip ? "On" : "Off"), chip ? CozyButton.Style.GREEN : CozyButton.Style.CREAM, () -> {
                dev.namisan.duedate.ClientConfig.CHIP.set(!chip); dev.namisan.duedate.ClientConfig.SPEC.save(); rebuild(); }));
            boolean fx = dev.namisan.duedate.ClientConfig.SCREEN_EFFECTS.get();
            addRenderableWidget(new CozyButton(px+138,py+80,94,18, Component.literal(fx ? "On" : "Off"), fx ? CozyButton.Style.GREEN : CozyButton.Style.CREAM, () -> {
                dev.namisan.duedate.ClientConfig.SCREEN_EFFECTS.set(!fx); dev.namisan.duedate.ClientConfig.SPEC.save(); rebuild(); }));
            addRenderableWidget(new CozyButton(px+77,py+135,90,18,Component.literal("Done"),
                CozyButton.Style.GREEN,()->showDisplay(false)));
            return;
        }
        String[] tabs = {"Bill","History","Team","Rules","Restart"};
        for (int i=0;i<tabs.length;i++) {
            final int t=i;
            CozyButton b = new CozyButton(x0+10+i*56,y0+34,54,18,Component.literal(tabs[i]),CozyButton.Style.TAB,()->setTabAnimated(t));
            b.selected = tab == i;
            addRenderableWidget(b);
        }
        CompoundTag d = d();
        boolean started = d.getBoolean("Started"), over = d.getBoolean("GameOver"), manage = d.getBoolean("Manage");
        int cx = x0 + 10, cy = y0 + 58;
        int mode=d.getInt("RestartMode");
        boolean locked=d.getBoolean("Permanent");
        if (tab==4) {
            addRenderableWidget(new CozyButton(cx+186,cy+22,87,17,Component.literal(records?"Back":"Loss record"),
                CozyButton.Style.WOOD,()->{records=!records;rebuild();}));
            boolean edit=!records && manage && !over && !locked && !d.getBoolean("Recovery")
                && !(started && mode==Restart.FOREVER);
            for (int i=0;i<5;i++) {
                final int k=i;
                var b=new CozyButton(cx+6+(i%3)*90,cy+3+(i/3)*19,87,17,Component.literal(Restart.NAMES[i]),
                    mode==i?CozyButton.Style.GOLD:CozyButton.Style.CREAM,()->{ if(!started || hasShiftDown()) send(8,k); });
                b.active=edit && !(started && k==Restart.FOREVER); b.selected=!edit && mode==i; addRenderableWidget(b);
            }
            if (records) return;
            if (mode==Restart.CUSTOM) for (int i=0;i<5;i++) {
                final int k=i;
                boolean on=(d.getInt("Penalties")&(1<<i))!=0;
                var b=new CozyButton(cx+240,cy+43+i*14,33,12,Component.literal(on?"On":"Off"),
                    on?CozyButton.Style.GREEN:CozyButton.Style.CREAM,()->{ if(!started || hasShiftDown()) send(8,10+k); });
                b.active=edit;
                b.selected=!edit && on;
                addRenderableWidget(b);
            }
            if (manage && !locked && (!started || over)) {
                boolean shift=over || mode==Restart.FOREVER || d.getInt("Penalties")!=0;
                String label=over?"Shift + Accept restart":shift?"Shift + Start challenge":"Start challenge";
                addRenderableWidget(new CozyButton(cx+65,cy+131,150,18,Component.literal(label),
                    shift?CozyButton.Style.RED:CozyButton.Style.GOLD,()->{
                        if (!shift || hasShiftDown()) { send(DueNet.START,d.getInt("Approval")); setTabAnimated(0); }
                    }));
            }
        }
        if (tab == 0 && started && !over) {
            int wallet = d.getInt("Wallet");
            int[] amounts = {1, 10, 64};
            for (int i = 0; i < 3; i++) {
                int a = amounts[i];
                CozyButton b = new CozyButton(cx + 6 + i * 54, cy + 102, 50, 18, Component.literal("Pay " + a), CozyButton.Style.STEEL, () -> send(DueNet.PAY, a));
                b.active = wallet > 0;
                addRenderableWidget(b);
            }
            CozyButton all = new CozyButton(cx + 168, cy + 102, 104, 18, Component.literal("Pay all"), CozyButton.Style.GOLD, () -> send(DueNet.PAY, -1));
            all.icon(new ItemStack(Items.EMERALD));
            all.active = wallet > 0;
            addRenderableWidget(all);
            int till = d.getInt("ShopTill");
            if (till >= 0) {
                CozyButton t = new CozyButton(cx + 6, cy + 124, 266, 18, Component.literal("Pay from shop till (" + till + ")"), CozyButton.Style.GREEN, () -> send(DueNet.PAY_TILL, 0));
                t.active = till > 0;
                addRenderableWidget(t);
            }
        }
        if (tab == 0 && (!started || over) && manage && !locked) {
            addRenderableWidget(new CozyButton(cx + 70, cy + 110, 140, 22, Component.literal(over ? "Review bankruptcy" : "Set up the rules"),
                    CozyButton.Style.GOLD, () -> setTabAnimated(over?4:3)));
        }
        if (tab == 3) {
            boolean host=manage;
            manage=manage && !over && !(started && mode==Restart.FOREVER);
            for (int i = 0; i < DueData.PRESETS.length; i++) {
                final int k = i;
                CozyButton b = new CozyButton(cx + 6 + i * 90, cy + 4, 86, 18, Component.literal(DueData.PRESETS[i].name()),
                        i == 0 ? CozyButton.Style.GREEN : i == 1 ? CozyButton.Style.STEEL : CozyButton.Style.RED, () -> send(DueNet.PRESET, k));
                b.active = manage;
                addRenderableWidget(b);
            }
            stepper(cx, cy + 30, DueNet.F_GOAL, 50, 500, manage);
            stepper(cx, cy + 46, DueNet.F_GROWTH, 5, 25, manage);
            stepper(cx, cy + 62, DueNet.F_DAYS, 1, 5, manage);
            stepper(cx, cy + 78, DueNet.F_PUNISH, 1, 1, manage);
            if ("STRIKES".equals(d.getString("Punishment"))) stepper(cx, cy + 94, DueNet.F_STRIKES, 1, 1, manage);
            if (host && !locked) {
                if (!started || over) {
                    CozyButton go = new CozyButton(x0 + W - 112, cy + 130, 96, 18, Component.literal(over ? "Settlement" : "Restart rules"), CozyButton.Style.GOLD, () -> setTabAnimated(4));
                    go.icon(new ItemStack(Items.CLOCK));
                    addRenderableWidget(go);
                } else if (d.getInt("Penalties")==0 || d.getInt("Streak")>=3) {
                    addRenderableWidget(new CozyButton(x0 + W - 112, cy + 130, 96, 18, Component.literal("Reset (shift)"), CozyButton.Style.RED,
                            () -> { if (hasShiftDown()) send(DueNet.RESET, 0); }));
                }
            }
        }
    }

    private void stepper(int cx, int y, int field, int small, int big, boolean manage) {
        int bx = x0 + W - 112;
        boolean pick = field == DueNet.F_PUNISH;
        CozyButton m = new CozyButton(bx, y, 22, 14, Component.literal(pick ? "<" : "-"), CozyButton.Style.WOOD, () -> set(field, -(hasShiftDown() ? big : small)));
        CozyButton p = new CozyButton(bx + 74, y, 22, 14, Component.literal(pick ? ">" : "+"), CozyButton.Style.WOOD, () -> set(field, hasShiftDown() ? big : small));
        m.active = manage; p.active = manage;
        addRenderableWidget(m);
        addRenderableWidget(p);
    }

    private void setTabAnimated(int t) { tab = t; tabAt = Util.getMillis(); rebuild(); }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderTransparentBackground(g);
        g.pose().pushPose();
        Cozy.popIn(g, openedAt, x0 + W / 2, y0 + H / 2);
        Cozy.wood(g, x0, y0, W, H);
        g.pose().pushPose();
        g.pose().translate(x0 + 10, y0 + 8, 0);
        g.renderItem(new ItemStack(Items.CLOCK), 0, 0);
        g.pose().popPose();
        Cozy.title(g, font, "Due Date", x0 + 30, y0 + 8);
        CompoundTag d = d();
        String sub = !d.getBoolean("Started") ? "Not started" : d.getBoolean("GameOver") ? "Game over" : "Bill #" + d.getInt("Term");
        if (d.getBoolean("Recovery")) sub+="   Recovery "+d.getInt("Streak")+"/3";
        String total = String.format("%,d paid", d.getLong("Total"));
        int totalWidth=Math.min(111,font.width(total));
        g.pose().pushPose();
        g.pose().translate(x0+30,y0+19,0);
        g.pose().scale(.875f,.875f,1);
        fit(g,sub,0,0,(int)((W-72-totalWidth)/.875f),Cozy.CREAM_LO);
        g.pose().popPose();
        fit(g,total,x0+W-36-totalWidth,y0+14,totalWidth,Cozy.CREAM_HI);
        if(!display) {
            Cozy.card(g, x0 + 8, y0 + 54, W - 16, H - 62);
            float slide = Math.min(1f, (Util.getMillis() - tabAt) / 160f);
            g.pose().pushPose();
            g.pose().translate(0, tab==4 ? 0 : (1 - Cozy.easeOutBack(slide)) * 6, 0);
            switch (tab) {
                case 0 -> bill(g, d);
                case 1 -> history(g, d);
                case 2 -> team(g, d);
                case 4 -> restartPage(g,d);
                default -> rules(g, d);
            }
            g.pose().popPose();
        } else {
            int px=x0+28, py=y0+42;
            Cozy.card(g,px,py,244,162);
            Cozy.center(g,font,"Your display",px+122,py+11,Cozy.TEAL);
            String[] labels={"Pop-ups","Countdown","Screen flash"};
            for(int i=0;i<labels.length;i++){
                int row=py+32+i*24;
                Cozy.round(g,px+12,row,121,18,Cozy.CREAM_HI);
                Cozy.text(g,font,labels[i],px+20,row+5,Cozy.TEXT);
            }
            Cozy.round(g,px+12,py+103,220,26,Cozy.CREAM_LO);
            Cozy.center(g,font,"Urgent only",px+122,py+107,Cozy.TEAL);
            centeredFit(g,"Final day, overdue and game over",px+122,py+117,208,Cozy.TEXT);
        }
        for (var r : renderables) r.render(g, mx, my, pt);
        g.pose().popPose();
    }

    private void bill(GuiGraphics g, CompoundTag d) {
        int cx = x0 + 10, cy = y0 + 58;
        if (!d.getBoolean("Started")) {
            Cozy.center(g, font, "No bills yet.", x0 + W / 2, cy + 40, Cozy.TEXT);
            Cozy.center(g, font, d.getBoolean("Manage") ? "Pick your rules, then press Start." : "Waiting for the host to start Due Date.", x0 + W / 2, cy + 54, Cozy.TEXT_SOFT);
            return;
        }
        if (d.getBoolean("GameOver")) {
            g.pose().pushPose();
            g.pose().translate(x0 + W / 2f, cy + 30, 0);
            g.pose().scale(2.5f, 2.5f, 1);
            Cozy.center(g, font, "GAME OVER", 0, 0, Cozy.RED_LO);
            g.pose().popPose();
            String paid=String.format("Paid %,d emeralds", d.getLong("Total"));
            String result=d.getBoolean("Permanent")?"Spectator mode forever. No restarts.":"Open Restart to review your penalties.";
            fit(g,paid,cx+Math.max(8,(280-font.width(paid))/2),cy+63,264,Cozy.TEXT);
            fit(g,result,cx+Math.max(8,(280-font.width(result))/2),cy+80,264,Cozy.RED_LO);
            return;
        }
        long left = DueClientState.left();
        float frac = Math.clamp(left / (float) Math.max(1, d.getLong("Length")),0f,1f);
        int urgent = left < 24000 ? Cozy.RED_LO : left < 48000 ? Cozy.GOLD_LO : Cozy.TEAL;
        Cozy.text(g, font, "Time left", cx + 8, cy + 6, Cozy.TEXT_SOFT);
        g.pose().pushPose();
        g.pose().translate(cx + 8, cy + 17, 0);
        g.pose().scale(2, 2, 1);
        Cozy.text(g, font, DueClientState.format(left), 0, 0, urgent);
        g.pose().popPose();
        // time bar
        Cozy.well(g, cx + 8, cy + 37, 128, 8, Cozy.CREAM_LO);
        int tw = (int) (124 * frac);
        if (tw > 0) Cozy.round(g, cx + 10, cy + 39, tw, 4, urgent == Cozy.TEAL ? Cozy.TEAL_HI : urgent == Cozy.GOLD_LO ? Cozy.GOLD : Cozy.RED);

        // money
        int target = d.getInt("Target"), paid = Math.min(d.getInt("Paid"), target);
        int rx = cx + 150;
        Cozy.text(g, font, "Paid", rx, cy + 6, Cozy.TEXT_SOFT);
        String ps=Integer.toString(paid), goal="/"+target;
        float scale=Math.min(2f,(112f-font.width(goal))/Math.max(1,font.width(ps)));
        if(scale<1f) {
            fit(g,ps+goal,rx,cy+25,111,Cozy.TEXT);
            Cozy.gem(g,rx+115,cy+26);
        } else {
            g.pose().pushPose();
            g.pose().translate(rx,cy+33-8*scale,0);
            g.pose().scale(scale,scale,1);
            Cozy.text(g,font,ps,0,0,Cozy.TEXT);
            g.pose().popPose();
            int slash=rx+Math.round(font.width(ps)*scale)+1;
            Cozy.text(g,font,goal,slash,cy+25,Cozy.TEXT_SOFT);
            Cozy.gem(g,slash+font.width(goal)+3,cy+26);
        }
        Cozy.well(g, rx, cy + 37, 122, 8, Cozy.CREAM_LO);
        int pw = (int) (118f * paid / (float) Math.max(1, target));
        if (pw > 0) Cozy.round(g, rx + 2, cy + 39, pw, 4, Cozy.GREEN);

        int need = Math.max(0, target - paid);
        String line = need == 0 ? "All paid!" : "Still owe " + need + " emeralds";
        Cozy.text(g, font, line, cx + 8, cy + 54, need == 0 ? Cozy.GREEN_LO : Cozy.TEXT);
        // punishment status
        String p = d.getString("Punishment");
        String status = switch (p) {
            case "GAME_OVER" -> "Miss it: GAME OVER";
            case "STRIKES" -> "Strikes: " + d.getInt("Strikes") + "/" + d.getInt("MaxStrikes");
            case "DEBT" -> d.getBoolean("InDebt") ? "In debt: weakened until paid" : "Miss it: debt + 50% interest";
            default -> "No punishment";
        };
        Cozy.text(g, font, status, cx + 8, cy + 66, p.equals("GAME_OVER") || d.getBoolean("InDebt") ? Cozy.RED_LO : Cozy.TEXT_SOFT);
        if (p.equals("STRIKES")) for (int i = 0; i < d.getInt("MaxStrikes"); i++)
            Cozy.round(g, cx + 12 + font.width(status) + i * 9, cy + 66, 7, 7, i < d.getInt("Strikes") ? Cozy.RED : Cozy.CREAM_LO);
        Cozy.text(g, font, "You carry " + d.getInt("Wallet") + " emeralds", cx + 8, cy + 86, Cozy.TEXT_SOFT);
        Cozy.gem(g, cx + 10 + font.width("You carry " + d.getInt("Wallet") + " emeralds"), cy + 87);
    }

    private void history(GuiGraphics g, CompoundTag d) {
        int cx = x0 + 10, cy = y0 + 58;
        Cozy.text(g, font, "Past bills", cx + 8, cy + 6, Cozy.TEXT);
        ListTag h = d.getList("History", Tag.TAG_COMPOUND);
        if (h.isEmpty()) Cozy.text(g, font, "None yet.", cx + 8, cy + 20, Cozy.TEXT_SOFT);
        for (int i = 0; i < h.size(); i++) {
            CompoundTag b = h.getCompound(h.size() - 1 - i);
            int y = cy + 18 + i * 12;
            Cozy.round(g, cx + 4, y, 160, 11, i % 2 == 0 ? Cozy.CREAM_LO : Cozy.CREAM_HI);
            fit(g,"#"+b.getInt("Term"),cx+8,y+2,25,Cozy.TEXT_SOFT);
            fit(g,b.getInt("Paid")+"/"+b.getInt("Target"),cx+36,y+2,81,Cozy.TEXT);
            String mark = b.getBoolean("Met") ? "PAID" : "MISSED";
            Cozy.text(g, font, mark, cx + 160 - font.width(mark) - 4, y + 2, b.getBoolean("Met") ? Cozy.GREEN_LO : Cozy.RED_LO);
        }
        int rx = cx + 176;
        Cozy.text(g, font, "Total paid", rx, cy + 6, Cozy.TEXT);
        Cozy.text(g, font, String.format("%,d", d.getLong("Total")), rx, cy + 18, Cozy.TEXT);
        Cozy.text(g, font, "Next milestone", rx, cy + 40, Cozy.TEXT);
        int next = d.getInt("NextMilestone");
        if (next < 0) Cozy.text(g, font, "all done!", rx, cy + 52, Cozy.GOLD_LO);
        else {
            Cozy.text(g, font, String.format("%,d", next), rx, cy + 52, Cozy.GOLD_LO);
            Cozy.well(g, rx, cy + 64, 96, 8, Cozy.CREAM_LO);
            float f = Math.min(1f, d.getLong("Total") / (float) next);
            if (f > 0) Cozy.round(g, rx + 2, cy + 66, Math.max(2, (int) (92 * f)), 4, Cozy.GOLD);
        }
        for (int i = 0; i < Math.min(8, d.getInt("Milestones")); i++) Cozy.star(g, rx + i * 9, cy + 80, true);
        // best run ever (survives game overs and resets)
        Cozy.round(g, rx - 4, cy + 96, 102, 40, Cozy.GOLD_HI);
        Cozy.text(g, font, "Best run", rx, cy + 100, Cozy.GOLD_LO);
        Cozy.text(g, font, d.getInt("BestBills") + (d.getInt("BestBills") == 1 ? " bill paid" : " bills paid"), rx, cy + 111, Cozy.TEXT);
        Cozy.text(g, font, String.format("%,d emeralds", d.getLong("BestTotal")), rx, cy + 122, Cozy.TEXT_SOFT);
        Cozy.text(g, font, "This run: " + d.getInt("BillsPaid") + (d.getInt("BillsPaid") == 1 ? " bill" : " bills"), cx + 8, cy + 128, Cozy.TEXT_SOFT);
    }

    /** Who paid most: gold, silver, bronze, with a crown on top. */
    private void team(GuiGraphics g, CompoundTag d) {
        int cx = x0 + 10, cy = y0 + 58;
        Cozy.text(g, font, "Who paid most", cx + 8, cy + 6, Cozy.TEXT);
        int runX=cx+186, allX=cx+246;
        Cozy.center(g, font, "This run", runX, cy + 6, Cozy.TEXT_SOFT);
        Cozy.center(g, font, "All time", allX, cy + 6, Cozy.TEXT_SOFT);
        ListTag b = d.getList("Board", Tag.TAG_COMPOUND);
        if (b.isEmpty()) {
            Cozy.text(g, font, "Nobody has paid yet. Be the first!", cx + 8, cy + 26, Cozy.TEXT_SOFT);
            return;
        }
        int[] medal = {Cozy.GOLD, 0xFFC8CDD4, 0xFFD08A52};
        int[] medalLo = {Cozy.GOLD_LO, 0xFF8E959E, 0xFF9A5C30};
        for (int i = 0; i < b.size(); i++) {
            CompoundTag r = b.getCompound(i);
            int y = cy + 20 + i * 21;
            boolean me = r.getBoolean("Me");
            Cozy.round(g, cx + 4, y, W - 28, 19, me ? Cozy.GOLD_HI : i % 2 == 0 ? Cozy.CREAM_LO : Cozy.CREAM_HI);
            // rank badge
            int bc = i < 3 ? medal[i] : Cozy.CREAM_LO, bl = i < 3 ? medalLo[i] : Cozy.GREY_LO;
            Cozy.round(g, cx + 8, y + 3, 13, 13, bl);
            Cozy.round(g, cx + 8, y + 3, 13, 12, bc);
            Cozy.center(g, font, String.valueOf(i + 1), cx + 15, y + 6, i < 3 ? Cozy.TEXT : Cozy.TEXT_SOFT);
            // name, with a crown for the leader
            int nx = cx + 26;
            if (i == 0 && r.getLong("Run") > 0) {
                g.pose().pushPose();
                g.pose().translate(nx, y + 2, 0);
                g.pose().scale(0.9f, 0.9f, 1);
                g.renderItem(new ItemStack(Items.GOLDEN_HELMET), 0, 0);
                g.pose().popPose();
                nx += 16;
            }
            Cozy.round(g, nx, y + 7, 5, 5, r.getBoolean("Online") ? Cozy.GREEN : Cozy.GREY);
            fit(g,r.getString("Name")+(me?" (you)":""),nx+8,y+6,cx+146-nx,Cozy.TEXT);
            centeredFit(g,String.format("%,d",r.getLong("Run")),runX,y+6,55,Cozy.TEXT);
            centeredFit(g,String.format("%,d",r.getLong("All")),allX,y+6,55,Cozy.TEXT_SOFT);
        }
    }

    private void centeredFit(GuiGraphics g,String text,int middle,int y,int width,int color) {
        fit(g,text,middle-Math.min(width,font.width(text))/2,y,width,color);
    }

    // Keep the text inside its own column, even with a wider resource-pack font.
    private void fit(GuiGraphics g,String text,int x,int y,int width,int color) {
        float scale=Math.min(1f,width/(float)Math.max(1,font.width(text)));
        g.pose().pushPose();
        g.pose().translate(x,y+(1-scale)*4,0);
        g.pose().scale(scale,scale,1);
        Cozy.text(g,font,text,0,0,color);
        g.pose().popPose();
    }

    private void detail(GuiGraphics g,int y,int width,String key,String value,int color) {
        int x=x0+16;
        Cozy.round(g,x,y,width,12,Cozy.CREAM_HI);
        // Five-pixel diamond, followed by aligned name and effect columns.
        for (int i=-2;i<=2;i++) {
            int r=2-Math.abs(i);
            g.fill(x+6-r,y+6+i,x+7+r,y+7+i,color);
        }
        fit(g,key,x+13,y+2,51,color);
        g.fill(x+67,y+2,x+68,y+10,Cozy.CREAM_LO);
        fit(g,value,x+73,y+2,width-77,Cozy.TEXT);
    }

    private void restartPage(GuiGraphics g,CompoundTag d) {
        int m=d.getInt("RestartMode"), flags=d.getInt("Penalties"), x=x0+16, y=y0+58;
        boolean over=d.getBoolean("GameOver"), active=d.getBoolean("Started");
        boolean shops=d.getBoolean("BentoInstalled");
        int red=0xFF963736, amber=0xFF905018, green=Cozy.TEAL;
        if (records) {
            fit(g,"Bankruptcies  "+d.getInt("Failures"),x+3,y+45,144,Cozy.TEXT);
            fit(g,"Last 8 losses",x+183,y+45,82,Cozy.TEAL);
            var rows=d.getList("Losses",Tag.TAG_STRING);
            if (rows.isEmpty()) detail(g,y+65,267,"Record","No bankruptcies yet.",green);
            for(int i=0;i<Math.min(8,rows.size());i++) {
                int top=y+57+12*i;
                if (i%2==0) Cozy.round(g,x,top,267,11,Cozy.CREAM_HI);
                fit(g,rows.getString(i),x+5,top+2,257,Cozy.TEXT);
            }
            return;
        }
        int top=y+43;
        String note=active?"These rules apply to everyone.":"Choose before starting. Applies to everyone.";
        int tint=green;
        if (m==Restart.CUSTOM || m==2) {
            boolean custom=m==Restart.CUSTOM;
            int w=custom?230:267;
            int rate=custom?50:50+5*d.getInt("Risk");
            detail(g,top,w,"Next bill","Carry "+rate+"% of unpaid debt.",amber);
            detail(g,top+14,w,"Wallet","Lose all emeralds and blocks.",red);
            detail(g,top+28,w,"Shop tills",shops?"Lose half of each till.":"Lose half with Bento.",amber);
            detail(g,top+42,w,"Staff",shops?"All quit. Unpaid wages clear.":"Staff quit with Bento only.",red);
            detail(g,top+56,w,"Sales",shops?"20% goes to the bill.":"Bento takes 20% for bills.",green);
            if (!shops) note="Shop rules need Bento 1.5 or later.";
            else if ((flags&Restart.SALES)!=0) note="Pay 3 bills on time in a row to end deductions.";
            else if (custom) note=active?"Only rows marked On apply.":"Switch on the penalties you want.";
        } else {
            String[][] rows=switch(m) {
                case 1 -> new String[][]{
                    {"Next bill","Add half of the unpaid balance."},
                    {"Example","Owe 100? Your first bill rises by 50."},
                    {"You keep","Your emeralds, shop funds and staff."}};
                case Restart.FOREVER -> new String[][]{
                    {"One miss","The first unpaid bill ends the run."},
                    {"Everyone","All players spectate forever."},
                    {"Final","No reset or restart in this world."}};
                default -> new String[][]{
                    {"Try again","Restart as often as you like."},
                    {"Fresh bill","No unpaid balance carries over."},
                    {"You keep","Your emeralds, shop funds and staff."}};
            };
            tint=m==Restart.FOREVER?red:m==1?amber:green;
            for (int i=0;i<rows.length;i++) detail(g,top+5+i*21,267,rows[i][0],rows[i][1],tint);
            if (m==Restart.FOREVER) note=active?"One miss overrides other bill penalties.":"Back up your world before you start.";
        }
        if (d.getBoolean("Recovery")) note="Recovery   "+d.getInt("Streak")+" of 3 bills paid on time in a row";
        if (over) note="Unpaid  "+d.getInt("LastGap")+"     Added to next bill  "+d.getInt("Carry");
        if (d.getBoolean("Permanent")) note="Game over. This world is spectator-only.";
        Cozy.round(g,x,y+114,267,13,Cozy.CREAM_LO);
        fit(g,note,x+5,y+117,257,tint);
        if ((active && !over) || !d.getBoolean("Manage") || d.getBoolean("Permanent")) {
            String foot=m==2?"Lose again during recovery? +5 points, max 75%.":"Bankruptcies   "+d.getInt("Failures");
            if(active && !over && d.getBoolean("Manage") && !d.getBoolean("Recovery") && m!=Restart.FOREVER)
                foot="Shift-click to change future restart rules.";
            fit(g,foot,x+5,y+136,257,Cozy.TEXT);
        }
    }

    private void rules(GuiGraphics g, CompoundTag d) {
        int cx = x0 + 10, cy = y0 + 58;
        row(g, cy + 30, "First bill", d.getInt("FirstGoal") + "");
        row(g, cy + 46, "Grows each bill", "+" + d.getInt("Growth") + "%");
        row(g, cy + 62, "Days per bill", d.getInt("Days") + "");
        DueData.Punishment p;
        try { p = DueData.Punishment.valueOf(d.getString("Punishment")); } catch (Exception e) { p = DueData.Punishment.STRIKES; }
        row(g, cy + 78, "If you miss it", p.label);
        if (p == DueData.Punishment.STRIKES) row(g, cy + 94, "Strikes allowed", d.getInt("MaxStrikes") + "");
        String note=switch(p) {
            case STRIKES -> "One strike per miss. Last strike ends the game.";
            case DEBT -> "Unpaid + 50% rolls over. Weakness until paid.";
            case GAME_OVER -> "One miss turns everyone into spectators.";
            case NONE -> "No penalty. Bills still grow.";
        };
        Cozy.round(g,cx+6,cy+110,268,14,Cozy.CREAM_LO);
        centeredFit(g,note,cx+140,cy+113,258,Cozy.TEXT);
        int[] pv=d.getIntArray("Preview");
        for(int i=0;i<Math.min(3,pv.length);i++){
            int left=cx+6+i*56;
            centeredFit(g,"Bill "+(i+1),left+26,cy+127,52,Cozy.TEAL);
            Cozy.round(g,left,cy+138,52,12,Cozy.CREAM_HI);
            centeredFit(g,String.format("%,d",pv[i]),left+26,cy+140,48,Cozy.TEAL);
        }
    }

    private void row(GuiGraphics g, int y, String label, String value) {
        Cozy.text(g, font, label, x0 + 18, y + 3, Cozy.TEXT);
        int bx = x0 + W - 112;
        Cozy.round(g, bx + 24, y, 48, 14, Cozy.CREAM_HI);
        centeredFit(g,value,bx+48,y+3,44,Cozy.TEXT);
    }

    @Override public boolean isPauseScreen() { return false; }
}
