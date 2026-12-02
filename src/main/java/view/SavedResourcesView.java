package view;

import interface_adapter.saved_resources.SavedResourceViewData;
import interface_adapter.saved_resources.SavedResourcesViewModel;

import javax.swing.*;
import java.awt.*;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;

public class SavedResourcesView extends JPanel implements PropertyChangeListener {

    private final SavedResourcesViewModel viewModel;
    private final JPanel resourcesPanel;
    private final JLabel messageLabel;

    public SavedResourcesView(SavedResourcesViewModel viewModel) {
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
        refreshView();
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

        row.add(informationPanel, BorderLayout.CENTER);

        return row;
    }
}