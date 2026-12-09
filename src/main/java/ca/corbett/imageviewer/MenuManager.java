package ca.corbett.imageviewer;

import ca.corbett.extras.EnhancedAction;
import ca.corbett.extras.io.KeyStrokeManager;
import ca.corbett.imageviewer.extensions.ImageViewerExtensionManager;
import ca.corbett.imageviewer.ui.MainWindow;
import ca.corbett.imageviewer.ui.actions.AboutAction;
import ca.corbett.imageviewer.ui.actions.ExitAction;
import ca.corbett.imageviewer.ui.actions.ImageOperationAction;
import ca.corbett.imageviewer.ui.actions.ImageSetAddAllImagesAction;
import ca.corbett.imageviewer.ui.actions.ImageSetAddImageAction;
import ca.corbett.imageviewer.ui.actions.ImageSetBrowseToSourceDirAction;
import ca.corbett.imageviewer.ui.actions.ImageSetCreateAction;
import ca.corbett.imageviewer.ui.actions.ImageSetDeleteAction;
import ca.corbett.imageviewer.ui.actions.ImageSetDeleteSourceImageAction;
import ca.corbett.imageviewer.ui.actions.ImageSetMoveImageAction;
import ca.corbett.imageviewer.ui.actions.ImageSetRemoveImageAction;
import ca.corbett.imageviewer.ui.actions.LogConsoleAction;
import ca.corbett.imageviewer.ui.actions.ManageExtensionsAction;
import ca.corbett.imageviewer.ui.actions.NextImageAction;
import ca.corbett.imageviewer.ui.actions.PreferencesAction;
import ca.corbett.imageviewer.ui.actions.PreviousImageAction;
import ca.corbett.imageviewer.ui.actions.QuickMoveEditAction;
import ca.corbett.imageviewer.ui.actions.ReloadAction;
import ca.corbett.imageviewer.ui.actions.RenameAction;
import ca.corbett.imageviewer.ui.actions.ThumbCacheStatsAction;
import ca.corbett.imageviewer.ui.imagesets.ImageSet;

import javax.swing.ImageIcon;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.tree.DefaultMutableTreeNode;
import java.awt.Component;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * A helper class that can build up menus for the main window menu bar and the image panel popup menu.
 * <p>
 * <b>Menus change based on browse mode!</b> - in the main window, we can browse images from the
 * file system or from an image set. The available options in our menus may change depending on
 * the browse mode given to setBrowseMode(). The setBrowseMode() method will update the main
 * menu bar automatically, but if you have created a popup menu to be used anywhere else
 * (main image panel, toolbar buttons, etc), then you should rebuild those menus using the
 * facilities in this class whenever the browse mode changes.
 * </p>
 * <p>
 * <b>Extensions can supply menu items!</b> - extensions will be queried for top-level menus,
 * if they supply any, and extensions can also optionally supply extra menu items for the File,
 * Edit, View, and Help menus.
 * </p>
 *
 * @author scorbo2
 * @since 2017-11-12
 */
public final class MenuManager {

    /**
     * If any menu actions use an icon, we will unconditionally scale them to this size.
     * Unlike the toolbar icons, this size is not user-configurable.
     */
    public static final int MENU_ICON_SIZE = 18;

    private final ImageViewerExtensionManager extManager;
    private final JMenuBar menuBar;
    private JMenu fileMenu;
    private JMenu editMenu;
    private JMenu viewMenu;
    private JMenu settingsMenu;
    private JMenu helpMenu;
    private MainWindow.BrowseMode browseMode;

    /**
     * Creates and builds the main menu bar using the default browse mode of FILE_SYSTEM.
     * The result can be retrieved using getMainMenuBar().
     */
    public MenuManager() {
        extManager = ImageViewerExtensionManager.getInstance();
        browseMode = MainWindow.BrowseMode.FILE_SYSTEM;
        menuBar = new JMenuBar();
        rebuildAll();
    }

    /**
     * Clears the menu bar and rebuilds it using the given browse mode.
     */
    public void setBrowseMode(MainWindow.BrowseMode mode) {
        browseMode = mode;
        rebuildAll();
    }

