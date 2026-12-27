package com.apex.ios27launcher.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Single item placed on a 4x6 iOS 27 Home Screen grid page or inside the Dock.
 */
public final class HomeItem {
    public static final int TYPE_APP = 0;
    public static final int TYPE_FOLDER = 1;
    public static final int TYPE_WIDGET_CLOCK = 2;
    public static final int TYPE_WIDGET_WEATHER = 3;
    public static final int TYPE_WIDGET_SEARCH = 4;
    public static final int TYPE_WIDGET_BATTERY = 5;
    public static final int TYPE_WIDGET_MEDIA = 6;

    public final String id;
    public final int type;
    public int page;
    public int col;
    public int row;
    public int spanX;
    public int spanY;

    // For TYPE_APP
    public String appKey;

    // For TYPE_FOLDER
    public String folderTitle;
    public final List<String> folderAppKeys = new ArrayList<>();

    public HomeItem(String id, int type, int page, int col, int row, int spanX, int spanY) {
        this.id = id;
        this.type = type;
        this.page = page;
        this.col = col;
        this.row = row;
        this.spanX = spanX;
        this.spanY = spanY;
    }

    public boolean isWidget() {
        return type >= TYPE_WIDGET_CLOCK;
    }

    public HomeItem copy() {
        HomeItem c = new HomeItem(id, type, page, col, row, spanX, spanY);
        c.appKey = appKey;
        c.folderTitle = folderTitle;
        c.folderAppKeys.addAll(folderAppKeys);
        return c;
    }

    public boolean overlaps(int otherPage, int otherCol, int otherRow, int otherSpanX, int otherSpanY) {
        if (this.page != otherPage) return false;
        return col < otherCol + otherSpanX
                && col + spanX > otherCol
                && row < otherRow + otherSpanY
                && row + spanY > otherRow;
    }
}
