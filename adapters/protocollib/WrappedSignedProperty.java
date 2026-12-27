package com.comphenix.protocol.wrappers;

import com.mojang.authlib.properties.Property;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;

public class WrappedSignedProperty extends AbstractWrapper {
    public WrappedSignedProperty(String name,String value,String signature) { this(new Property(name,value,signature)); }
    private WrappedSignedProperty(Object property) { super(Property.class); setHandle(property); }
    public static WrappedSignedProperty fromHandle(Object o) { return new WrappedSignedProperty(o); }
    public static WrappedSignedProperty fromValues(String n,String v,String s) { return new WrappedSignedProperty(n,v,s); }
    public String getName() { return ((Property)handle).name(); }
    public String getValue() { return ((Property)handle).value(); }
    public String getSignature() { return ((Property)handle).signature(); }
    public boolean hasSignature() { return getSignature()!=null; }
    public boolean isSignatureValid(PublicKey key) {
        if (!hasSignature()) return false;
        try {
            Signature verifier=Signature.getInstance("SHA1withRSA");
            verifier.initVerify(key); verifier.update(getValue().getBytes(StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(getSignature()));
        } catch (GeneralSecurityException | IllegalArgumentException e) { return false; }
    }
    public int hashCode() { return handle.hashCode(); }
    public boolean equals(Object o) { return super.equals(o); }
    public String toString() { return handle.toString(); }
}