    /**
     * Returns the current menu bar without rebuilding it.
     */
    public JMenuBar getMainMenuBar() {
        return menuBar;
    }

    /**
     * Forces a clean and rebuild of the menu bar using the current browse mode.
     */
    public void rebuildAll() {
        rebuildMenuBar();
        rebuildFileMenu();
        rebuildEditMenu();
        rebuildViewMenu();
        rebuildSettingsMenu();
        rebuildHelpMenu();
    }

    /**
     * Builds and returns a new JPopupMenu for use on the main image panel, based on
     * the current browse mode. Unlike the main menu, this popup menu is recreated
     * every time this method is called.
     */
    public JPopupMenu buildImagePanelPopupMenu() {
        JPopupMenu imagePanelPopupMenu = new JPopupMenu();

        // Quick Move:
        List<JMenuItem> menuItems = buildImageMovementMenuItems();
        for (Component c : menuItems) {
            imagePanelPopupMenu.add(c);
        }

        imagePanelPopupMenu.addSeparator();
        menuItems = buildImageRemovalMenuItems();
        for (Component c : menuItems) {
            imagePanelPopupMenu.add(c);
        }

        imagePanelPopupMenu.addSeparator();

        if (browseMode == MainWindow.BrowseMode.FILE_SYSTEM) {
            imagePanelPopupMenu.add(buildImageSetMenu());
            imagePanelPopupMenu.add(new ImageSetAddAllImagesAction());
        }

        if (browseMode == MainWindow.BrowseMode.IMAGE_SET) {
            imagePanelPopupMenu.add(new JMenuItem(new ImageSetBrowseToSourceDirAction()));
        }

        JMenuItem renameItem = new JMenuItem(new RenameAction());
        renameItem.setAccelerator(AppConfig.getInstance().getRenameKeyStroke());
        imagePanelPopupMenu.add(renameItem);

        // Add any menu items from our extensions, if any:
        List<EnhancedAction> extensionActions = extManager.getPopupMenuActions(browseMode);
        for (EnhancedAction action : extensionActions) {
            imagePanelPopupMenu.add(buildMenuItem(action));
        }

        return imagePanelPopupMenu;
    }

    /**
     * Invoked internally to clean and rebuild the top-level menus.
     */
    private void rebuildMenuBar() {
        menuBar.removeAll();

        fileMenu = new JMenu("File");
        fileMenu.setMnemonic(KeyEvent.VK_F);
        menuBar.add(fileMenu);

        editMenu = new JMenu("Edit");
        editMenu.setMnemonic(KeyEvent.VK_E);
        menuBar.add(editMenu);

        // Any extension-provided top-level menu can go in between Edit and View:
        for (String menuName : extManager.getTopLevelMenus(browseMode)) {
            JMenu extensionMenu = new JMenu(menuName);
            List<EnhancedAction> actions = extManager.getMenuActions(menuName, browseMode);
            if (!actions.isEmpty()) {
                for (EnhancedAction action : actions) {
                    extensionMenu.add(buildMenuItem(action));
                }
                menuBar.add(extensionMenu);
            }
        }

        viewMenu = new JMenu("View");
        viewMenu.setMnemonic(KeyEvent.VK_V);
        menuBar.add(viewMenu);

        settingsMenu = new JMenu("Settings");
        settingsMenu.setMnemonic(KeyEvent.VK_S);
        menuBar.add(settingsMenu);

        helpMenu = new JMenu("Help");
        helpMenu.setMnemonic(KeyEvent.VK_H);
        menuBar.add(helpMenu);
    }

    /**
     * Invoked internally to clean and rebuild the File menu.
     */
    private void rebuildFileMenu() {
        fileMenu.removeAll();

        // Add any items to this list from our extensions, if any:
        List<EnhancedAction> actions = extManager.getMenuActions("File", browseMode);
        if (!actions.isEmpty()) {
            for (EnhancedAction action : actions) {
                fileMenu.add(buildMenuItem(action));
            }
            fileMenu.addSeparator();
        }

        JMenuItem exitItem = new JMenuItem(new ExitAction());
        exitItem.setMnemonic(KeyEvent.VK_X);
        if (AppConfig.getInstance().getExitKeyStroke() != null) {
            exitItem.setAccelerator(AppConfig.getInstance().getExitKeyStroke());
        }
        fileMenu.add(exitItem);
    }

