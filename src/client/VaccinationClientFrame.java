package client;

import common.VaccinationService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

public class VaccinationClientFrame extends JFrame implements UiActionHost {
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final VaccinationService service;
    private final JTextArea activityLog;
    private final JLabel statusLabel;

    public VaccinationClientFrame(VaccinationService service, String host) {
        super("Vaccination Management System");
        this.service = service;
        this.activityLog = new JTextArea(10, 80);
        this.statusLabel = new JLabel("Ready");

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(980, 720));
        setSize(1120, 800);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));

        add(buildHeader(host), BorderLayout.NORTH);

        JTabbedPane workspaceTabs = new JTabbedPane();
        workspaceTabs.addTab("Medical Operations", new OperationsTabbedPanel(this));
        workspaceTabs.addTab("Appointments Explorer", new AppointmentsTablePanel(this));
        workspaceTabs.addTab("Patients Explorer", new PatientsTablePanel(this));
        workspaceTabs.addTab("Vaccinations Explorer", new VaccinationsTablePanel(this));

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, workspaceTabs, buildActivityPanel());
        splitPane.setBorder(new EmptyBorder(0, 10, 0, 10));
        splitPane.setResizeWeight(0.72);
        splitPane.setOneTouchExpandable(true);
        add(splitPane, BorderLayout.CENTER);

        add(buildStatusBar(), BorderLayout.SOUTH);
    }

    @Override
    public VaccinationService service() {
        return service;
    }

    @Override
    public void runOperation(
            String actionName,
            boolean requiresConfirmation,
            String confirmationMessage,
            RemoteTextOperation operation,
            Consumer<String> onSuccess) {

        if (requiresConfirmation && !confirmOperation(actionName, confirmationMessage)) {
            setStatus("Cancelled: " + actionName);
            appendLog(actionName, "Operation cancelled by user.");
            return;
        }

        setStatus("Running: " + actionName + "...");
        setBusy(true);

        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() throws Exception {
                return operation.execute();
            }

            @Override
            protected void done() {
                setBusy(false);
                try {
                    String result = get();
                    String safeResult = (result == null || result.isBlank())
                            ? "Operation completed successfully."
                            : result;

                    appendLog(actionName, safeResult);
                    setStatus("Completed: " + actionName);

                    if (onSuccess != null) {
                        onSuccess.accept(safeResult);
                    }
                } catch (Exception ex) {
                    String errorMessage = extractErrorMessage(ex);
                    appendLog(actionName, "ERROR: " + errorMessage);
                    setStatus("Failed: " + actionName);
                    JOptionPane.showMessageDialog(
                            VaccinationClientFrame.this,
                            errorMessage,
                            actionName + " failed",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        };

        worker.execute();
    }

    private JComponent buildHeader(String host) {
        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.setBorder(new EmptyBorder(10, 10, 0, 10));

        JLabel title = new JLabel("Vaccination Management Dashboard");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 20f));

        JLabel subtitle = new JLabel("Distributed RMI client for medical teams");
        subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, 13f));

        JPanel titlePanel = new JPanel(new BorderLayout());
        titlePanel.add(title, BorderLayout.NORTH);
        titlePanel.add(subtitle, BorderLayout.SOUTH);

        JLabel hostLabel = new JLabel("Server: " + host + ":1099");
        hostLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(hostLabel.getForeground()),
                new EmptyBorder(6, 10, 6, 10)));

        header.add(titlePanel, BorderLayout.WEST);
        header.add(hostLabel, BorderLayout.EAST);
        return header;
    }

    private JComponent buildActivityPanel() {
        activityLog.setEditable(false);
        activityLog.setLineWrap(true);
        activityLog.setWrapStyleWord(true);

        JScrollPane scrollPane = new JScrollPane(activityLog);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Activity Log"));

        JButton clearButton = new JButton("Clear Log");
        clearButton.addActionListener(e -> activityLog.setText(""));

        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(new EmptyBorder(0, 0, 8, 0));
        panel.add(scrollPane, BorderLayout.CENTER);
        panel.add(clearButton, BorderLayout.SOUTH);
        return panel;
    }

    private JComponent buildStatusBar() {
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBorder(new EmptyBorder(0, 12, 8, 12));
        statusBar.add(statusLabel, BorderLayout.WEST);
        return statusBar;
    }

    private boolean confirmOperation(String actionName, String confirmationMessage) {
        String message = confirmationMessage == null || confirmationMessage.isBlank()
                ? "Do you want to continue with this operation?"
                : confirmationMessage;

        int selected = JOptionPane.showConfirmDialog(
                this,
                message,
                actionName,
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);

        return selected == JOptionPane.YES_OPTION;
    }

    private void setBusy(boolean busy) {
        setCursor(busy ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
    }

    private void setStatus(String statusMessage) {
        statusLabel.setText(statusMessage);
    }

    private void appendLog(String actionName, String message) {
        String timestamp = LocalTime.now().format(TIME_FORMAT);
        activityLog.append("[" + timestamp + "] " + actionName + System.lineSeparator());
        activityLog.append(message + System.lineSeparator());
        activityLog.append("------------------------------------------------------------" + System.lineSeparator());
        activityLog.setCaretPosition(activityLog.getDocument().getLength());
    }

    private String extractErrorMessage(Exception exception) {
        Throwable cause = exception.getCause() != null ? exception.getCause() : exception;
        String message = cause.getMessage();
        return message == null || message.isBlank() ? cause.toString() : message;
    }
}
