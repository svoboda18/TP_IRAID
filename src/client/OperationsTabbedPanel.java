package client;

import javax.swing.Box;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SpinnerDateModel;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.TreeSet;

public class OperationsTabbedPanel extends JPanel {
    private static final ZoneId SYSTEM_ZONE = ZoneId.systemDefault();
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private final UiActionHost host;
    private final List<JComboBox<PatientOption>> patientSelectors = new ArrayList<>();
    private final List<JComboBox<String>> centerSelectors = new ArrayList<>();
    private final List<JButton> refreshButtons = new ArrayList<>();
    private JComboBox<String> knownDiseasesSelector;
    private boolean helperCompatibilityWarningShown;

    public OperationsTabbedPanel(UiActionHost host) {
        this.host = host;

        setLayout(new BorderLayout());
        setBorder(new EmptyBorder(8, 8, 8, 8));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Register", buildRegisterPanel());
        tabs.addTab("Appointment", buildAppointmentPanel());
        tabs.addTab("Appointment Checker", buildAppointmentCheckerPanel());
        tabs.addTab("Create Record", buildCreateRecordPanel());
        tabs.addTab("Consult Diseases", buildConsultDiseasesPanel());
        tabs.addTab("Eligibility", buildEligibilityPanel());
        tabs.addTab("Update Record", buildUpdateRecordPanel());

        add(tabs, BorderLayout.CENTER);
        refreshReferenceData(false);
    }

    private JComponent buildRegisterPanel() {
        FormSectionPanel form = new FormSectionPanel(
                "Register a Person",
                "Create a patient with date picker and disease helpers based on existing records.");

        JTextField firstNameField = form.addTextField("First Name", "Patient first name");
        JTextField lastNameField = form.addTextField("Last Name", "Patient last name");

        JSpinner dobSpinner = createDateSpinner(LocalDate.now().minusYears(30));
        dobSpinner.setToolTipText("Choose date of birth using the picker");
        form.addLabeledComponent("Date of Birth", dobSpinner);

        form.addLabeledComponent("Helpers", createRefreshHelpersButton());

        knownDiseasesSelector = new JComboBox<>();
        knownDiseasesSelector.setToolTipText("Known diseases from existing patients");
        JPanel knownDiseasePanel = createInlinePanel(knownDiseasesSelector);
        JButton addKnownDiseaseButton = new JButton("Add Known");
        knownDiseasePanel.add(addKnownDiseaseButton, BorderLayout.EAST);
        form.addLabeledComponent("Known Disease", knownDiseasePanel);

        JTextField customDiseaseField = new JTextField(28);
        customDiseaseField.setToolTipText("Type a custom disease and add it");
        JPanel customDiseasePanel = createInlinePanel(customDiseaseField);
        JButton addCustomDiseaseButton = new JButton("Add Custom");
        customDiseasePanel.add(addCustomDiseaseButton, BorderLayout.EAST);
        form.addLabeledComponent("Custom Disease", customDiseasePanel);

        DefaultListModel<String> selectedDiseasesModel = new DefaultListModel<>();
        JList<String> selectedDiseasesList = new JList<>(selectedDiseasesModel);
        selectedDiseasesList.setVisibleRowCount(5);
        JScrollPane diseasesScroll = new JScrollPane(selectedDiseasesList);
        form.addLabeledComponent("Selected Diseases", diseasesScroll);

        JButton removeDiseaseButton = new JButton("Remove Selected Disease");
        removeDiseaseButton.addActionListener(e -> {
            int selectedIndex = selectedDiseasesList.getSelectedIndex();
            if (selectedIndex >= 0) {
                selectedDiseasesModel.remove(selectedIndex);
            }
        });
        form.addLabeledComponent("Actions", removeDiseaseButton);

        addKnownDiseaseButton.addActionListener(e -> {
            Object selected = knownDiseasesSelector.getSelectedItem();
            if (selected != null) {
                addDiseaseToModel(selectedDiseasesModel, selected.toString());
            }
        });

        addCustomDiseaseButton.addActionListener(e -> {
            String customDisease = customDiseaseField.getText().trim();
            if (customDisease.isEmpty()) {
                showWarning("Custom disease cannot be empty.", "Missing Disease");
                customDiseaseField.requestFocusInWindow();
                return;
            }

            addDiseaseToModel(selectedDiseasesModel, customDisease);
            customDiseaseField.setText("");
        });

        form.addHint("Tip: leave selected diseases empty if patient has no chronic disease.");

        JButton registerButton = form.addActionButton("Register Person");
        registerButton.addActionListener(e -> {
            String firstName = requireName(firstNameField, "First Name");
            String lastName = requireName(lastNameField, "Last Name");
            if (firstName == null || lastName == null) {
                return;
            }

            LocalDate dateOfBirth = toLocalDate((Date) dobSpinner.getValue());
            if (dateOfBirth.isAfter(LocalDate.now())) {
                showWarning("Date of birth cannot be in the future.", "Invalid Date");
                return;
            }

            List<String> diseases = getModelValues(selectedDiseasesModel);
            String dob = DATE_FORMATTER.format(dateOfBirth);
            String confirmation = "Register " + firstName + " " + lastName + " (DOB: " + dob
                    + ") and generate a new patient ID?";

            host.runOperation("Register Person", true, confirmation,
                    () -> host.service().registerPerson(firstName, lastName, dob, diseases),
                    response -> {
                        selectedDiseasesModel.clear();
                        refreshReferenceData(false);
                    });
        });

        return wrap(form);
    }

