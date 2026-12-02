package view;

import interface_adapter.saved_resources.SavedResourceViewData;
import interface_adapter.saved_resources.SavedResourcesController;
import interface_adapter.saved_resources.SavedResourcesViewModel;

import javax.swing.*;
import java.awt.*;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.IOException;

public class SavedResourcesView extends JPanel implements PropertyChangeListener {

    private final SavedResourcesController controller;
    private final SavedResourcesViewModel viewModel;
    private final JPanel resourcesPanel;
    private final JLabel messageLabel;

    public SavedResourcesView(
            SavedResourcesController controller,
            SavedResourcesViewModel viewModel) {

        this.controller = controller;
        this.viewModel = viewModel;

        this.viewModel.addListener(this);

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        messageLabel = new JLabel();
        add(messageLabel, BorderLayout.NORTH);

        resourcesPanel = new JPanel();
        resourcesPanel.setLayout(new BoxLayout(resourcesPanel, BoxLayout.Y_AXIS));

        JScrollPane scrollPane = new JScrollPane(resourcesPanel);
        add(scrollPane, BorderLayout.CENTER);

        refreshView();
    }

    @Override
    public void propertyChange(PropertyChangeEvent event) {
        if (SwingUtilities.isEventDispatchThread()) {
            refreshView();
        }
        else {
            SwingUtilities.invokeLater(this::refreshView);
        }
    }

    private void refreshView() {
        SavedResourcesViewModel.State state = viewModel.getState();

        messageLabel.setText(state.message);
        resourcesPanel.removeAll();

        for (SavedResourceViewData resource : state.resources) {
            resourcesPanel.add(createResourceRow(resource));
            resourcesPanel.add(Box.createVerticalStrut(8));
        }

        resourcesPanel.revalidate();
        resourcesPanel.repaint();
    }

    private JPanel createResourceRow(SavedResourceViewData resource) {
        JPanel row = new JPanel(new BorderLayout(10, 5));
        row.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));

        JPanel informationPanel = new JPanel();
        informationPanel.setLayout(new BoxLayout(informationPanel, BoxLayout.Y_AXIS));

        JLabel titleLabel = new JLabel(resource.getTitle());
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD));

        JLabel courseLabel = new JLabel(resource.getCourseName());
        JLabel noteLabel = new JLabel(resource.getNote());

        informationPanel.add(titleLabel);
        informationPanel.add(courseLabel);
        informationPanel.add(noteLabel);

        JPanel actionsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));

        JButton openButton = new JButton("Open in Canvas");
        openButton.addActionListener(event -> openInCanvas(resource));

        JButton removeButton = new JButton("Remove");
        removeButton.addActionListener(event ->
                controller.remove(resource.getId())
        );

        actionsPanel.add(openButton);
        actionsPanel.add(removeButton);

        row.add(informationPanel, BorderLayout.CENTER);
        row.add(actionsPanel, BorderLayout.EAST);

        return row;
    }

    private void openInCanvas(SavedResourceViewData resource) {
        if (resource.getSourceUrl() == null) {
            JOptionPane.showMessageDialog(
                    this,
                    "This resource does not have a Canvas URL.",
                    "Cannot open resource",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        try {
            if (!Desktop.isDesktopSupported()
                    || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                throw new IOException("Desktop browsing is not supported.");
            }

            Desktop.getDesktop().browse(resource.getSourceUrl());
        }
        catch (IOException | UnsupportedOperationException exception) {
            JOptionPane.showMessageDialog(
                    this,
                    "The Canvas page could not be opened.",
                    "Cannot open resource",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }
}