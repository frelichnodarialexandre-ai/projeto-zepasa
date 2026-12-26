package com.zepasa.game;

import android.content.Context;
import android.util.Log;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

/**
 * Multi-language localization manager supporting 8 languages with instant hot-switching:
 * Português (BR), English, Español, Русский, Français, Deutsch, Italiano, 日本語.
 */
public final class Lang {
    private static final String TAG = "ZepasaLang";

    public static final String[] SUPPORTED_CODES = {
            "pt", "en", "es", "ru", "fr", "de", "it", "ja"
    };

    public static final String[] SUPPORTED_LABELS = {
            "Português (BR)",
            "English",
            "Español",
            "Русский",
            "Français",
            "Deutsch",
            "Italiano",
            "日本語"
    };

    private static Context appCtx;
    private static String currentCode = "pt";
    private static final Map<String, String> fallbackPt = new HashMap<>();
    private static final Map<String, String> activeStrings = new HashMap<>();

    public static void init(Context ctx, String preferredCode) {
        appCtx = ctx.getApplicationContext();
        loadMapInto("pt", fallbackPt);
        String target = isSupported(preferredCode) ? preferredCode : detectDeviceLanguage();
        setLanguage(target);
    }

    public static boolean isSupported(String code) {
        if (code == null) return false;
        for (String c : SUPPORTED_CODES) {
            if (c.equals(code)) return true;
        }
        return false;
    }

    public static String detectDeviceLanguage() {
        String sys = Locale.getDefault().getLanguage();
        if (sys != null) {
            sys = sys.toLowerCase(Locale.US);
            if (isSupported(sys)) return sys;
        }
        return "pt";
    }

    public static synchronized void setLanguage(String code) {
        if (!isSupported(code)) code = "pt";
        currentCode = code;
        activeStrings.clear();
        if ("pt".equals(code)) {
            activeStrings.putAll(fallbackPt);
        } else {
            loadMapInto(code, activeStrings);
        }
    }

    public static String getCode() {
        return currentCode;
    }

    public static String getCurrentLabel() {
        for (int i = 0; i < SUPPORTED_CODES.length; i++) {
            if (SUPPORTED_CODES[i].equals(currentCode)) return SUPPORTED_LABELS[i];
        }
        return "Português (BR)";
    }

    public static String t(String key) {
        String v = activeStrings.get(key);
        if (v != null) return v;
        v = fallbackPt.get(key);
        return v != null ? v : key;
    }

    public static String f(String key, Object... args) {
        String pattern = t(key);
        try {
            return String.format(Locale.US, pattern, args);
        } catch (Exception e) {
            return pattern;
        }
    }

    private static void loadMapInto(String code, Map<String, String> dst) {
        if (appCtx == null) return;
        try (InputStream is = appCtx.getAssets().open("i18n/" + code + ".json")) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            String jsonStr = new String(bos.toByteArray(), StandardCharsets.UTF_8);
            JSONObject obj = new JSONObject(jsonStr);
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                dst.put(k, obj.optString(k, k));
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed loading language pack: " + code, e);
        }
    }
}