    private JComponent buildAppointmentCheckerPanel() {
        FormSectionPanel form = new FormSectionPanel(
                "Appointment Checker",
                "Check if a selected patient has an appointment, and view current appointment status.");

        JComboBox<PatientOption> patientSelector = createPatientSelector();
        form.addLabeledComponent("Patient", patientSelector);
        form.addLabeledComponent("Helpers", createRefreshHelpersButton());

        JButton button = form.addActionButton("Check Appointment Status");
        button.addActionListener(e -> {
            PatientOption patient = requirePatientSelection(patientSelector, "Patient");
            if (patient == null) {
                return;
            }

            host.runOperation("Check Appointment Status", false, null,
                    () -> host.service().getAppointmentStatus(patient.id()));
        });

        return wrap(form);
    }

    private JComponent buildAppointmentPanel() {
        FormSectionPanel form = new FormSectionPanel(
                "Schedule Vaccination Appointment",
                "Pick patient by name/details, choose date/time with pickers, and select known centers.");

        JComboBox<PatientOption> patientSelector = createPatientSelector();
        form.addLabeledComponent("Patient", patientSelector);

        JSpinner dateSpinner = createDateSpinner(LocalDate.now());
        form.addLabeledComponent("Date", dateSpinner);

        JSpinner timeSpinner = createTimeSpinner(LocalTime.of(9, 0));
        form.addLabeledComponent("Time", timeSpinner);

        JComboBox<String> centerSelector = createCenterSelector();
        form.addLabeledComponent("Center", centerSelector);
        form.addLabeledComponent("Helpers", createRefreshHelpersButton());

        JButton button = form.addActionButton("Schedule Appointment");
        button.addActionListener(e -> {
            PatientOption patient = requirePatientSelection(patientSelector, "Patient");
            if (patient == null) {
                return;
            }

            LocalDate appointmentDate = toLocalDate((Date) dateSpinner.getValue());
            if (appointmentDate.isBefore(LocalDate.now())) {
                showWarning("Appointment date cannot be in the past.", "Invalid Date");
                return;
            }

            String center = requireComboText(centerSelector, "Center");
            if (center == null) {
                return;
            }

            String date = DATE_FORMATTER.format(appointmentDate);
            String time = TIME_FORMATTER.format(toLocalTime((Date) timeSpinner.getValue()));

            String confirmation = "Schedule appointment for " + patient.fullName() + " (" + patient.id() + ") on "
                    + date + " at " + time + " in center " + center + "?";

            host.runOperation("Schedule Appointment", true, confirmation,
                    () -> host.service().scheduleAppointment(patient.id(), date, time, center),
                    response -> refreshReferenceData(false));
        });

        return wrap(form);
    }

