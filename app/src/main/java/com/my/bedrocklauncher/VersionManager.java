package com.my.bedrocklauncher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class VersionManager {
    public static final String MC_PACKAGE = "com.mojang.minecraftpe";
    private final Context context;
    private final File versionsDir;

    public static class VersionItem {
        public final File file;
        public final String versionName;
        public final long sizeMb;

        public VersionItem(File file, String versionName, long sizeMb) {
            this.file = file;
            this.versionName = versionName;
            this.sizeMb = sizeMb;
        }

        @Override
        public String toString() {
            return "Minecraft " + versionName + " (" + sizeMb + " MB)\n" + file.getName();
        }
    }

    public VersionManager(Context context) {
        this.context = context;
        this.versionsDir = new File(context.getFilesDir(), "versions");
        if (!versionsDir.exists()) versionsDir.mkdirs();
    }

    @SuppressWarnings("deprecation")
    public String importApk(Uri uri) throws Exception {
        File tempFile = new File(versionsDir, "temp_" + System.currentTimeMillis() + ".apk");
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(tempFile)) {
            if (in == null) throw new Exception("Не удалось открыть файл");
            byte[] buf = new byte[65536];
            int len;
            while ((len = in.read(buf)) > 0) out.write(buf, 0, len);
        }

        PackageInfo info = context.getPackageManager().getPackageArchiveInfo(tempFile.getAbsolutePath(), 0);
        if (info == null) {
            tempFile.delete();
            throw new Exception("Файл не является корректным APK");
        }

        String ver = (info.versionName != null) ? info.versionName.replaceAll("[^a-zA-Z0-9._-]", "_") : "unknown";
        File finalFile = new File(versionsDir, "mc_" + ver + "_" + (System.currentTimeMillis() % 10000) + ".apk");
        if (!tempFile.renameTo(finalFile)) finalFile = tempFile;
        return info.versionName != null ? info.versionName : finalFile.getName();
    }

    @SuppressWarnings("deprecation")
    public List<VersionItem> listVersions() {
        List<VersionItem> result = new ArrayList<>();
        File[] files = versionsDir.listFiles((dir, name) -> name.endsWith(".apk"));
        if (files == null) return result;

        Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        PackageManager pm = context.getPackageManager();

        for (File f : files) {
            PackageInfo info = pm.getPackageArchiveInfo(f.getAbsolutePath(), 0);
            String ver = (info != null && info.versionName != null) ? info.versionName : "неизвестно";
            long mb = Math.max(1, f.length() / (1024 * 1024));
            result.add(new VersionItem(f, ver, mb));
        }
        return result;
    }

    public void installApk(Activity activity, File apkFile) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !activity.getPackageManager().canRequestPackageInstalls()) {
            Intent permIntent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.getPackageName()));
            activity.startActivity(permIntent);
            return;
        }

        Uri contentUri = FileProvider.getUriForFile(
                activity, activity.getPackageName() + ".fileprovider", apkFile);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(contentUri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        activity.startActivity(intent);
    }

    public void uninstallCurrentMinecraft(Activity activity) {
        Intent intent = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + MC_PACKAGE));
        activity.startActivity(intent);
    }

    public String getInstalledMinecraftVersion() {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(MC_PACKAGE, 0);
            return info.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    public boolean launchMinecraft() {
        Intent intent = context.getPackageManager().getLaunchIntentForPackage(MC_PACKAGE);
        if (intent == null) return false;
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
        return true;
    }
}
