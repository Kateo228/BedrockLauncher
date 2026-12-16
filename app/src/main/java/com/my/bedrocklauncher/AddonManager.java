package com.my.bedrocklauncher;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class AddonManager {
    private final Context context;
    private final File addonsDir;

    public static class AddonItem {
        public final File file;
        public final String title;
        public final String description;

        public AddonItem(File file, String title, String description) {
            this.file = file;
            this.title = title;
            this.description = description;
        }

        @Override
        public String toString() {
            return title + "\n" + (description.isEmpty() ? file.getName() : description);
        }
    }

    public AddonManager(Context context) {
        this.context = context;
        this.addonsDir = new File(context.getFilesDir(), "addons");
        if (!addonsDir.exists()) addonsDir.mkdirs();
    }

    public File importAddon(Uri uri, String originalName) throws Exception {
        String safeName = (originalName != null && !originalName.isEmpty())
                ? originalName.replaceAll("[^a-zA-Z0-9._-]", "_")
                : "pack_" + System.currentTimeMillis() + ".mcpack";
        File target = new File(addonsDir, safeName);

        try (InputStream in = context.getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(target)) {
            if (in == null) throw new Exception("Не удалось прочитать файл");
            byte[] buf = new byte[32768];
            int len;
            while ((len = in.read(buf)) > 0) out.write(buf, 0, len);
        }
        return target;
    }

    public List<AddonItem> listAddons() {
        List<AddonItem> list = new ArrayList<>();
        File[] files = addonsDir.listFiles();
        if (files == null) return list;
        for (File f : files) list.add(readPackInfo(f));
        return list;
    }

    private AddonItem readPackInfo(File file) {
        String title = file.getName();
        String desc = "";
        try (ZipFile zip = new ZipFile(file)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.getName().endsWith("manifest.json")) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(zip.getInputStream(entry)))) {
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line);
                    }
                    JSONObject json = new JSONObject(sb.toString());
                    JSONObject header = json.optJSONObject("header");
                    if (header != null) {
                        String name = header.optString("name", title).replaceAll("§.", "");
                        String d = header.optString("description", "").replaceAll("§.", "");
                        if (!name.isEmpty()) title = name;
                        desc = d;
                    }
                    break;
                }
            }
        } catch (Exception ignored) {
        }
        return new AddonItem(file, title, desc);
    }

    public void applyToMinecraft(File addonFile) {
        Uri uri = FileProvider.getUriForFile(
                context, context.getPackageName() + ".fileprovider", addonFile);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/octet-stream");
        intent.setPackage(VersionManager.MC_PACKAGE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);

        if (intent.resolveActivity(context.getPackageManager()) != null) {
            context.startActivity(intent);
        } else {
            intent.setPackage(null);
            Intent chooser = Intent.createChooser(intent, "Открыть в Minecraft");
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(chooser);
        }
    }
}