    private JComponent buildCreateRecordPanel() {
        FormSectionPanel form = new FormSectionPanel(
                "Create Vaccination Record",
                "Create a vaccination carnet by selecting the patient from picker.");

        JComboBox<PatientOption> patientSelector = createPatientSelector();
        form.addLabeledComponent("Patient", patientSelector);
        form.addLabeledComponent("Helpers", createRefreshHelpersButton());

        JButton button = form.addActionButton("Create Record");
        button.addActionListener(e -> {
            PatientOption patient = requirePatientSelection(patientSelector, "Patient");
            if (patient == null) {
                return;
            }

            String confirmation = "Create a vaccination record for " + patient.fullName() + " (" + patient.id() + ")?";
            host.runOperation("Create Vaccination Record", true, confirmation,
                    () -> host.service().createVaccinationRecord(patient.id()));
        });

        return wrap(form);
    }

    private JComponent buildConsultDiseasesPanel() {
        FormSectionPanel form = new FormSectionPanel(
                "Consult Diseases",
                "Consult diseases for a selected patient by name and details.");

        JComboBox<PatientOption> patientSelector = createPatientSelector();
        form.addLabeledComponent("Patient", patientSelector);
        form.addLabeledComponent("Helpers", createRefreshHelpersButton());

        JButton button = form.addActionButton("Consult Diseases");
        button.addActionListener(e -> {
            PatientOption patient = requirePatientSelection(patientSelector, "Patient");
            if (patient == null) {
                return;
            }

            host.runOperation("Consult Diseases", false, null,
                    () -> String.join(System.lineSeparator(), host.service().getDiseases(patient.id())));
        });

        return wrap(form);
    }

    private JComponent buildEligibilityPanel() {
        FormSectionPanel form = new FormSectionPanel(
                "Check Eligibility",
                "Check vaccination eligibility by selecting patient from picker.");

        JComboBox<PatientOption> patientSelector = createPatientSelector();
        form.addLabeledComponent("Patient", patientSelector);
        form.addLabeledComponent("Helpers", createRefreshHelpersButton());

        JButton button = form.addActionButton("Check Eligibility");
        button.addActionListener(e -> {
            PatientOption patient = requirePatientSelection(patientSelector, "Patient");
            if (patient == null) {
                return;
            }

            host.runOperation("Check Vaccination Eligibility", false, null, () -> {
                boolean eligible = host.service().isEligibleForVaccination(patient.id());
                if (eligible) {
                    return "RESULT: Person " + patient.id() + " IS eligible for vaccination.";
                }
                return "RESULT: Person " + patient.id() + " is NOT eligible (not found, or already fully vaccinated).";
            });
        });

        return wrap(form);
    }

    private JComponent buildUpdateRecordPanel() {
        FormSectionPanel form = new FormSectionPanel(
                "Update Vaccination Record",
                "Update carnet with patient picker, validated date picker, dose spinner, and center helper.");

        JComboBox<PatientOption> patientSelector = createPatientSelector();
        form.addLabeledComponent("Patient", patientSelector);

        JSpinner vaccinationDateSpinner = createDateSpinner(LocalDate.now());
        form.addLabeledComponent("Vaccination Date", vaccinationDateSpinner);

        JTextField vaccineNameField = form.addTextField("Vaccine Name", "Example: Sinovac, Pfizer");

        JComboBox<Integer> doseSelector = new JComboBox<>(new Integer[] { 1, 2, 3, 4, 5, 6 });
        doseSelector.setToolTipText("Select vaccine dose sequence");
        form.addLabeledComponent("Dose Number", doseSelector);

        JComboBox<String> centerSelector = createCenterSelector();
        form.addLabeledComponent("Center", centerSelector);
        form.addLabeledComponent("Helpers", createRefreshHelpersButton());

        JButton button = form.addActionButton("Update Record");
        button.addActionListener(e -> {
            PatientOption patient = requirePatientSelection(patientSelector, "Patient");
            String vaccineName = requireText(vaccineNameField, "Vaccine Name");
            String center = requireComboText(centerSelector, "Center");

            if (patient == null || vaccineName == null || center == null) {
                return;
            }

            LocalDate vaccinationDate = toLocalDate((Date) vaccinationDateSpinner.getValue());
            if (vaccinationDate.isAfter(LocalDate.now())) {
                showWarning("Vaccination date cannot be in the future.", "Invalid Date");
                return;
            }

            LocalDate patientDob = parseDateOrNull(patient.dateOfBirth());
            if (patientDob != null && vaccinationDate.isBefore(patientDob)) {
                showWarning("Vaccination date cannot be before patient's date of birth.", "Invalid Date");
                return;
            }

            Integer dose = (Integer) doseSelector.getSelectedItem();
            if (dose == null) {
                showWarning("Dose number is required.", "Missing Dose");
                doseSelector.requestFocusInWindow();
                return;
            }

            String date = DATE_FORMATTER.format(vaccinationDate);
            String confirmation = "Add dose " + dose + " for " + patient.fullName() + " (" + patient.id() + ")?";

            host.runOperation("Update Vaccination Record", true, confirmation,
                    () -> host.service().updateVaccinationRecord(patient.id(), date, vaccineName, dose, center),
                    response -> refreshReferenceData(false));
        });

        return wrap(form);
    }

