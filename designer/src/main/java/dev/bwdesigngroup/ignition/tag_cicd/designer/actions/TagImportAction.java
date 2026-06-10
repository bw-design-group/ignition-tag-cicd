package dev.bwdesigngroup.ignition.tag_cicd.designer.actions;

import static com.inductiveautomation.ignition.common.BundleUtil.i18n;

import com.inductiveautomation.ignition.client.util.action.BaseAction;
import com.inductiveautomation.ignition.designer.model.DesignerContext;
import dev.bwdesigngroup.ignition.tag_cicd.designer.dialog.TagConfigOperationDialog;
import java.awt.event.ActionEvent;
import javax.swing.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TagImportAction extends BaseAction {
    private final Logger logger = LoggerFactory.getLogger(getClass());
    private final DesignerContext context;

    public TagImportAction(DesignerContext context, Icon icon) {
        super(i18n("tagcicd.Action.ImportTags.Name"), icon);
        this.context = context;
        putValue(SHORT_DESCRIPTION, i18n("tagcicd.Action.ImportTags.Description"));
    }

    @Override
    public void actionPerformed(ActionEvent e) {

        TagConfigOperationDialog dialog = new TagConfigOperationDialog(context, "Import");
        dialog.setVisible(true);

        if (!dialog.isConfirmed()) {
            logger.debug("Tag import canceled by user");
            return;
        }

        // The dialog handles the import operation internally and displays results
        logger.info("Import operation initiated for selected configurations");
    }
}
