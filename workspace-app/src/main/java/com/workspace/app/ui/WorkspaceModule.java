package com.workspace.app.ui;

import javafx.scene.Parent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/**
 * ADR 003 kapsamında kabuk (WorkspaceDesktopApp) tarafından yönetilen modül sözleşmesi.
 * Yeni modüller eklenirken kabuk kodunun büyümesini önler.
 */
public interface WorkspaceModule {

    String id();

    String title();

    String subtitle();

    Parent view();

    KeyCode shortcutKey();

    int badgeCount();

    default boolean showBadge() {
        return true;
    }

    default void onActivated() {
        view().requestFocus();
    }

    default void onDeactivated() {
    }

    default void onKeyPressed(KeyEvent event) {
    }

    default void onKeyTyped(KeyEvent event) {
    }

    default void dispose() {
    }
}
