package com.comphenix.protocol.wrappers;

public class WrappedNumberFormat extends AbstractWrapper {
    private record Format(Object value) {}
    private WrappedNumberFormat(Object value) { super(Format.class); setHandle(new Format(value)); }
    public static boolean isSupported() { return true; }
    public static WrappedNumberFormat fromHandle(Object o) {
        if (o instanceof WrappedNumberFormat f) return f;
        Object value=((Format)o).value;
        return value instanceof WrappedComponentStyle s ? styled(s) : value instanceof WrappedChatComponent c ? fixed(c) : blank();
    }
    public static Blank blank() { return new Blank(); }
    public static Fixed fixed(WrappedChatComponent c) { return new Fixed(c); }
    public static Styled styled(WrappedComponentStyle s) { return new Styled(s); }
    public static class Blank extends WrappedNumberFormat { private Blank() { super(null); } }
    public static class Fixed extends WrappedNumberFormat {
        private Fixed(WrappedChatComponent c) { super(c); }
        public WrappedChatComponent getContent() { return (WrappedChatComponent)((Format)handle).value; }
    }
    public static class Styled extends WrappedNumberFormat {
        private Styled(WrappedComponentStyle s) { super(s); }
        public WrappedComponentStyle getStyle() { return (WrappedComponentStyle)((Format)handle).value; }
    }
}
