package client;

@FunctionalInterface
public interface RemoteTextOperation {
    String execute() throws Exception;
}
