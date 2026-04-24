package client;

public record PatientOption(String id, String fullName, String dateOfBirth, String diseases) {
    @Override
    public String toString() {
        String safeDiseases = (diseases == null || diseases.isBlank()) ? "None" : diseases;
        return fullName + " [" + id + "] | DOB: " + dateOfBirth + " | Diseases: " + safeDiseases;
    }
}
