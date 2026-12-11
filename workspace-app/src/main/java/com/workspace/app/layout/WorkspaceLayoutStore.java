package com.workspace.app.layout;

import java.util.List;

/**
 * UI katmanının somut depolama adaptörüne (adapter) bağımlı olmadan
 * çalışma alanı profillerini ve Bento widget dizilimini yönetmesini sağlayan arayüz.
 */
public interface WorkspaceLayoutStore {

    String activeWorkspace();

    List<String> workspaceNames();

    List<String> widgetsFor(String workspaceName);

    void selectWorkspace(String workspaceName);

    void setWidgets(String workspaceName, List<String> widgetIds);
}
