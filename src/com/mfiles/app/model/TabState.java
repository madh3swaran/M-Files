package com.mfiles.app.model;

/**
 * Holds navigation state for a single browser tab.
 */
public class TabState {
    public String path;
    public String title;

    public TabState(String path, String title) {
        this.path = path;
        this.title = title;
    }
}