    private JPanel createInlinePanel(JComponent centerComponent) {
        JPanel panel = new JPanel(new BorderLayout(6, 0));
        panel.add(centerComponent, BorderLayout.CENTER);
        return panel;
    }

    private JButton createRefreshHelpersButton() {
        JButton refreshButton = new JButton("Refresh Helpers");
        refreshButton.addActionListener(e -> refreshReferenceData(true));
        refreshButtons.add(refreshButton);
        return refreshButton;
    }

    private JComboBox<PatientOption> createPatientSelector() {
        JComboBox<PatientOption> selector = new JComboBox<>();
        selector.setPrototypeDisplayValue(new PatientOption(
                "VAC-99999",
                "Patient Full Name",
                "31/12/1999",
                "diabetes, hypertension"));
        selector.setToolTipText("Select patient by name, ID, birth date, and diseases");
        selector.setEnabled(false);
        patientSelectors.add(selector);
        return selector;
    }

    private JComboBox<String> createCenterSelector() {
        JComboBox<String> selector = new JComboBox<>();
        selector.setEditable(true);
        selector.setToolTipText("Select an existing center or type a new center name");
        centerSelectors.add(selector);
        return selector;
    }

    private JSpinner createDateSpinner(LocalDate initialDate) {
        Date date = Date.from(initialDate.atStartOfDay(SYSTEM_ZONE).toInstant());
        JSpinner spinner = new JSpinner(new SpinnerDateModel(date, null, null, java.util.Calendar.DAY_OF_MONTH));
        spinner.setEditor(new JSpinner.DateEditor(spinner, "dd/MM/yyyy"));
        return spinner;
    }

    private JSpinner createTimeSpinner(LocalTime initialTime) {
        Date time = Date.from(LocalDate.now().atTime(initialTime).atZone(SYSTEM_ZONE).toInstant());
        JSpinner spinner = new JSpinner(new SpinnerDateModel(time, null, null, java.util.Calendar.MINUTE));
        spinner.setEditor(new JSpinner.DateEditor(spinner, "HH:mm"));
        return spinner;
    }

