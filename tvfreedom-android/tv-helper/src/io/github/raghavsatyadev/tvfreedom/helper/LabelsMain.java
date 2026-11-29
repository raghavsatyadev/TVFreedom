package io.github.raghavsatyadev.tvfreedom.helper;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Transient on-TV helper run via app_process from /data/local/tmp and deleted immediately after exit.
 * Reads real localized app labels and small 48x48 PNG icons using Android's PackageManager.
 * Output format (one app per line): packageName\tlabel\tbase64PngIcon
 */
public final class LabelsMain {
    private static final int ICON_PX = 48;

    public static void main(String[] args) {
        boolean includeIcons = args.length == 0 || !"--no-icons".equals(args[0]);
        try {
            Context ctx = bootstrapContext();
            if (ctx == null) return;
            PackageManager pm = ctx.getPackageManager();
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            StringBuilder out = new StringBuilder();
            for (ApplicationInfo ai : apps) {
                String pkg = ai.packageName;
                if (pkg == null || pkg.isEmpty()) continue;
                String label = safeLabel(pm, ai);
                String icon = includeIcons ? safeIcon(pm, ai) : "";
                out.append(pkg).append('\t').append(label).append('\t').append(icon).append('\n');
                if (out.length() > 65536) {
                    System.out.print(out);
                    out.setLength(0);
                }
            }
            if (out.length() > 0) System.out.print(out);
            System.out.flush();
        } catch (Throwable ignored) {
            // Best-effort helper: phone app cleanly falls back to package names if restricted.
        }
    }

    private static Context bootstrapContext() throws Exception {
        if (Looper.getMainLooper() == null) {
            Looper.prepareMainLooper();
        }
        Class<?> atClass = Class.forName("android.app.ActivityThread");
        Method systemMain = atClass.getMethod("systemMain");
        Object at = systemMain.invoke(null);
        Method getSysCtx = atClass.getMethod("getSystemContext");
        return (Context) getSysCtx.invoke(at);
    }

    private static String safeLabel(PackageManager pm, ApplicationInfo ai) {
        try {
            CharSequence cs = pm.getApplicationLabel(ai);
            if (cs == null) return "";
            return cs.toString().replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String safeIcon(PackageManager pm, ApplicationInfo ai) {
        try {
            Drawable d = pm.getApplicationIcon(ai);
            if (d == null) return "";
            Bitmap bmp;
            if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null) {
                Bitmap src = ((BitmapDrawable) d).getBitmap();
                bmp = Bitmap.createScaledBitmap(src, ICON_PX, ICON_PX, true);
            } else {
                bmp = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bmp);
                d.setBounds(0, 0, ICON_PX, ICON_PX);
                d.draw(canvas);
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.PNG, 85, baos);
            bmp.recycle();
            return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
        } catch (Throwable t) {
            return "";
        }
    }
}
