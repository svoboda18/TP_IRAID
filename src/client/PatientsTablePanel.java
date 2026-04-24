package client;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.List;
import java.util.Set;

public class PatientsTablePanel extends JPanel {
    private static final Set<String> HIGH_RISK_KEYWORDS = Set.of(
            "diabetes", "hypertension", "asthma", "cancer", "cardiac", "heart",
            "chronic", "respiratory", "kidney", "liver", "immune", "pulmonary");

    private final UiActionHost host;
    private final DefaultTableModel tableModel;
    private final TableRowSorter<DefaultTableModel> sorter;
    private final JTable table;
    private final JTextField searchField;
    private final JComboBox<String> diseaseFilter;
    private final JLabel totalCountLabel;
    private final JLabel visibleCountLabel;
    private final JLabel selectedLabel;

    public PatientsTablePanel(UiActionHost host) {
        this.host = host;

        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(8, 8, 8, 8));

        this.tableModel = new DefaultTableModel(new Object[] { "ID", "Name", "Date of Birth", "Diseases" }, 0) {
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
        this.diseaseFilter = new JComboBox<>(new String[] {
                "All Patients",
                "Has Diseases",
                "No Diseases",
                "High Risk Diseases"
        });

        this.totalCountLabel = new JLabel("Total: 0");
        this.visibleCountLabel = new JLabel("Visible: 0");
        this.selectedLabel = new JLabel("Selected: none");

        add(buildTopPanel(), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(buildBottomPanel(), BorderLayout.SOUTH);

        registerListeners();
        refreshPatients();
    }

    private JPanel buildTopPanel() {
        JPanel container = new JPanel(new BorderLayout(8, 8));

        JLabel title = new JLabel("Patient Explorer");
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
        controls.add(new JLabel("Disease Filter:"), c);

        c.gridx = 3;
        c.gridy = 0;
        c.weightx = 0.4;
        controls.add(diseaseFilter, c);

        JButton refreshButton = new JButton("Refresh Table");
        refreshButton.addActionListener(e -> refreshPatients());

        JButton clearButton = new JButton("Clear Filters");
        clearButton.addActionListener(e -> {
            searchField.setText("");
            diseaseFilter.setSelectedIndex(0);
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

        JButton viewRecordButton = new JButton("View Record");
        viewRecordButton.setToolTipText("View detailed appointments, vaccinations and doses for the selected patient");
        viewRecordButton.addActionListener(e -> openRecordDialog());

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.add(selectedLabel);
        right.add(viewRecordButton);

        JPanel bottom = new JPanel(new BorderLayout(8, 8));
        bottom.add(counters, BorderLayout.WEST);
        bottom.add(right, BorderLayout.EAST);
        return bottom;
    }

    private void openRecordDialog() {
        int selectedViewRow = table.getSelectedRow();
        if (selectedViewRow < 0) {
            javax.swing.JOptionPane.showMessageDialog(this,
                    "Please select a patient first.", "No Selection",
                    javax.swing.JOptionPane.WARNING_MESSAGE);
            return;
        }

        int modelRow = table.convertRowIndexToModel(selectedViewRow);
        String patientId = String.valueOf(tableModel.getValueAt(modelRow, 0));
        String patientName = String.valueOf(tableModel.getValueAt(modelRow, 1));
        String patientDob = String.valueOf(tableModel.getValueAt(modelRow, 2));
        String patientDiseases = String.valueOf(tableModel.getValueAt(modelRow, 3));

        Component root = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(root instanceof java.awt.Window ? (java.awt.Window) root : null,
                "Patient Record — " + patientName + " [" + patientId + "]",
                java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setSize(900, 580);
        dialog.setLocationRelativeTo(this);

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(new EmptyBorder(12, 12, 12, 12));

        // --- Header ---
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        JLabel nameLabel = new JLabel(patientName + "  [" + patientId + "]");
        nameLabel.setFont(nameLabel.getFont().deriveFont(Font.BOLD, 15f));
        JLabel infoLabel = new JLabel("DOB: " + patientDob + "   |   Diseases: " + patientDiseases);
        infoLabel.setFont(infoLabel.getFont().deriveFont(12f));
        header.add(nameLabel);
        header.add(infoLabel);
        content.add(header, BorderLayout.NORTH);

        // --- Tables ---
        DefaultTableModel apptModel = new DefaultTableModel(
                new Object[] { "Date", "Time", "Center", "Status" }, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable apptTable = new JTable(apptModel);
        apptTable.setFillsViewportHeight(true);
        JScrollPane apptScroll = new JScrollPane(apptTable);
        apptScroll.setBorder(BorderFactory.createTitledBorder("Appointments"));
        apptScroll.setPreferredSize(new Dimension(0, 190));

        DefaultTableModel vaccModel = new DefaultTableModel(
                new Object[] { "Vaccination Date", "Vaccine", "Dose", "Center" }, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable vaccTable = new JTable(vaccModel);
        vaccTable.setFillsViewportHeight(true);
        JScrollPane vaccScroll = new JScrollPane(vaccTable);
        vaccScroll.setBorder(BorderFactory.createTitledBorder("Vaccinations & Doses"));

        JPanel tables = new JPanel(new BorderLayout(0, 10));
        tables.add(apptScroll, BorderLayout.NORTH);
        tables.add(vaccScroll, BorderLayout.CENTER);
        content.add(tables, BorderLayout.CENTER);

        // --- Close button ---
        JButton closeBtn = new JButton("Close");
        closeBtn.addActionListener(e -> dialog.dispose());
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        footer.add(closeBtn);
        content.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(content);

        // Must start the async load before setVisible(true) — modal dialogs block the calling thread.
        loadRecordData(patientId, apptModel, vaccModel);

        dialog.setVisible(true);
    }

    private void loadRecordData(String patientId, DefaultTableModel apptModel, DefaultTableModel vaccModel) {
        host.runOperation(
                "Load Patient Record",
                false,
                null,
                () -> {
                    List<String> appts = host.service().listAllAppointments();
                    List<String> vaccs = host.service().listAllVaccinationEntries();
                    StringBuilder sb = new StringBuilder();
                    sb.append("APPOINTMENTS\n");
                    for (String a : appts) sb.append(a).append("\n");
                    sb.append("VACCINATIONS\n");
                    for (String v : vaccs) sb.append(v).append("\n");
                    return sb.toString();
                },
                response -> populateRecordTables(patientId, response, apptModel, vaccModel));
    }

    private void populateRecordTables(String patientId,
            String response, DefaultTableModel apptModel, DefaultTableModel vaccModel) {
        apptModel.setRowCount(0);
        vaccModel.setRowCount(0);

        if (response == null || response.isBlank()) return;

        boolean inAppts = false, inVaccs = false;
        for (String raw : response.split("\\R")) {
            String line = raw.trim();
            if (line.equals("APPOINTMENTS")) { inAppts = true; inVaccs = false; continue; }
            if (line.equals("VACCINATIONS")) { inAppts = false; inVaccs = true; continue; }
            if (line.isEmpty()) continue;

            String[] parts = line.split("\\s*\\|\\s*");
            if (parts.length < 2) continue;
            if (!patientId.equalsIgnoreCase(parts[0].trim())) continue;

            if (inAppts && parts.length >= 7) {
                // PersonID | Name | DOB | Date | Time | Center | Status
                apptModel.addRow(new Object[] {
                    parts[3].trim(), parts[4].trim(), parts[5].trim(), parts[6].trim()
                });
            } else if (inVaccs && parts.length >= 7) {
                // PersonID | Name | DOB | VaccDate | Vaccine | DoseNumber | Center
                vaccModel.addRow(new Object[] {
                    parts[3].trim(), parts[4].trim(), parts[5].trim(), parts[6].trim()
                });
            }
        }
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

        diseaseFilter.addActionListener(e -> applyFilters());

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateSelectedLabel();
            }
        });
    }

    private void refreshPatients() {
        host.runOperation(
                "List All Patients",
                false,
                null,
                () -> String.join(System.lineSeparator(), host.service().listAllPersons()),
                this::loadRowsFromResponse);
    }

    private void loadRowsFromResponse(String response) {
        tableModel.setRowCount(0);

        if (response == null || response.isBlank()) {
            updateCounters();
            updateSelectedLabel();
            return;
        }

        for (String line : response.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }

            PatientOption row = PatientLineParser.tryParse(trimmed);
            if (row == null) {
                continue;
            }

            tableModel.addRow(new Object[] { row.id(), row.fullName(), row.dateOfBirth(), row.diseases() });
        }

        applyFilters();
        updateSelectedLabel();
    }

    private void applyFilters() {
        final String search = searchField.getText().trim().toLowerCase();
        final String selectedFilter = (String) diseaseFilter.getSelectedItem();

        sorter.setRowFilter(new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                String id = entry.getStringValue(0).toLowerCase();
                String name = entry.getStringValue(1).toLowerCase();
                String dob = entry.getStringValue(2).toLowerCase();
                String diseases = entry.getStringValue(3);
                String diseasesLower = diseases.toLowerCase();

                boolean matchesSearch = search.isEmpty()
                        || id.contains(search)
                        || name.contains(search)
                        || dob.contains(search)
                        || diseasesLower.contains(search);

                if (!matchesSearch) {
                    return false;
                }

                if ("Has Diseases".equals(selectedFilter)) {
                    return !isNoDiseaseValue(diseases);
                }
                if ("No Diseases".equals(selectedFilter)) {
                    return isNoDiseaseValue(diseases);
                }
                if ("High Risk Diseases".equals(selectedFilter)) {
                    return hasHighRiskDisease(diseasesLower);
                }

                return true;
            }
        });

        updateCounters();
    }

    private boolean hasHighRiskDisease(String diseasesLower) {
        for (String keyword : HIGH_RISK_KEYWORDS) {
            if (diseasesLower.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean isNoDiseaseValue(String diseases) {
        String normalized = diseases.trim().toLowerCase();
        return normalized.isEmpty() || "none".equals(normalized);
    }

    private void updateCounters() {
        totalCountLabel.setText("Total: " + tableModel.getRowCount());
        visibleCountLabel.setText("Visible: " + table.getRowCount());
    }

    private void updateSelectedLabel() {
        int selectedViewRow = table.getSelectedRow();
        if (selectedViewRow < 0) {
            selectedLabel.setText("Selected: none");
            return;
        }

        int modelRow = table.convertRowIndexToModel(selectedViewRow);
        String id = String.valueOf(tableModel.getValueAt(modelRow, 0));
        String name = String.valueOf(tableModel.getValueAt(modelRow, 1));
        selectedLabel.setText("Selected: " + id + " - " + name);
    }
}