    private void refreshReferenceData(boolean showFeedback) {
        setHelperControlsEnabled(false);

        SwingWorker<ReferenceData, Void> worker = new SwingWorker<>() {
            @Override
            protected ReferenceData doInBackground() throws Exception {
                List<PatientOption> patients = new ArrayList<>();
                for (String line : host.service().listAllPersons()) {
                    PatientOption option = PatientLineParser.tryParse(line);
                    if (option != null) {
                        patients.add(option);
                    }
                }

                List<String> warnings = new ArrayList<>();

                List<String> diseases = deriveDiseasesFromPatients(patients);
                try {
                    List<String> remoteDiseases = sanitizeValues(host.service().listKnownDiseases());
                    if (!remoteDiseases.isEmpty()) {
                        diseases = remoteDiseases;
                    }
                } catch (Exception ex) {
                    warnings.add("Known disease helper unavailable on current server version. Using diseases derived from patient list.");
                }

                List<String> centers;
                try {
                    centers = sanitizeValues(host.service().listKnownCenters());
                } catch (Exception ex) {
                    centers = List.of();
                    warnings.add("Known center helper unavailable on current server version. You can still type centers manually.");
                }

                return new ReferenceData(patients, diseases, centers, warnings);
            }

            @Override
            protected void done() {
                try {
                    ReferenceData data = get();
                    applyPatients(data.patients());
                    applyKnownDiseases(data.diseases());
                    applyKnownCenters(data.centers());

                    String statsMessage = "Patients: " + data.patients().size() + ", Diseases: "
                            + data.diseases().size() + ", Centers: " + data.centers().size();

                    if (!data.warnings().isEmpty()) {
                        if (showFeedback || !helperCompatibilityWarningShown) {
                            String warningMessage = String.join(System.lineSeparator(), data.warnings())
                                    + System.lineSeparator() + statsMessage;
                            JOptionPane.showMessageDialog(
                                    OperationsTabbedPanel.this,
                                    warningMessage,
                                    "Helper Compatibility Mode",
                                    JOptionPane.WARNING_MESSAGE);
                            helperCompatibilityWarningShown = true;
                        }
                    } else if (showFeedback) {
                        JOptionPane.showMessageDialog(
                                OperationsTabbedPanel.this,
                                "Helpers refreshed. " + statsMessage,
                                "Helpers Refreshed",
                                JOptionPane.INFORMATION_MESSAGE);
                    }
                } catch (Exception ex) {
                    showWarning("Unable to refresh helper data: " + extractErrorMessage(ex), "Refresh Failed");
                } finally {
                    setHelperControlsEnabled(true);
                }
            }
        };

        worker.execute();
    }

    private void applyPatients(List<PatientOption> patients) {
        for (JComboBox<PatientOption> selector : patientSelectors) {
            String previousId = selectedPatientId(selector);
            selector.removeAllItems();
            for (PatientOption patient : patients) {
                selector.addItem(patient);
            }

            if (patients.isEmpty()) {
                selector.setEnabled(false);
                continue;
            }

            selector.setEnabled(true);
            restorePatientSelection(selector, previousId);
        }
    }

    private void restorePatientSelection(JComboBox<PatientOption> selector, String previousId) {
        if (previousId == null || previousId.isBlank()) {
            selector.setSelectedIndex(0);
            return;
        }

        for (int i = 0; i < selector.getItemCount(); i++) {
            PatientOption candidate = selector.getItemAt(i);
            if (candidate != null && previousId.equalsIgnoreCase(candidate.id())) {
                selector.setSelectedIndex(i);
                return;
            }
        }

        selector.setSelectedIndex(0);
    }

    private void applyKnownDiseases(List<String> diseases) {
        if (knownDiseasesSelector == null) {
            return;
        }

        Object previous = knownDiseasesSelector.getSelectedItem();
        knownDiseasesSelector.removeAllItems();
        for (String disease : diseases) {
            knownDiseasesSelector.addItem(disease);
        }

        if (previous != null) {
            knownDiseasesSelector.setSelectedItem(previous.toString());
        }
    }

    private void applyKnownCenters(List<String> centers) {
        for (JComboBox<String> selector : centerSelectors) {
            String previous = getComboText(selector);
            selector.removeAllItems();
            for (String center : centers) {
                selector.addItem(center);
            }

            if (!previous.isBlank()) {
                selector.getEditor().setItem(previous);
            }
        }
    }

    private void setHelperControlsEnabled(boolean enabled) {
        for (JComboBox<PatientOption> selector : patientSelectors) {
            selector.setEnabled(enabled && selector.getItemCount() > 0);
        }

        for (JComboBox<String> selector : centerSelectors) {
            selector.setEnabled(enabled);
        }

        for (JButton button : refreshButtons) {
            button.setEnabled(enabled);
        }

        if (knownDiseasesSelector != null) {
            knownDiseasesSelector.setEnabled(enabled);
        }
    }

    private List<String> sanitizeValues(List<String> rawValues) {
        TreeSet<String> ordered = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (rawValues == null) {
            return new ArrayList<>();
        }

        for (String value : rawValues) {
            if (value == null) {
                continue;
            }

            String cleaned = value.trim();
            if (!cleaned.isEmpty()) {
                ordered.add(cleaned);
            }
        }

        return new ArrayList<>(ordered);
    }

