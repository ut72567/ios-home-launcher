package com.apex.ios27launcher.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.apex.ios27launcher.model.AppEntry;
import com.apex.ios27launcher.model.HomeItem;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Manages the 4x6 iOS 27 Home Screen layout, Dock items, Folders, persistence,
 * and iOS 27 Undo / Redo layout history stacks.
 *
 * Page 0 mirrors the attached iOS 27 reference composition:
 *   Top-left 2x2:     4 apps
 *   Top-right 2x2:    Rounded-perimeter Tick Digital Clock Widget
 *   Middle-left 2x2:  Live Weather Glass Widget
 *   Middle-right 2x2: 4 apps
 *   Bottom-left 2x2:  4 apps
 *   Bottom-right 2x2: Search / Browser Glass Widget ("Search or type URL")
 */
public final class LayoutStore {
    public static final int COLS = 4;
    public static final int ROWS = 6;
    public static final int DOCK_SIZE = 4;

    private static final String PREF_KEY = "home_layout_json_v1";
    private static final int MAX_HISTORY = 16;

    private final SharedPreferences prefs;
    private final List<HomeItem> items = new ArrayList<>();
    private final List<String> dockKeys = new ArrayList<>();
    private final Deque<String> undoStack = new ArrayDeque<>();
    private final Deque<String> redoStack = new ArrayDeque<>();

