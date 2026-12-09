package ca.corbett.imageviewer.ui.actions;

import ca.corbett.extras.EnhancedAction;
import ca.corbett.imageviewer.AppConfig;
import ca.corbett.imageviewer.ImageViewerResources;
import ca.corbett.imageviewer.ui.MainWindow;
import ca.corbett.imageviewer.ui.imagesets.ImageSet;
import ca.corbett.imageviewer.ui.imagesets.ImageSetManager;

import javax.swing.ImageIcon;
import javax.swing.JOptionPane;
import java.awt.event.ActionEvent;

/**
 * Represents an action to delete the currently selected ImageSet, if any.
 * <p>
 * A confirmation dialog is shown before anything is removed. Because a branch of the image set
 * tree is deleted along with everything underneath it, the prompt reports how many image sets
 * and images are actually about to disappear rather than merely asking about the node clicked.
 * </p>
 * <p>
 * Deleting an image set never touches the underlying image files on disk - see
 * {@link ImageSetDeleteSourceImageAction} for the action that does.
 * </p>
 *
 * @author <a href="https://github.com/scorbo2">scorbo2</a>
 * @since ImageViewer 2.2
 */
public class ImageSetDeleteAction extends EnhancedAction {

    private static final String NAME = "Delete this image set";

    public ImageSetDeleteAction() {
        this(AppConfig.getInstance().getMiniToolbarIconSize());
    }

    public ImageSetDeleteAction(int iconSize) {
        super(NAME);
        setTooltip(NAME);

        // Debatable, but let's not use the scary red nuke icon for image set deletions.
        // We'll use the regular delete icon instead, and reserve the nuke icon for operations
        // that actually remove image files from disk. This way they are visually distinct.
        setIcon(new ImageIcon(ImageViewerResources.getIconDelete(iconSize)));
    }

    @Override
    public void actionPerformed(ActionEvent actionEvent) {
        String selectedPath = MainWindow.getInstance().getImageSetPanel().getSelectedPath();
        if (selectedPath == null || selectedPath.length() <= 1) {
            MainWindow.getInstance().showMessageDialog("Delete image set", "Nothing selected.");
            return;
        }

        // Is this branch locked?
        ImageSetManager imageSetManager = MainWindow.getInstance().getImageSetManager();
        if (imageSetManager.isBranchLocked(selectedPath)) {
            MainWindow.getInstance().showMessageDialog("Delete image set",
                                                       "One ore more image sets in this branch of "
                                                       + "the tree are locked and cannot be deleted.");
            return;
        }

        // Prompt to confirm first! This is a one-click, unrecoverable operation reachable from
        // an always-visible toolbar button, so it deserves a speed bump.
        if (JOptionPane.showConfirmDialog(MainWindow.getInstance(),
                                          buildConfirmationMessage(selectedPath),
                                          "Confirm delete image set",
                                          JOptionPane.YES_NO_OPTION,
                                          JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            return;
        }

        // Nuke it:
        imageSetManager.remove(selectedPath);

        // Reload the tree
        MainWindow.getInstance().getImageSetPanel().resync();
        MainWindow.getInstance().rebuildMenus();
        MainWindow.getInstance().setImageSet(null);
    }

    /**
     * Builds the confirmation prompt for the given tree path, spelling out how much of the tree
     * is about to vanish.
     * <p>
     * Image set "folders" are not real containers - a branch exists only because some set's
     * fully qualified name happens to share a prefix with it. Deleting a parent node therefore
     * cascades to every set beneath it, so a bare "Delete this image set?" badly undersells the
     * damage when the user has clicked a parent, which is precisely the mis-click this dialog
     * exists to catch.
     * </p>
     *
     * @param selectedPath The tree path the user asked to delete.
     * @return The message to display in the confirmation dialog.
     */
    private static String buildConfirmationMessage(String selectedPath) {
        String doomedPath = ImageSetManager.parseFullyQualifiedName(selectedPath);
        int setsRemoved = 0;
        int imagesRemoved = 0;

        // Deliberately mirrors the cascade rule in ImageSetManager.remove(String), so that what
        // this prompt promises is what that method is actually going to do.
        for (ImageSet candidate : MainWindow.getInstance().getImageSetManager().getImageSets()) {
            String name = candidate.getFullyQualifiedName();
            if (name.equals(doomedPath) || name.startsWith(doomedPath + ImageSetManager.PATH_DELIMITER)) {
                setsRemoved++;
                imagesRemoved += candidate.size();
            }
        }

        StringBuilder message = new StringBuilder("Are you sure you want to delete this image set?\n\n    ")
                                        .append(doomedPath)
                                        .append("\n\nThis will delete ")
                                        .append(setsRemoved)
                                        .append(setsRemoved == 1 ? " image set" : " image sets");

        if (imagesRemoved > 0) {
            message.append(" containing ")
                   .append(imagesRemoved)
                   .append(imagesRemoved == 1 ? " image" : " images");
        }

        return message.append(".\n")
                      .append("The image files themselves will NOT be deleted from disk.\n\n")
                      .append("This action cannot be undone.")
                      .toString();
    }
}
