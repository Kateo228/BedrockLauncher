package com.my.bedrocklauncher;

import android.app.AlertDialog;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private VersionManager versionManager;
    private AddonManager addonManager;

    private TextView tvInstalledVersion;
    private ListView listVersions, listAddons;
    private View layoutVersions, layoutAddons;

    private List<VersionManager.VersionItem> versionItems = new ArrayList<>();
    private List<AddonManager.AddonItem> addonItems = new ArrayList<>();

    private final ActivityResultLauncher<String[]> apkPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                Toast.makeText(this, "Копирование APK...", Toast.LENGTH_SHORT).show();
                Executors.newSingleThreadExecutor().execute(() -> {
                    try {
                        String ver = versionManager.importApk(uri);
                        runOnUiThread(() -> {
                            Toast.makeText(this, "Добавлена версия: " + ver, Toast.LENGTH_SHORT).show();
                            refreshLists();
                        });
                    } catch (Exception e) {
                        runOnUiThread(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
                    }
                });
            });

    private final ActivityResultLauncher<String[]> addonPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                String name = queryFileName(uri);
                Executors.newSingleThreadExecutor().execute(() -> {
                    try {
                        addonManager.importAddon(uri, name);
                        runOnUiThread(() -> {
                            Toast.makeText(this, "Аддон добавлен", Toast.LENGTH_SHORT).show();
                            refreshLists();
                        });
                    } catch (Exception e) {
                        runOnUiThread(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
                    }
                });
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        versionManager = new VersionManager(this);
        addonManager = new AddonManager(this);

        tvInstalledVersion = findViewById(R.id.tvInstalledVersion);
        listVersions = findViewById(R.id.listVersions);
        listAddons = findViewById(R.id.listAddons);
        layoutVersions = findViewById(R.id.layoutVersions);
        layoutAddons = findViewById(R.id.layoutAddons);

        findViewById(R.id.btnPlay).setOnClickListener(v -> {
            if (!versionManager.launchMinecraft()) {
                Toast.makeText(this, "Minecraft не установлен — выбери APK из списка", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btnTabVersions).setOnClickListener(v -> {
            layoutVersions.setVisibility(View.VISIBLE);
            layoutAddons.setVisibility(View.GONE);
        });

        findViewById(R.id.btnTabAddons).setOnClickListener(v -> {
            layoutVersions.setVisibility(View.GONE);
            layoutAddons.setVisibility(View.VISIBLE);
        });

        findViewById(R.id.btnImportApk).setOnClickListener(v ->
                apkPicker.launch(new String[]{"application/vnd.android.package-archive", "*/*"}));

        findViewById(R.id.btnUninstallCurrent).setOnClickListener(v ->
                versionManager.uninstallCurrentMinecraft(this));

        findViewById(R.id.btnImportAddon).setOnClickListener(v ->
                addonPicker.launch(new String[]{"*/*"}));

        listVersions.setOnItemClickListener((p, v, pos, id) ->
                versionManager.installApk(this, versionItems.get(pos).file));

        listVersions.setOnItemLongClickListener((p, v, pos, id) -> {
            new AlertDialog.Builder(this)
                    .setTitle("Удалить APK из библиотеки?")
                    .setPositiveButton("Удалить", (d, w) -> {
                        versionItems.get(pos).file.delete();
                        refreshLists();
                    })
                    .setNegativeButton("Отмена", null).show();
            return true;
        });

        listAddons.setOnItemClickListener((p, v, pos, id) ->
                addonManager.applyToMinecraft(addonItems.get(pos).file));

        listAddons.setOnItemLongClickListener((p, v, pos, id) -> {
            new AlertDialog.Builder(this)
                    .setTitle("Удалить аддон из библиотеки?")
                    .setPositiveButton("Удалить", (d, w) -> {
                        addonItems.get(pos).file.delete();
                        refreshLists();
                    })
                    .setNegativeButton("Отмена", null).show();
            return true;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        String installed = versionManager.getInstalledMinecraftVersion();
        tvInstalledVersion.setText(installed != null
                ? "Установлено: Minecraft " + installed
                : "Установлено: не найден");
        refreshLists();
    }

    private void refreshLists() {
        versionItems = versionManager.listVersions();
        listVersions.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, versionItems));
        addonItems = addonManager.listAddons();
        listAddons.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, addonItems));
    }

    private String queryFileName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        }
        return "pack.mcpack";
    }
}