    /**
     * Invoked internally to clean and rebuild the Edit menu.
     */
    private void rebuildEditMenu() {
        editMenu.removeAll();

        List<JMenuItem> items = buildImageMovementMenuItems();
        for (JMenuItem item : items) {
            editMenu.add(item);
        }
        editMenu.addSeparator();

        items = buildImageRemovalMenuItems();
        for (JMenuItem item : items) {
            editMenu.add(item);
        }

        editMenu.addSeparator();
        JMenuItem renameItem = new JMenuItem(new RenameAction());
        renameItem.setAccelerator(AppConfig.getInstance().getRenameKeyStroke());
        editMenu.add(renameItem);

        // Add any items to this list from our extensions, if any:
        List<EnhancedAction> actions = extManager.getMenuActions("Edit", browseMode);
        if (!actions.isEmpty()) {
            for (EnhancedAction action : actions) {
                editMenu.add(buildMenuItem(action));
            }
            editMenu.addSeparator();
        }

        editMenu.add(new JMenuItem(new PreferencesAction(MENU_ICON_SIZE)));

    }

    /**
     * Invoked internally to clean and rebuild the View menu.
     */
    private void rebuildViewMenu() {
        viewMenu.removeAll();

        JMenuItem item = new JMenuItem(new PreviousImageAction(MENU_ICON_SIZE));
        item.setMnemonic(KeyEvent.VK_P);
        item.setAccelerator(KeyStrokeManager.parseKeyStroke("left")); // can't be unassigned or reassigned
        viewMenu.add(item);

        item = new JMenuItem(new NextImageAction(MENU_ICON_SIZE));
        item.setMnemonic(KeyEvent.VK_N);
        item.setAccelerator(KeyStrokeManager.parseKeyStroke("right")); // can't be unassigned or reassigned
        viewMenu.add(item);

        item = new JMenuItem(new ReloadAction(MENU_ICON_SIZE));
        if (AppConfig.getInstance().getRefreshKeyStroke() != null) {
            item.setAccelerator(AppConfig.getInstance().getRefreshKeyStroke());
        }
        viewMenu.add(item);

        if (browseMode == MainWindow.BrowseMode.IMAGE_SET) {
            viewMenu.add(new JMenuItem(new ImageSetBrowseToSourceDirAction()));
        }

        viewMenu.addSeparator();

        // Add any items to this list from our extensions, if any:
        List<EnhancedAction> actions = extManager.getMenuActions("View", browseMode);
        if (!actions.isEmpty()) {
            for (EnhancedAction action : actions) {
                viewMenu.add(buildMenuItem(action));
            }
            viewMenu.addSeparator();
        }

        // We'll show this even if thumb caching is disabled, since it shows stats
        // and gives an option to clear the cache:
        viewMenu.add(new JMenuItem(new ThumbCacheStatsAction()));
    }

    /**
     * Invoked internally to clean and rebuild the Settings menu.
     */
    private void rebuildSettingsMenu() {
        settingsMenu.removeAll();

        // Note... we don't currently allow extensions to add menu items here, but we could.
        // For now, it's just Application preferences and Manage extensions.
        JMenuItem prefsItem = new JMenuItem(new PreferencesAction(MENU_ICON_SIZE));
        prefsItem.setMnemonic(KeyEvent.VK_P);
        settingsMenu.add(prefsItem);

        JMenuItem extensionsItem = new JMenuItem(new ManageExtensionsAction(MENU_ICON_SIZE));
        extensionsItem.setMnemonic(KeyEvent.VK_E);
        settingsMenu.add(extensionsItem);
    }

