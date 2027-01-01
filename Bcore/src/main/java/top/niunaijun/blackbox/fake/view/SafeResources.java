package top.niunaijun.blackbox.fake.view;

import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.util.Log;

import java.util.Locale;

public class SafeResources extends Resources {
    private static final String TAG = "SafeResources";

    public SafeResources(Resources base) {
        super(base.getAssets(), base.getDisplayMetrics(), base.getConfiguration());
    }

    public static Resources wrap(Resources base) {
        if (base == null || base instanceof SafeResources) {
            return base;
        }
        return new SafeResources(base);
    }

    @Override
    public CharSequence getText(int id) throws NotFoundException {
        try {
            return super.getText(id);
        } catch (NotFoundException e) {
            String fallback = fallbackText(id);
            Log.w(TAG, "Missing text resource id=#" + Integer.toHexString(id) + ", returning fallback");
            return fallback;
        }
    }

    @Override
    public String getString(int id) throws NotFoundException {
        try {
            return super.getString(id);
        } catch (NotFoundException e) {
            String fallback = fallbackText(id);
            Log.w(TAG, "Missing string resource id=#" + Integer.toHexString(id) + ", returning fallback");
            return fallback;
        }
    }

    @Override
    public CharSequence getQuantityText(int id, int quantity) throws NotFoundException {
        try {
            return super.getQuantityText(id, quantity);
        } catch (NotFoundException e) {
            String fallback = fallbackText(id);
            Log.w(TAG, "Missing quantity text resource id=#" + Integer.toHexString(id) + ", returning fallback");
            return fallback;
        }
    }

    @Override
    public String getQuantityString(int id, int quantity) throws NotFoundException {
        try {
            return super.getQuantityString(id, quantity);
        } catch (NotFoundException e) {
            String fallback = fallbackText(id);
            Log.w(TAG, "Missing quantity string resource id=#" + Integer.toHexString(id) + ", returning fallback");
            return fallback;
        }
    }

    @Override public Drawable getDrawable(int id) throws NotFoundException {
        try { return super.getDrawable(id); } catch (Throwable t) { return fallbackDrawable(id,t); }
    }
    @Override public Drawable getDrawable(int id, Theme theme) throws NotFoundException {
        try { return super.getDrawable(id, theme); } catch (Throwable t) { return fallbackDrawable(id,t); }
    }
    @Override public Drawable getDrawableForDensity(int id, int density) throws NotFoundException {
        try { return super.getDrawableForDensity(id, density); } catch (Throwable t) { return fallbackDrawable(id,t); }
    }
    @Override public Drawable getDrawableForDensity(int id, int density, Theme theme) throws NotFoundException {
        try { return super.getDrawableForDensity(id, density, theme); } catch (Throwable t) { return fallbackDrawable(id,t); }
    }
    private Drawable fallbackDrawable(int id, Throwable t) {
        // microG/GMS Material switch: animated-vector thumb resolves to a
        // BitmapDrawable in the sandbox (split/density resource mismatch),
        // AnimatedVectorDrawable cast crashes inflation. A transparent
        // fallback keeps the screen alive instead of crash-looping.
        Log.w(TAG, "Drawable load failed id=#" + Integer.toHexString(id) + ", returning fallback: " + t);
        return new ColorDrawable(Color.TRANSPARENT);
    }

    private static String fallbackText(int id) {
        return String.format(Locale.US, "res:#%08x", id);
    }
}
