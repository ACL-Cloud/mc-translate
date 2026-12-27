package com.comphenix.protocol.wrappers;

public class WrappedMessageSignature extends AbstractWrapper {
    public WrappedMessageSignature(Object o) { super(byte[].class); setHandle(o); }
    public WrappedMessageSignature(byte[] data) { this((Object)data); }
    public byte[] getBytes() { return (byte[])handle; }
    public void setBytes(byte[] data) { setHandle(data); }
}