    /**
     * Invoked internally to clean and rebuild the Help menu.
     */
    private void rebuildHelpMenu() {
        helpMenu.removeAll();

        // Add any items to this list from our extensions, if any:
        List<EnhancedAction> actions = extManager.getMenuActions("Help", browseMode);
        if (!actions.isEmpty()) {
            for (EnhancedAction action : actions) {
                helpMenu.add(buildMenuItem(action));
            }
            helpMenu.addSeparator();
        }

        // LogConsole used to be under "View", but makes more sense under "Help":
        JMenuItem item = new JMenuItem(new LogConsoleAction());
        item.setMnemonic(KeyEvent.VK_L);
        helpMenu.add(item);

        // About:
        JMenuItem aboutItem = new JMenuItem(new AboutAction(MENU_ICON_SIZE));
        aboutItem.setMnemonic(KeyEvent.VK_A);
        if (AppConfig.getInstance().getAboutKeyStroke() != null) {
            aboutItem.setAccelerator(AppConfig.getInstance().getAboutKeyStroke());
        }
        helpMenu.add(aboutItem);
    }

    /**
     * Invoked internally to build the image movement menu items based on the current browse mode.
     * <p>
     * In filesystem mode, these options are quite broad: single images, whole selections, and
     * entire directories may each be moved, copied, or symlinked to a pre-configured Quick Move
     * destination. Each of the move, copy, and link families can individually be enabled or
     * disabled via application settings.
     * </p>
     * <p>
     * In image set mode, the options are narrower - see
     * {@link #buildImageSetMovementMenuItems(List)} for exactly what is offered there and, more
     * importantly, what is deliberately left out and why.
     * </p>
     * <p>
     * The "enable image move/copy/link operations" preferences govern <b>file system</b>
     * mutations only. Image-set membership operations merely edit which sets reference a file,
     * so they are not governed by those settings in either browse mode.
     * </p>
     */
    public List<JMenuItem> buildImageMovementMenuItems() {
        List<JMenuItem> menuList = new ArrayList<>();

        if (browseMode == MainWindow.BrowseMode.FILE_SYSTEM) {
            JMenu moveImageMenu = new JMenu("Quick Move this image...");
            JMenu moveAllImagesMenu = new JMenu("Quick Move all images in this directory...");
            JMenu moveDirMenu = new JMenu("Quick Move this directory...");
            JMenu copyImageMenu = new JMenu("Copy this image...");
            JMenu copyAllImagesMenu = new JMenu("Copy all images in this directory...");
            JMenu copyDirMenu = new JMenu("Copy this directory...");
            JMenu linkImageMenu = new JMenu("Link this image...");
            JMenu linkAllImagesMenu = new JMenu("Link all images in this directory...");
            JMenu linkDirMenu = new JMenu("Link this directory...");

            menuList.add(moveImageMenu);
            menuList.add(moveAllImagesMenu);
            menuList.add(moveDirMenu);
            moveImageMenu.setVisible(AppConfig.getInstance().isQuickMoveEnabled());
            moveAllImagesMenu.setVisible(AppConfig.getInstance().isQuickMoveEnabled());
            moveDirMenu.setVisible(AppConfig.getInstance().isQuickMoveEnabled());

            menuList.add(copyImageMenu);
            menuList.add(copyAllImagesMenu);
            menuList.add(copyDirMenu);
            copyImageMenu.setVisible(AppConfig.getInstance().isQuickCopyEnabled());
            copyAllImagesMenu.setVisible(AppConfig.getInstance().isQuickCopyEnabled());
            copyDirMenu.setVisible(AppConfig.getInstance().isQuickCopyEnabled());

            menuList.add(linkImageMenu);
            menuList.add(linkAllImagesMenu);
            menuList.add(linkDirMenu);
            linkImageMenu.setVisible(AppConfig.getInstance().isQuickLinkEnabled());
            linkAllImagesMenu.setVisible(AppConfig.getInstance().isQuickLinkEnabled());
            linkDirMenu.setVisible(AppConfig.getInstance().isQuickLinkEnabled());

            QuickMoveManager.TreeNode rootNode = QuickMoveManager.getInstance().getRootNode();

            if (rootNode != null && rootNode.getChildCount() > 0) {

                if (AppConfig.getInstance().isQuickMoveEnabled()) {
                    buildImageOperationMenuRecursive(rootNode, rootNode, moveImageMenu,
                                                     ImageOperation.moveSingleImage());
                    buildImageOperationMenuRecursive(rootNode, rootNode, moveAllImagesMenu,
                                                     ImageOperation.moveAllImages());
                    buildImageOperationMenuRecursive(rootNode, rootNode, moveDirMenu, ImageOperation.moveDirectory());
                }

                if (AppConfig.getInstance().isQuickCopyEnabled()) {
                    buildImageOperationMenuRecursive(rootNode, rootNode, copyImageMenu,
                                                     ImageOperation.copySingleImage());
                    buildImageOperationMenuRecursive(rootNode, rootNode, copyAllImagesMenu,
                                                     ImageOperation.copyAllImages());
                    buildImageOperationMenuRecursive(rootNode, rootNode, copyDirMenu, ImageOperation.copyDirectory());
                }

                if (AppConfig.getInstance().isQuickLinkEnabled()) {
                    buildImageOperationMenuRecursive(rootNode, rootNode, linkImageMenu,
                                                     ImageOperation.linkSingleImage());
                    buildImageOperationMenuRecursive(rootNode, rootNode, linkAllImagesMenu,
                                                     ImageOperation.linkAllImages());
                    buildImageOperationMenuRecursive(rootNode, rootNode, linkDirMenu, ImageOperation.linkDirectory());
                }
            }

            menuList.add(new JMenuItem(new QuickMoveEditAction()));
        }

        else {
            buildImageSetMovementMenuItems(menuList);
        }

        return menuList;
    }