    private List<String> deriveDiseasesFromPatients(List<PatientOption> patients) {
        TreeSet<String> diseases = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        for (PatientOption patient : patients) {
            if (patient == null || patient.diseases() == null) {
                continue;
            }

            for (String token : patient.diseases().split(",")) {
                String disease = token.trim();
                if (!disease.isEmpty() && !"none".equalsIgnoreCase(disease)) {
                    diseases.add(disease);
                }
            }
        }

        return new ArrayList<>(diseases);
    }

    private JComponent wrap(JComponent component) {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(component, BorderLayout.NORTH);
        wrapper.add(Box.createVerticalGlue(), BorderLayout.CENTER);
        return wrapper;
    }

    private PatientOption requirePatientSelection(JComboBox<PatientOption> selector, String label) {
        Object selected = selector.getSelectedItem();
        if (selected instanceof PatientOption patient && patient.id() != null && !patient.id().isBlank()) {
            return patient;
        }

        showWarning(label + " is required.", "Missing Patient");
        selector.requestFocusInWindow();
        return null;
    }

    private String requireName(JTextField field, String label) {
        String value = requireText(field, label);
        if (value == null) {
            return null;
        }

        if (value.length() < 2) {
            showWarning(label + " must contain at least 2 characters.", "Invalid Input");
            field.requestFocusInWindow();
            return null;
        }

        return value;
    }

    private String requireText(JTextField field, String label) {
        String value = field.getText().trim();
        if (value.isEmpty()) {
            showWarning(label + " is required.", "Missing Input");
            field.requestFocusInWindow();
            return null;
        }
        return value;
    }

    private String requireComboText(JComboBox<String> selector, String label) {
        String value = getComboText(selector);
        if (value.isBlank()) {
            showWarning(label + " is required.", "Missing Input");
            selector.requestFocusInWindow();
            return null;
        }

        if (value.length() < 2) {
            showWarning(label + " must contain at least 2 characters.", "Invalid Input");
            selector.requestFocusInWindow();
            return null;
        }

        return value;
    }

    private String getComboText(JComboBox<String> selector) {
        Object value = selector.isEditable() ? selector.getEditor().getItem() : selector.getSelectedItem();
        return value == null ? "" : value.toString().trim();
    }

    private void addDiseaseToModel(DefaultListModel<String> model, String diseaseValue) {
        String cleaned = diseaseValue == null ? "" : diseaseValue.trim();
        if (cleaned.isEmpty()) {
            return;
        }

        for (int i = 0; i < model.getSize(); i++) {
            if (cleaned.equalsIgnoreCase(model.get(i))) {
                return;
            }
        }

        model.addElement(cleaned);
    }

    private List<String> getModelValues(DefaultListModel<String> model) {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < model.getSize(); i++) {
            values.add(model.get(i));
        }
        return values;
    }

    private String selectedPatientId(JComboBox<PatientOption> selector) {
        Object selected = selector.getSelectedItem();
        if (selected instanceof PatientOption patient) {
            return patient.id();
        }
        return "";
    }

    private LocalDate toLocalDate(Date date) {
        return Instant.ofEpochMilli(date.getTime()).atZone(SYSTEM_ZONE).toLocalDate();
    }

    private LocalTime toLocalTime(Date date) {
        return Instant.ofEpochMilli(date.getTime()).atZone(SYSTEM_ZONE).toLocalTime();
    }

    private LocalDate parseDateOrNull(String dateText) {
        try {
            return LocalDate.parse(dateText, DATE_FORMATTER);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private void showWarning(String message, String title) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.WARNING_MESSAGE);
    }

    private String extractErrorMessage(Exception exception) {
        Throwable cause = exception.getCause() != null ? exception.getCause() : exception;
        String message = cause.getMessage();
        return message == null || message.isBlank() ? cause.toString() : message;
    }

    private record ReferenceData(List<PatientOption> patients, List<String> diseases, List<String> centers,
            List<String> warnings) {
    }
}
