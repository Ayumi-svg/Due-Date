package dev.namisan.duedate.client.ui;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import java.lang.ref.WeakReference;
import java.util.concurrent.ThreadLocalRandom;

/** Local menu feedback. Screen and hitbox survive periodic widget rebuilds. */
public final class UiPops {
    private static WeakReference<Object> screen=new WeakReference<>(null);
    private static int lastX,lastY;
    private static boolean inside;
    private static long last=-1000;
    private static final int[] previous={-1,-1};
    private static final String[] names={"hover","press"};
    private static void play(int kind,float gain) {
        float volume=gain;
        if(volume<=0) return;
        var random=ThreadLocalRandom.current();
        int i=previous[kind]<0 ? random.nextInt(3) : (previous[kind]+1+random.nextInt(2))%3;
        previous[kind]=i;
        var sound=SoundEvent.createVariableRangeEvent(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("duedate","ui."+names[kind]+(i+1)));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound,1f,volume));
        last=Util.getMillis();
    }
    static void hover(int x,int y,boolean over) {
        Object now=Minecraft.getInstance().screen;
        if(screen.get()!=now) { screen=new WeakReference<>(now); inside=false; }
        boolean same=x==lastX && y==lastY;
        if(!over) { if(same) inside=false; return; }
        if(inside && same) return;
        inside=true; lastX=x; lastY=y;
        if(Util.getMillis()-last>100) play(0,.35f);
    }
    static void press() { play(1,.5f); }
    private UiPops() {}
}