    /**
     * Creates and returns a list of "image removal" menu items. What we mean by "removal" depends on the
     * current browse mode. In filesystem mode, removal means deleting files or directories from disk.
     * In image set mode, removal means removing the image from the image set, deleting the source image file,
     * or deleting the entire image set.
     */
    public List<JMenuItem> buildImageRemovalMenuItems() {
        List<JMenuItem> menuList = new ArrayList<>();

        if (browseMode == MainWindow.BrowseMode.FILE_SYSTEM) {
            JMenuItem deleteItem = new JMenuItem(
                    new ImageOperationAction("Delete this image", ImageOperation.deleteSingleImage()));
            deleteItem.setAccelerator(KeyStrokeManager.parseKeyStroke("del")); // can't be unassigned or reassigned
            menuList.add(deleteItem);
            menuList.add(new JMenuItem(
                    new ImageOperationAction("Delete all images in this directory", ImageOperation.deleteAllImages())));
            menuList.add(
                    new JMenuItem(new ImageOperationAction("Delete this directory", ImageOperation.deleteDirectory())));
        }

        else {
            menuList.add(new JMenuItem(new ImageSetRemoveImageAction(MENU_ICON_SIZE)));
            JMenuItem menuItem = new JMenuItem(new ImageSetDeleteSourceImageAction(MENU_ICON_SIZE));
            menuItem.setAccelerator(AppConfig.getInstance().getDeleteSourceKeyStroke());
            menuList.add(menuItem);
            menuList.add(new JMenuItem(new ImageSetDeleteAction(MENU_ICON_SIZE)));
        }

        return menuList;
    }

    /**
     * Interrogates the current list of ImageSets to build out an "add to image set" menu.
     */
    public static JMenu buildImageSetMenu() {
        JMenu menu = new JMenu("Add to image set...");
        List<DefaultMutableTreeNode> topLevelNodes = MainWindow.getInstance().getImageSetPanel().getTopLevelNodes();
        for (DefaultMutableTreeNode topLevelNode : topLevelNodes) {
            buildImageSetMenuRecursive(topLevelNode, menu);
        }
        menu.add(new JMenuItem(new ImageSetCreateAction()));
        return menu;
    }

