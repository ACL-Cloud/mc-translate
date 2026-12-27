package net.minecraft.util;

public final class Mth {
    public static int floor(double v) { return (int)Math.floor(v); }
    public static int clamp(int v,int min,int max) { return Math.clamp(v,min,max); }
    public static float clamp(float v,float min,float max) { return Math.clamp(v,min,max); }
}
