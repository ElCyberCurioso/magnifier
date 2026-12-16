package com.magnifier.ui;

import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.ui.contextmenu.ContextMenuEvent;
import burp.api.montoya.ui.contextmenu.ContextMenuItemsProvider;

import javax.swing.JMenuItem;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Adds "Analyze with Magnifier" to Burp's right-click menu (Extensions &gt; Magnifier).
 * The selected request/response pairs are handed to the supplied consumer, which runs
 * the analysis off the UI thread.
 */
public class MagnifierContextMenu implements ContextMenuItemsProvider {

    private final Consumer<List<HttpRequestResponse>> onAnalyze;

    public MagnifierContextMenu(Consumer<List<HttpRequestResponse>> onAnalyze) {
        this.onAnalyze = onAnalyze;
    }

    @Override
    public List<Component> provideMenuItems(ContextMenuEvent event) {
        List<HttpRequestResponse> selected = new ArrayList<>(event.selectedRequestResponses());
        if (selected.isEmpty()) {
            event.messageEditorRequestResponse()
                    .ifPresent(editor -> selected.add(editor.requestResponse()));
        }
        if (selected.isEmpty()) {
            return List.of();
        }
        JMenuItem item = new JMenuItem("Analyze with Magnifier");
        item.addActionListener(e -> onAnalyze.accept(selected));
        return List.of(item);
    }
}