    /**
     * Invoked internally to build the image movement menu items for image set browse mode.
     * <p>
     * Two fundamentally different kinds of operation are offered here, and they deliberately
     * share no configuration:
     * </p>
     * <ul>
     *     <li><b>Set membership operations</b> - moving or copying the current image between
     *     image sets. These only edit which sets reference a file; not a single byte is written
     *     to disk. They are intentionally <i>not</i> gated by the "enable image move/copy/link
     *     operations" preferences, which govern file system mutations. Those actions share a
     *     verb with the file system operations, but they are not the same operation, so there is
     *     no conflict to resolve.</li>
     *     <li><b>File system operations</b> - copying or symlinking the current image either to
     *     a pre-configured Quick Move destination or to an arbitrary directory of the user's
     *     choosing. These are the same operations, dispatched through the same actions, as in
     *     filesystem browse mode - so they honour the same enable-copy and enable-link
     *     preferences, and re-purpose the same Quick Move destination tree.</li>
     * </ul>
     * <p>
     *     <b>Move-to-directory is deliberately absent, and this is not an oversight.</b>
     *     A move is the one single-image operation whose post-processing assumes filesystem
     *     browsing. On success, ImageOperationHandler.moveImage() calls
     *     MainWindow.selectedImageRemoved(), which while browsing image sets drops the current
     *     thumbnail out of the visible set - in the same breath in which
     *     ImageSetManager.imageMoved() re-points that very same set at the file's new location.
     *     Those two outcomes contradict one another, and deciding which should win is a design
     *     question rather than an implementation detail. Presenting a move option here today
     *     would offer an operation that appears to undo itself in the image set panel.
     * </p>
     * <p>
     *     Copy and symlink do not suffer from this: neither touches the set's membership, and
     *     neither is followed by a selectedImageRemoved() call.
     * </p>
     * <p>
     *     Bulk payloads are absent for a related reason: an image set's members have no shared
     *     source directory, so the batch name-conflict resolution and bookkeeping that make
     *     "all images in this directory" and "this directory" coherent in filesystem mode have
     *     no meaningful analogue here.
     * </p>
     */
    private void buildImageSetMovementMenuItems(List<JMenuItem> menuList) {
        // Set membership operations. Untouched by the file system operation preferences - see above.
        menuList.add(new JMenuItem(new ImageSetMoveImageAction(true)));
        menuList.add(new JMenuItem(new ImageSetMoveImageAction(false)));

        QuickMoveManager.TreeNode rootNode = QuickMoveManager.getInstance().getRootNode();

        if (AppConfig.getInstance().isQuickCopyEnabled()) {
            addQuickMoveDestinationMenu(menuList, "Copy this image...",
                    ImageOperation.copySingleImage(), rootNode);
            addArbitraryDirectoryMenuItem(menuList, "Copy this image to directory...",
                    ImageOperation.copySingleImage());
        }

        if (AppConfig.getInstance().isQuickLinkEnabled()) {
            addQuickMoveDestinationMenu(menuList, "Link this image...",
                    ImageOperation.linkSingleImage(), rootNode);
            addArbitraryDirectoryMenuItem(menuList, "Link this image to directory...",
                    ImageOperation.linkSingleImage());
        }

        // Destination configuration is reachable from either browse mode now that both of them
        // offer Quick Move menus - a user with nothing configured would otherwise see bare menus.
        menuList.add(new JMenuItem(new QuickMoveEditAction()));
    }

    /**
     * Invoked internally to add a submenu of pre-configured Quick Move destinations for the given
     * single-image operation. When the user has not configured any destinations, no menu is added
     * at all rather than an empty one - callers are expected to pair this with an
     * {@link #addArbitraryDirectoryMenuItem(List, String, ImageOperation)} so the operation stays
     * reachable.
     */
    private static void addQuickMoveDestinationMenu(List<JMenuItem> menuList, String label,
                                                    ImageOperation imageOp,
                                                    QuickMoveManager.TreeNode rootNode) {
        if (rootNode == null || rootNode.getChildCount() == 0) {
            return;
        }

        JMenu menu = new JMenu(label);
        // The arbitrary-directory route is offered as a sibling of this menu rather than buried
        // inside it, so that it survives having no configured destinations.
        buildImageOperationMenuRecursive(rootNode, rootNode, menu, imageOp, false);
        menuList.add(menu);
    }

