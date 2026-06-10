package dev.bwdesigngroup.ignition.tag_cicd.designer;

import com.inductiveautomation.ignition.client.icons.VectorIcons;
import com.inductiveautomation.ignition.common.BundleUtil;
import com.inductiveautomation.ignition.common.licensing.LicenseState;
import com.inductiveautomation.ignition.designer.gui.DesignerToolbar;
import com.inductiveautomation.ignition.designer.model.AbstractDesignerModuleHook;
import com.inductiveautomation.ignition.designer.model.DesignerContext;
import com.jidesoft.action.CommandBar;
import dev.bwdesigngroup.ignition.tag_cicd.designer.actions.ConfigManagerAction;
import dev.bwdesigngroup.ignition.tag_cicd.designer.actions.SelectiveTagExportAction;
import dev.bwdesigngroup.ignition.tag_cicd.designer.actions.TagExportAction;
import dev.bwdesigngroup.ignition.tag_cicd.designer.actions.TagImportAction;
import dev.bwdesigngroup.ignition.tag_cicd.designer.util.MenuUtilities;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TagCICDDesignerHook extends AbstractDesignerModuleHook {
    private final Logger logger = LoggerFactory.getLogger(getClass());
    private DesignerContext context;

    @Override
    public void startup(DesignerContext context, LicenseState activationState) throws Exception {
        logger.info("Starting up Tag CICD Designer Module");
        this.context = context;
        BundleUtil.get().addBundle("tagcicd", this.getClass(), "designer");

        // Add the Tag Export Manager to the Tools menu
        SwingUtilities.invokeLater(
                () -> {
                    MenuUtilities.addMenuItemToTopLevelMenu(
                            (JFrame) context.getFrame(),
                            "Tools",
                            "Tag Export Manager",
                            "settings",
                            e ->
                                    new ConfigManagerAction(
                                                    context, VectorIcons.getInteractive("settings"))
                                            .actionPerformed(e),
                            true);
                });
    }

    @Override
    public List<CommandBar> getModuleToolbars() {
        List<CommandBar> toolbars = new ArrayList<>();
        DesignerToolbar toolbar = new DesignerToolbar("TagCICD", "tagcicd.Toolbar.Name");

        toolbar.addButton(new TagExportAction(context, VectorIcons.getInteractive("export")));
        toolbar.addButton(new TagImportAction(context, VectorIcons.getInteractive("import")));
        toolbar.addButton(
                new SelectiveTagExportAction(context, VectorIcons.getInteractive("tag-search")));

        toolbars.add(toolbar);
        return toolbars;
    }

    @Override
    public void shutdown() {
        logger.info("Shutting down Tag CICD Designer Module");
    }
}
