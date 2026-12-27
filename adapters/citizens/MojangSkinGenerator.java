package net.citizensnpcs.util;

import com.mojang.authlib.GameProfile;
import java.util.concurrent.ExecutionException;
import org.json.simple.JSONObject;

public final class MojangSkinGenerator {
    private static ExecutionException offline() {
        return new ExecutionException(new UnsupportedOperationException("Only local player profiles are available"));
    }
    public static JSONObject generateFromPNG(byte[] bytes, boolean slim) throws ExecutionException { throw offline(); }
    public static JSONObject generateFromURL(String url, boolean slim) throws ExecutionException { throw offline(); }
    public static GameProfile getFilledGameProfileByXUID(String name, long id) throws ExecutionException { throw offline(); }
    public static Long getXUIDFromName(String name) throws ExecutionException { throw offline(); }
}
