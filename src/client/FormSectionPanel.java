package client;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

public class FormSectionPanel extends JPanel {
    private final GridBagConstraints constraints;
    private int rowIndex;

    public FormSectionPanel(String title, String description) {
        setLayout(new GridBagLayout());
        setBorder(new TitledBorder(title));

        this.constraints = new GridBagConstraints();
        this.constraints.insets = new Insets(6, 8, 6, 8);
        this.constraints.anchor = GridBagConstraints.WEST;
        this.constraints.fill = GridBagConstraints.HORIZONTAL;
        this.constraints.weightx = 1.0;
        this.rowIndex = 0;

        JLabel descriptionLabel = new JLabel("<html><body style='width:420px'>" + description + "</body></html>");
        descriptionLabel.setBorder(new EmptyBorder(0, 2, 6, 2));
        addFullRow(descriptionLabel);
    }

    public JTextField addTextField(String labelText, String tooltip) {
        JTextField field = new JTextField(28);
        field.setToolTipText(tooltip);

        addLabeledComponent(labelText, field);
        return field;
    }

    public void addLabeledComponent(String labelText, JComponent component) {
        JLabel label = new JLabel(labelText + ":");
        label.setFont(label.getFont().deriveFont(Font.BOLD));

        constraints.gridx = 0;
        constraints.gridy = rowIndex;
        constraints.weightx = 0.0;
        constraints.gridwidth = 1;
        add(label, constraints);

        constraints.gridx = 1;
        constraints.gridy = rowIndex;
        constraints.weightx = 1.0;
        add(component, constraints);

        rowIndex++;
    }

    public JButton addActionButton(String buttonText) {
        JButton button = new JButton(buttonText);
        button.setFont(button.getFont().deriveFont(Font.BOLD));
        addFullRow(button);
        return button;
    }

    public void addHint(String hintText) {
        JLabel hint = new JLabel("<html><i>" + hintText + "</i></html>");
        addFullRow(hint);
    }

    private void addFullRow(JComponent component) {
        constraints.gridx = 0;
        constraints.gridy = rowIndex;
        constraints.weightx = 1.0;
        constraints.gridwidth = 2;
        add(component, constraints);
        rowIndex++;
    }
}
