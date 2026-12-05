package com.scheduler.ui;

/** A screen that can reload its data from the database (called every time it is opened). */
public interface Refreshable {
    void refresh();
}