    public LayoutStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences("ios27_layout_store", Context.MODE_PRIVATE);
    }

    public List<HomeItem> getItems() {
        return items;
    }

    public List<String> getDockKeys() {
        return dockKeys;
    }

    public int getPageCount() {
        int maxPage = 0;
        for (HomeItem item : items) {
            if (item.page > maxPage) maxPage = item.page;
        }
        return maxPage + 1;
    }

    public List<HomeItem> getItemsForPage(int page) {
        List<HomeItem> out = new ArrayList<>();
        for (HomeItem item : items) {
            if (item.page == page) out.add(item);
        }
        return out;
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public void pushUndoSnapshot() {
        undoStack.push(serialize());
        while (undoStack.size() > MAX_HISTORY) undoStack.removeLast();
        redoStack.clear();
    }

    public boolean undo() {
        if (undoStack.isEmpty()) return false;
        redoStack.push(serialize());
        deserialize(undoStack.pop());
        save();
        return true;
    }

    public boolean redo() {
        if (redoStack.isEmpty()) return false;
        undoStack.push(serialize());
        deserialize(redoStack.pop());
        save();
        return true;
    }

    public void loadOrSeed(AppRepository repo) {
        String raw = prefs.getString(PREF_KEY, null);
        if (raw != null && !raw.isEmpty() && deserialize(raw) && !items.isEmpty()) {
            // Prune uninstalled apps gently while preserving widgets/folders
            reconcileWithInstalled(repo);
            return;
        }
        seedDefaultReferenceLayout(repo);
        save();
    }

    public void resetToReferenceLayout(AppRepository repo) {
        pushUndoSnapshot();
        seedDefaultReferenceLayout(repo);
        save();
    }

    public void save() {
        prefs.edit().putString(PREF_KEY, serialize()).apply();
    }

    public HomeItem findItemById(String id) {
        for (HomeItem h : items) {
            if (h.id.equals(id)) return h;
        }
        return null;
    }

    public boolean placeWidget(int widgetType, int spanX, int spanY) {
        pushUndoSnapshot();
        int targetPage = 0;
        for (int p = 0; p < getPageCount() + 1; p++) {
            for (int r = 0; r <= ROWS - spanY; r++) {
                for (int c = 0; c <= COLS - spanX; c++) {
                    if (isAreaFree(p, c, r, spanX, spanY, null)) {
                        HomeItem w = new HomeItem("w_" + UUID.randomUUID().toString(), widgetType, p, c, r, spanX, spanY);
                        items.add(w);
                        save();
                        return true;
                    }
                }
            }
            targetPage = p + 1;
        }
        HomeItem w = new HomeItem("w_" + UUID.randomUUID().toString(), widgetType, targetPage, 0, 0, spanX, spanY);
        items.add(w);
        save();
        return true;
    }

    public boolean isAreaFree(int page, int col, int row, int spanX, int spanY, String ignoreId) {
        if (col < 0 || row < 0 || col + spanX > COLS || row + spanY > ROWS) return false;
        for (HomeItem h : items) {
            if (ignoreId != null && ignoreId.equals(h.id)) continue;
            if (h.overlaps(page, col, row, spanX, spanY)) return false;
        }
        return true;
    }

    public void moveOrSwap(HomeItem dragged, int newPage, int newCol, int newRow) {
        if (dragged == null) return;
        newCol = Math.max(0, Math.min(COLS - dragged.spanX, newCol));
        newRow = Math.max(0, Math.min(ROWS - dragged.spanY, newRow));
        if (dragged.page == newPage && dragged.col == newCol && dragged.row == newRow) return;

        pushUndoSnapshot();
        if (isAreaFree(newPage, newCol, newRow, dragged.spanX, dragged.spanY, dragged.id)) {
            dragged.page = newPage;
            dragged.col = newCol;
            dragged.row = newRow;
            save();
            return;
        }

        // If dropping a 1x1 app onto another 1x1 app, swap positions cleanly
        if (dragged.spanX == 1 && dragged.spanY == 1) {
            HomeItem occupant = findOccupant(newPage, newCol, newRow, dragged.id);
            if (occupant != null && occupant.spanX == 1 && occupant.spanY == 1) {
                int oldP = dragged.page, oldC = dragged.col, oldR = dragged.row;
                dragged.page = occupant.page;
                dragged.col = occupant.col;
                dragged.row = occupant.row;
                occupant.page = oldP;
                occupant.col = oldC;
                occupant.row = oldR;
                save();
            }
        }
    }

    public void removeItem(HomeItem item) {
        if (item == null) return;
        pushUndoSnapshot();
        items.remove(item);
        save();
    }

    private HomeItem findOccupant(int page, int col, int row, String ignoreId) {
        for (HomeItem h : items) {
            if (ignoreId != null && ignoreId.equals(h.id)) continue;
            if (h.overlaps(page, col, row, 1, 1)) return h;
        }
        return null;
    }

    private void seedDefaultReferenceLayout(AppRepository repo) {
        items.clear();
        dockKeys.clear();
        List<AppEntry> all = repo.getAllApps();
        Set<String> used = new HashSet<>();

        // 1. Pick smart 4 Dock apps (Phone, Music, Photos/Gallery, Camera/Browser)
        AppEntry phone = repo.findFirstMatching("dialer", "phone", "telecom");
        AppEntry music = repo.findFirstMatching("music", "spotify", "ytmusic", "audio");
        AppEntry photos = repo.findFirstMatching("photos", "gallery", "image");
        AppEntry camera = repo.findFirstMatching("camera", "browser", "chrome");
        AppEntry[] dockCandidates = {phone, music, photos, camera};
        for (AppEntry c : dockCandidates) {
            if (c != null && !used.contains(c.getKey()) && dockKeys.size() < DOCK_SIZE) {
                dockKeys.add(c.getKey());
                used.add(c.getKey());
            }
        }
        for (AppEntry a : all) {
            if (dockKeys.size() >= DOCK_SIZE) break;
            if (!used.contains(a.getKey())) {
                dockKeys.add(a.getKey());
                used.add(a.getKey());
            }
        }

        // 2. Seed exact Page 0 iOS 27 Reference Widgets!
        items.add(new HomeItem("widget_clock_0", HomeItem.TYPE_WIDGET_CLOCK, 0, 2, 0, 2, 2));
        items.add(new HomeItem("widget_weather_0", HomeItem.TYPE_WIDGET_WEATHER, 0, 0, 2, 2, 2));
        items.add(new HomeItem("widget_search_0", HomeItem.TYPE_WIDGET_SEARCH, 0, 2, 4, 2, 2));

        // 3. Fill the 12 curated app slots on Page 0 matching the reference rhythm
        int[][] page0Slots = {
                {0, 0}, {1, 0}, {0, 1}, {1, 1}, // Top-left 2x2
                {2, 2}, {3, 2}, {2, 3}, {3, 3}, // Mid-right 2x2
                {0, 4}, {1, 4}, {0, 5}, {1, 5}  // Bottom-left 2x2
        };

        String[][] preferred = {
                {"slack", "discord", "teams", "chat"},
                {"settings", "preferences", "clock"},
                {"youtube", "video", "netflix"},
                {"google", "search", "assistant", "gemini"},
                {"telegram", "signal", "messenger"},
                {"docs", "notes", "keep", "notion"},
                {"whatsapp", "messages", "sms"},
                {"snapchat", "viber", "line", "phone"},
                {"threads", "instagram", "twitter", "x"},
                {"gmail", "mail", "outlook"},
                {"maps", "drive", "files", "explorer"},
                {"chatgpt", "claude", "calculator", "calendar"}
        };

        int slotIdx = 0;
        for (int i = 0; i < preferred.length && slotIdx < page0Slots.length; i++) {
            AppEntry match = repo.findFirstMatching(preferred[i]);
            if (match != null && !used.contains(match.getKey())) {
                HomeItem hi = new HomeItem("app_" + slotIdx, HomeItem.TYPE_APP, 0, page0Slots[slotIdx][0], page0Slots[slotIdx][1], 1, 1);
                hi.appKey = match.getKey();
                items.add(hi);
                used.add(match.getKey());
                slotIdx++;
            }
        }

        // Fill remaining Page 0 slots with other installed apps
        for (AppEntry a : all) {
            if (slotIdx >= page0Slots.length) break;
            if (!used.contains(a.getKey())) {
                HomeItem hi = new HomeItem("app_" + slotIdx, HomeItem.TYPE_APP, 0, page0Slots[slotIdx][0], page0Slots[slotIdx][1], 1, 1);
                hi.appKey = a.getKey();
                items.add(hi);
                used.add(a.getKey());
                slotIdx++;
            }
        }

        // 4. Add remaining installed apps cleanly on Page 1+ (row 0 = Battery + Media showcase cards on Page 1!)
        int page = 1;
        int col = 0;
        int row = 2;
        if (!all.isEmpty()) {
            items.add(new HomeItem("widget_battery_1", HomeItem.TYPE_WIDGET_BATTERY, 1, 0, 0, 2, 2));
            items.add(new HomeItem("widget_media_1", HomeItem.TYPE_WIDGET_MEDIA, 1, 2, 0, 2, 2));
        }

        int appSeq = 100;
        for (AppEntry a : all) {
            if (used.contains(a.getKey())) continue;
            HomeItem hi = new HomeItem("app_" + (appSeq++), HomeItem.TYPE_APP, page, col, row, 1, 1);
            hi.appKey = a.getKey();
            items.add(hi);
            used.add(a.getKey());
            col++;
            if (col >= COLS) {
                col = 0;
                row++;
                if (row >= ROWS) {
                    row = 0;
                    page++;
                }
            }
        }
    }

    private void reconcileWithInstalled(AppRepository repo) {
        List<HomeItem> toRemove = new ArrayList<>();
        Set<String> present = new HashSet<>(dockKeys);
        for (HomeItem hi : items) {
            if (hi.type == HomeItem.TYPE_APP) {
                if (repo.getByKey(hi.appKey) == null) {
                    toRemove.add(hi);
                } else {
                    present.add(hi.appKey);
                }
            }
        }
        items.removeAll(toRemove);
        // Append any newly installed apps onto last page
        for (AppEntry a : repo.getAllApps()) {
            if (!present.contains(a.getKey())) {
                placeAppOnNextFreeSlot(a.getKey());
                present.add(a.getKey());
            }
        }
    }

    private void placeAppOnNextFreeSlot(String appKey) {
        int startPage = Math.max(1, getPageCount() - 1);
        for (int p = startPage; p < startPage + 3; p++) {
            for (int r = 0; r < ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    if (isAreaFree(p, c, r, 1, 1, null)) {
                        HomeItem hi = new HomeItem("app_" + UUID.randomUUID().toString(), HomeItem.TYPE_APP, p, c, r, 1, 1);
                        hi.appKey = appKey;
                        items.add(hi);
                        return;
                    }
                }
            }
        }
    }

    private String serialize() {
        try {
            JSONObject root = new JSONObject();
            JSONArray dockArr = new JSONArray();
            for (String k : dockKeys) dockArr.put(k);
            root.put("dock", dockArr);

            JSONArray arr = new JSONArray();
            for (HomeItem h : items) {
                JSONObject o = new JSONObject();
                o.put("id", h.id);
                o.put("type", h.type);
                o.put("page", h.page);
                o.put("col", h.col);
                o.put("row", h.row);
                o.put("spanX", h.spanX);
                o.put("spanY", h.spanY);
                if (h.appKey != null) o.put("appKey", h.appKey);
                if (h.folderTitle != null) o.put("folderTitle", h.folderTitle);
                if (!h.folderAppKeys.isEmpty()) {
                    JSONArray f = new JSONArray();
                    for (String fk : h.folderAppKeys) f.put(fk);
                    o.put("folderApps", f);
                }
                arr.put(o);
            }
            root.put("items", arr);
            return root.toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    private boolean deserialize(String raw) {
        try {
            JSONObject root = new JSONObject(raw);
            List<String> newDock = new ArrayList<>();
            JSONArray dockArr = root.optJSONArray("dock");
            if (dockArr != null) {
                for (int i = 0; i < dockArr.length(); i++) {
                    newDock.add(dockArr.getString(i));
                }
            }
            List<HomeItem> newItems = new ArrayList<>();
            JSONArray arr = root.optJSONArray("items");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    HomeItem hi = new HomeItem(
                            o.getString("id"),
                            o.getInt("type"),
                            o.getInt("page"),
                            o.getInt("col"),
                            o.getInt("row"),
                            o.getInt("spanX"),
                            o.getInt("spanY")
                    );
                    hi.appKey = o.optString("appKey", null);
                    hi.folderTitle = o.optString("folderTitle", null);
                    JSONArray f = o.optJSONArray("folderApps");
                    if (f != null) {
                        for (int j = 0; j < f.length(); j++) {
                            hi.folderAppKeys.add(f.getString(j));
                        }
                    }
                    newItems.add(hi);
                }
            }
            dockKeys.clear();
            dockKeys.addAll(newDock);
            items.clear();
            items.addAll(newItems);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
