package client;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;

public class AppointmentsTablePanel extends JPanel {
    private final UiActionHost host;
    private final DefaultTableModel tableModel;
    private final TableRowSorter<DefaultTableModel> sorter;
    private final JTable table;
    private final JTextField searchField;
    private final JComboBox<String> statusFilter;
    private final JLabel totalCountLabel;
    private final JLabel visibleCountLabel;

    public AppointmentsTablePanel(UiActionHost host) {
        this.host = host;

        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(8, 8, 8, 8));

        this.tableModel = new DefaultTableModel(
                new Object[] { "Person ID", "Name", "DOB", "Date", "Time", "Center", "Status" },
                0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        this.table = new JTable(tableModel);
        this.table.setFillsViewportHeight(true);

        this.sorter = new TableRowSorter<>(tableModel);
        this.table.setRowSorter(sorter);

        this.searchField = new JTextField(22);
        this.statusFilter = new JComboBox<>(new String[] {
                "All Statuses",
                "Upcoming",
                "Completed",
                "Pending"
        });

        this.totalCountLabel = new JLabel("Total: 0");
        this.visibleCountLabel = new JLabel("Visible: 0");

        add(buildTopPanel(), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(buildBottomPanel(), BorderLayout.SOUTH);

        registerListeners();
        refreshAppointments();
    }

    private JPanel buildTopPanel() {
        JPanel container = new JPanel(new BorderLayout(8, 8));

        JLabel title = new JLabel("Appointments Explorer");
        title.setFont(title.getFont().deriveFont(java.awt.Font.BOLD, 16f));
        container.add(title, BorderLayout.NORTH);

        JPanel controls = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new java.awt.Insets(4, 4, 4, 4);
        c.fill = GridBagConstraints.HORIZONTAL;

        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 0.0;
        controls.add(new JLabel("Search:"), c);

        c.gridx = 1;
        c.gridy = 0;
        c.weightx = 1.0;
        controls.add(searchField, c);

        c.gridx = 2;
        c.gridy = 0;
        c.weightx = 0.0;
        controls.add(new JLabel("Status Filter:"), c);

        c.gridx = 3;
        c.gridy = 0;
        c.weightx = 0.4;
        controls.add(statusFilter, c);

        JButton refreshButton = new JButton("Refresh Table");
        refreshButton.addActionListener(e -> refreshAppointments());

        JButton clearButton = new JButton("Clear Filters");
        clearButton.addActionListener(e -> {
            searchField.setText("");
            statusFilter.setSelectedIndex(0);
            applyFilters();
        });

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttonPanel.add(refreshButton);
        buttonPanel.add(clearButton);

        c.gridx = 0;
        c.gridy = 1;
        c.weightx = 1.0;
        c.gridwidth = 4;
        controls.add(buttonPanel, c);

        container.add(controls, BorderLayout.CENTER);
        return container;
    }

    private JPanel buildBottomPanel() {
        JPanel counters = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        counters.add(totalCountLabel);
        counters.add(visibleCountLabel);
        return counters;
    }

    private void registerListeners() {
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                applyFilters();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                applyFilters();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                applyFilters();
            }
        });

        statusFilter.addActionListener(e -> applyFilters());
    }

    private void refreshAppointments() {
        host.runOperation(
                "List All Appointments",
                false,
                null,
                () -> String.join(System.lineSeparator(), host.service().listAllAppointments()),
                this::loadRowsFromResponse);
    }

    private void loadRowsFromResponse(String response) {
        tableModel.setRowCount(0);

        if (response == null || response.isBlank()) {
            updateCounters();
            return;
        }

        for (String line : response.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || "No appointments scheduled.".equalsIgnoreCase(trimmed)) {
                continue;
            }

            String[] parts = trimmed.split("\\|", 7);
            if (parts.length < 7) {
                continue;
            }

            tableModel.addRow(new Object[] {
                    parts[0].trim(),
                    parts[1].trim(),
                    parts[2].trim(),
                    parts[3].trim(),
                    parts[4].trim(),
                    parts[5].trim(),
                    parts[6].trim()
            });
        }

        applyFilters();
    }

    private void applyFilters() {
        final String search = searchField.getText().trim().toLowerCase();
        final String statusValue = (String) statusFilter.getSelectedItem();

        sorter.setRowFilter(new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                boolean matchesSearch = search.isEmpty();
                if (!matchesSearch) {
                    for (int i = 0; i < entry.getValueCount(); i++) {
                        String value = entry.getStringValue(i);
                        if (value != null && value.toLowerCase().contains(search)) {
                            matchesSearch = true;
                            break;
                        }
                    }
                }

                if (!matchesSearch) {
                    return false;
                }

                String status = entry.getStringValue(6);
                if ("Upcoming".equals(statusValue)) {
                    return status != null && status.toLowerCase().contains("upcoming");
                }
                if ("Completed".equals(statusValue)) {
                    return status != null && status.toLowerCase().contains("completed");
                }
                if ("Pending".equals(statusValue)) {
                    return status != null && status.toLowerCase().contains("pending");
                }

                return true;
            }
        });

        updateCounters();
    }

    private void updateCounters() {
        totalCountLabel.setText("Total: " + tableModel.getRowCount());
        visibleCountLabel.setText("Visible: " + table.getRowCount());
    }
}
