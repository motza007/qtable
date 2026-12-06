package com.pmdeveloper.qtable;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Offline JSON persistence for scanned/edited tables (10 items Free / 200 items Pro).
 */
public final class TableHistoryStore {

    private static final String FILE_NAME = "qtable_history.json";
    public static final int FREE_MAX_ITEMS = 10;
    public static final int PRO_MAX_ITEMS = 200;

    private TableHistoryStore() {}

    public static List<TableGrid> loadAll(Context ctx) {
        List<TableGrid> list = new ArrayList<>();
        if (ctx == null) return list;
        File file = new File(ctx.getFilesDir(), FILE_NAME);
        if (!file.exists()) return list;
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            JSONArray arr = new JSONArray(new String(bos.toByteArray(), StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                TableGrid grid = TableGrid.fromJson(obj);
                if (grid != null) list.add(grid);
            }
        } catch (Exception ignored) {}
        return list;
    }

    public static void saveOrUpdate(Context ctx, TableGrid grid, boolean isPro) {
        if (ctx == null || grid == null) return;
        List<TableGrid> list = loadAll(ctx);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (grid.id.equals(list.get(i).id)) {
                list.remove(i);
            }
        }
        list.add(0, grid);
        int limit = isPro ? PRO_MAX_ITEMS : FREE_MAX_ITEMS;
        while (list.size() > limit) {
            list.remove(list.size() - 1);
        }
        persist(ctx, list);
    }

    public static void deleteById(Context ctx, String id) {
        if (ctx == null || id == null) return;
        List<TableGrid> list = loadAll(ctx);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (id.equals(list.get(i).id)) {
                list.remove(i);
            }
        }
        persist(ctx, list);
    }

    private static void persist(Context ctx, List<TableGrid> list) {
        File file = new File(ctx.getFilesDir(), FILE_NAME);
        File tmp = new File(ctx.getFilesDir(), FILE_NAME + ".tmp");
        try {
            JSONArray arr = new JSONArray();
            for (TableGrid g : list) arr.put(g.toJson());
            byte[] data = arr.toString().getBytes(StandardCharsets.UTF_8);
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(data);
                out.flush();
            }
            if (file.exists()) file.delete();
            tmp.renameTo(file);
        } catch (Exception ignored) {}
    }
}
