package client;

public final class PatientLineParser {
    private PatientLineParser() {
    }

    public static PatientOption tryParse(String line) {
        if (line == null) {
            return null;
        }

        String trimmed = line.trim();
        if (trimmed.isEmpty() || "No persons registered.".equalsIgnoreCase(trimmed)) {
            return null;
        }

        String[] parts = trimmed.split("\\|", 4);
        if (parts.length < 4) {
            return null;
        }

        String id = parts[0].trim();
        String fullName = parts[1].trim();
        String dateOfBirth = parts[2].trim();
        String diseases = parts[3].trim().replaceFirst("(?i)^Diseases:\\s*", "");

        if (diseases.isBlank()) {
            diseases = "None";
        }

        return new PatientOption(id, fullName, dateOfBirth, diseases);
    }
}
