package client;

import common.VaccinationService;

import java.util.function.Consumer;

public interface UiActionHost {
    VaccinationService service();

    void runOperation(
            String actionName,
            boolean requiresConfirmation,
            String confirmationMessage,
            RemoteTextOperation operation,
            Consumer<String> onSuccess);

    default void runOperation(
            String actionName,
            boolean requiresConfirmation,
            String confirmationMessage,
            RemoteTextOperation operation) {
        runOperation(actionName, requiresConfirmation, confirmationMessage, operation, null);
    }
}