    /**
     * Invoked internally to add a menu item performing the given operation against a destination
     * directory the user picks themselves. The operation is intentionally left with a null
     * destination, which is the signal ImageOperationAction uses to present a directory chooser.
     */
    private static void addArbitraryDirectoryMenuItem(List<JMenuItem> menuList, String label,
                                                      ImageOperation imageOp) {
        menuList.add(new JMenuItem(new ImageOperationAction(label, imageOp)));
    }

    /**
     * Invoked internally to recurse through the given tree node and generate menu items as
     * appropriate for the given ImageOperation into the given JMenu. An arbitrary-directory
     * "To directory..." option is appended at the root level.
     */
    private static void buildImageOperationMenuRecursive(QuickMoveManager.TreeNode rootNode, QuickMoveManager.TreeNode node, JMenu menu, ImageOperation imageOp) {
        buildImageOperationMenuRecursive(rootNode, node, menu, imageOp, true);
    }

    /**
     * Invoked internally to recurse through the given tree node and generate menu items as
     * appropriate for the given ImageOperation into the given JMenu.
     *
     * @param rootNode                    The root of the Quick Move destination tree, used to
     *                                    recognise when recursion has reached the top level.
     * @param node                        The QuickMoveManager.TreeNode in question
     * @param menu                        The JMenu which will receive all menu items.
     * @param imageOp                     The ImageOperation to perform when a menu item is selected.
     * @param includeArbitraryDirectory   Whether to append a "To directory..." item at the root
     *                                    level. Callers that already offer their own explicit
     *                                    arbitrary-directory item pass false to avoid presenting
     *                                    the same escape hatch twice.
     */
    private static void buildImageOperationMenuRecursive(QuickMoveManager.TreeNode rootNode, QuickMoveManager.TreeNode node, JMenu menu, ImageOperation imageOp, boolean includeArbitraryDirectory) {
        if (node != null && node.getChildCount() > 0) {
            for (int i = 0; i < node.getChildCount(); i++) {
                QuickMoveManager.TreeNode childNode = (QuickMoveManager.TreeNode)node.getChildAt(i);
                if (childNode.getChildCount() > 0) {
                    JMenu subMenu = new JMenu(childNode.toString());
                    buildImageOperationMenuRecursive(rootNode, childNode, subMenu, imageOp, includeArbitraryDirectory);
                    menu.add(subMenu);
                }
                else if (childNode.getDirectory() != null) {
                    ImageOperation op = imageOp.copy();
                    op.setDestination(childNode.getDirectory());
                    menu.add(new JMenuItem(new ImageOperationAction(childNode.toString(), op)));
                }
            }

            // If we're at the root level, also add an option for performing this operation
            // to some arbitrary directory:
            if (includeArbitraryDirectory && node == rootNode) {
                menu.add(new JMenuItem(new ImageOperationAction("To directory...", imageOp)));
            }
        }
    }

    /**
     * Invoked internally to recurse through the given tree node and generate menu items
     * for adding images to image sets. This is only invoked in image set browse mode.
     */
    private static void buildImageSetMenuRecursive(DefaultMutableTreeNode node, JMenu menu) {
        if (node != null && node.getChildCount() > 0) {
            JMenu subMenu = new JMenu(node.getUserObject().toString());
            menu.add(subMenu);
            for (int i = 0; i < node.getChildCount(); i++) {
                buildImageSetMenuRecursive((DefaultMutableTreeNode)node.getChildAt(i), subMenu);
            }
        }
        else if (node != null && (node.getUserObject() instanceof ImageSet)) {
            menu.add(new ImageSetAddImageAction((ImageSet)node.getUserObject()));
        }
    }

    /**
     * Invoked internally to build a JMenuItem from an EnhancedAction, scaling its icon
     * to our MENU_ICON_SIZE if needed. If the given action has no icon, no icon is set.
     */
    private JMenuItem buildMenuItem(EnhancedAction action) {
        JMenuItem item = new JMenuItem(action);
        if (action.getIcon() != null) {
            ImageIcon icon = ImageViewerResources.scaleIcon((ImageIcon)action.getIcon(), MENU_ICON_SIZE);
            item.setIcon(icon);
        }
        return item;
    }
}
