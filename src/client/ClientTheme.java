package client;

import javax.swing.UIManager;

public final class ClientTheme {
    private ClientTheme() {
    }

    public static void applyNimbus() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    return;
                }
            }
        } catch (Exception ignored) {
            // Keep the default look and feel if Nimbus is unavailable.
        }
    }
}
