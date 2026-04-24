package server;

import common.*;
import common.VaccinationService;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class VaccinationServiceImpl extends UnicastRemoteObject implements VaccinationService {
    private static final long serialVersionUID = 1L;
    private final DataStore store;

    public VaccinationServiceImpl(DataStore store) throws RemoteException {
        super();
        this.store = store;
    }

    @Override
    public synchronized String registerPerson(String firstName, String lastName,
            String dateOfBirth, List<String> diseases)
            throws RemoteException {
        try {
            String id = String.format("VAC-%05d", store.nextId());
            var person = new Person(id, firstName, lastName, dateOfBirth);
            if (diseases != null)
                diseases.forEach(d -> person.addDisease(d.trim()));

            var persons = store.loadPersons();
            persons.put(id, person);
            store.savePersons(persons);

            System.out.println("[SERVER] Registered: " + person);
            return "SUCCESS: Person registered with ID = " + id;
        } catch (Exception e) {
            throw new RemoteException("Error registering person: " + e.getMessage());
        }
    }

    @Override
    public synchronized String scheduleAppointment(String personId, String date,
            String time, String center)
            throws RemoteException {
        var persons = store.loadPersons();
        if (!persons.containsKey(personId))
            return "ERROR: Person " + personId + " not found.";

        LocalDate appointmentDate = parseDateOrNull(date, APPOINTMENT_DATE_FORMATTER);
        if (appointmentDate == null)
            return "ERROR: Invalid appointment date. Use format dd/MM/yyyy.";

        LocalTime appointmentTime = parseTimeOrNull(time);
        if (appointmentTime == null)
            return "ERROR: Invalid appointment time. Use format HH:mm.";

        if (center == null || center.trim().isEmpty())
            return "ERROR: Appointment center cannot be empty.";

        if (LocalDateTime.of(appointmentDate, appointmentTime).isBefore(LocalDateTime.now()))
            return "ERROR: Appointment cannot be scheduled in the past.";

        String normalizedDate = appointmentDate.format(APPOINTMENT_DATE_FORMATTER);
        String normalizedTime = appointmentTime.format(APPOINTMENT_TIME_FORMATTER);
        String normalizedCenter = center.trim();

        var appointments = store.loadAppointments();
        var appt = new Appointment(personId, normalizedDate, normalizedTime, normalizedCenter);
        appointments.put(personId, appt);
        store.saveAppointments(appointments);

        System.out.println("[SERVER] Appointment: " + appt);
        return "SUCCESS: Appointment scheduled for " + personId + " on " + normalizedDate + " at " + normalizedTime
                + " (" + normalizedCenter + ")";
    }

    @Override
    public synchronized String createVaccinationRecord(String personId) throws RemoteException {
        if (!store.loadPersons().containsKey(personId))
            return "ERROR: Person " + personId + " not found.";

        var records = store.loadRecords();
        if (records.containsKey(personId))
            return "INFO: Vaccination record already exists for " + personId + ".";

        records.put(personId, new VaccinationRecord(personId));
        store.saveRecords(records);

        System.out.println("[SERVER] Carnet created for: " + personId);
        return "SUCCESS: Vaccination record (carnet) created for " + personId + ".";
    }

    @Override
    public List<String> getDiseases(String personId) throws RemoteException {
        var person = store.loadPersons().get(personId);
        if (person == null)
            return List.of("ERROR: Person " + personId + " not found.");
        var diseases = person.diseases();
        return diseases.isEmpty() ? List.of("No diseases recorded for " + personId + ".") : diseases;
    }

    private static final DateTimeFormatter DOB_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter APPOINTMENT_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter APPOINTMENT_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private static final Set<String> HIGH_RISK_KEYWORDS = Set.of(
            "diabetes", "hypertension", "asthma", "cancer", "cardiac", "heart",
            "chronic", "respiratory", "kidney", "liver", "immune", "pulmonary");

    @Override
    public boolean isEligibleForVaccination(String personId) throws RemoteException {
        if (!store.loadPersons().containsKey(personId))
            return false;

        var record = store.loadRecords().get(personId);
        if (record != null && record.vaccinations().size() >= 2)
            return false;

        var person = store.loadPersons().get(personId);
        if (person == null)
            return false;

        return hasPriorityCondition(person);
    }

    private boolean hasPriorityCondition(Person person) {
        if (hasHighRiskDisease(person))
            return true;

        int age = calculateAge(person.dateOfBirth());
        return age >= 60 || age <= 18;
    }

    private boolean hasHighRiskDisease(Person person) {
        return person.diseases().stream()
                .map(String::toLowerCase)
                .map(String::trim)
                .anyMatch(disease -> HIGH_RISK_KEYWORDS.stream().anyMatch(disease::contains));
    }

    private int calculateAge(String dateOfBirth) {
        try {
            var birthDate = LocalDate.parse(dateOfBirth, DOB_FORMATTER);
            return Period.between(birthDate, LocalDate.now()).getYears();
        } catch (DateTimeParseException e) {
            return -1;
        }
    }

    @Override
    public synchronized String updateVaccinationRecord(String personId, String date,
            String vaccineName, int doseNumber,
            String center) throws RemoteException {
        if (!store.loadPersons().containsKey(personId))
            return "ERROR: Person " + personId + " not found.";

        if (doseNumber <= 0)
            return "ERROR: Dose number must be greater than 0.";

        if (vaccineName == null || vaccineName.trim().isEmpty())
            return "ERROR: Vaccine name cannot be empty.";

        if (center == null || center.trim().isEmpty())
            return "ERROR: Vaccination center cannot be empty.";

        LocalDate vaccinationDate = parseDateOrNull(date, APPOINTMENT_DATE_FORMATTER);
        if (vaccinationDate == null)
            return "ERROR: Invalid vaccination date. Use format dd/MM/yyyy.";

        if (vaccinationDate.isAfter(LocalDate.now()))
            return "ERROR: Vaccination date cannot be in the future.";

        Appointment appointment = store.loadAppointments().get(personId);
        if (appointment == null)
            return "ERROR: No appointment scheduled for " + personId + ". Schedule an appointment first.";

        LocalDate appointmentDate = parseDateOrNull(appointment.date(), APPOINTMENT_DATE_FORMATTER);
        if (appointmentDate == null)
            return "ERROR: Appointment date is invalid for " + personId + ". Please reschedule.";

        if (vaccinationDate.isBefore(appointmentDate))
            return "ERROR: Vaccination cannot be recorded before scheduled appointment date (" + appointment.date() + ").";

        if (vaccinationDate.equals(appointmentDate)) {
            LocalTime appointmentTime = parseTimeOrNull(appointment.time());
            if (appointmentTime != null && appointmentDate.equals(LocalDate.now())
                    && LocalTime.now().isBefore(appointmentTime)) {
                return "ERROR: Vaccination cannot be recorded before scheduled appointment time (" + appointment.time()
                        + ").";
            }
        }

        var records = store.loadRecords();
        var record = records.get(personId);
        if (record == null)
            return "ERROR: No carnet found for " + personId + ". Please create one first.";

        int expectedDose = record.vaccinations().size() + 1;
        if (doseNumber != expectedDose)
            return "ERROR: Invalid dose order. Expected dose " + expectedDose + " for " + personId + ".";

        record.addVaccination(
                vaccinationDate.format(APPOINTMENT_DATE_FORMATTER),
                vaccineName.trim(),
                doseNumber,
                center.trim());
        store.saveRecords(records);

        System.out.println("[SERVER] Updated carnet for " + personId + ": " + vaccineName + " dose " + doseNumber);
        return "SUCCESS: Vaccination record updated for " + personId + ".\n" + record;
    }

    @Override
    public java.util.List<String> listAllPersons() throws RemoteException {
        var persons = store.loadPersons();
        if (persons.isEmpty())
            return List.of("No persons registered.");
        return persons.values().stream()
                .sorted((p1, p2) -> p1.id().compareTo(p2.id()))
                .map(p -> {
                    var diseases = p.diseases();
                    var diseaseLabel = diseases.isEmpty() ? "None" : String.join(", ", diseases);
                    return p.id() + " | " + p.firstName() + " " + p.lastName() + " | " + p.dateOfBirth()
                            + " | Diseases: " + diseaseLabel;
                })
                .toList();
    }

    @Override
    public synchronized List<String> listKnownDiseases() throws RemoteException {
        var diseases = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        for (Person person : store.loadPersons().values()) {
            for (String disease : person.diseases()) {
                String normalized = disease == null ? "" : disease.trim();
                if (!normalized.isEmpty()) {
                    diseases.add(normalized);
                }
            }
        }
        return new ArrayList<>(diseases);
    }

    @Override
    public synchronized List<String> listKnownCenters() throws RemoteException {
        var centers = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);

        for (Appointment appointment : store.loadAppointments().values()) {
            String center = appointment.center() == null ? "" : appointment.center().trim();
            if (!center.isEmpty()) {
                centers.add(center);
            }
        }

        for (VaccinationRecord record : store.loadRecords().values()) {
            for (String vaccination : record.vaccinations()) {
                String center = extractCenterFromVaccination(vaccination);
                if (!center.isEmpty()) {
                    centers.add(center);
                }
            }
        }

        return new ArrayList<>(centers);
    }

    private String extractCenterFromVaccination(String vaccinationEntry) {
        if (vaccinationEntry == null || vaccinationEntry.isBlank()) {
            return "";
        }

        String[] tokens = vaccinationEntry.split("\\|");
        if (tokens.length == 0) {
            return "";
        }

        return tokens[tokens.length - 1].trim();
    }

    @Override
    public synchronized List<String> listAllVaccinationEntries() throws RemoteException {
        Map<String, Person> persons = store.loadPersons();
        Map<String, VaccinationRecord> records = store.loadRecords();

        if (records.isEmpty()) {
            return List.of("No vaccinations recorded.");
        }

        List<String> lines = new ArrayList<>();

        records.values().stream()
                .sorted(Comparator.comparing(VaccinationRecord::personId))
                .forEach(record -> {
                    Person person = persons.get(record.personId());
                    String personName = person == null
                            ? "Unknown Person"
                            : person.firstName() + " " + person.lastName();
                    String dob = person == null ? "" : person.dateOfBirth();

                    for (String vaccination : record.vaccinations()) {
                        String[] parts = parseVaccinationParts(vaccination);
                        String date = parts[0];
                        String vaccine = parts[1];
                        String doseNumber = parts[2];
                        String center = parts[3];

                        lines.add(record.personId() + " | " + personName + " | " + dob + " | "
                                + date + " | " + vaccine + " | " + doseNumber + " | " + center);
                    }
                });

        if (lines.isEmpty()) {
            return List.of("No vaccinations recorded.");
        }

        return lines;
    }

    @Override
    public synchronized List<String> listAllAppointments() throws RemoteException {
        Map<String, Person> persons = store.loadPersons();
        Map<String, Appointment> appointments = store.loadAppointments();
        Map<String, VaccinationRecord> records = store.loadRecords();

        if (appointments.isEmpty()) {
            return List.of("No appointments scheduled.");
        }

        return appointments.values().stream()
                .sorted(Comparator.comparing(Appointment::personId))
                .map(appointment -> {
                    Person person = persons.get(appointment.personId());
                    String personName = person == null
                            ? "Unknown Person"
                            : person.firstName() + " " + person.lastName();
                    String dob = person == null ? "" : person.dateOfBirth();
                    String status = computeAppointmentStatus(appointment, records.get(appointment.personId()));

                    return appointment.personId() + " | " + personName + " | " + dob + " | "
                            + appointment.date() + " | " + appointment.time() + " | " + appointment.center()
                            + " | " + status;
                })
                .toList();
    }

    @Override
    public synchronized String getAppointmentStatus(String personId) throws RemoteException {
        Person person = store.loadPersons().get(personId);
        if (person == null) {
            return "ERROR: Person " + personId + " not found.";
        }

        Appointment appointment = store.loadAppointments().get(personId);
        if (appointment == null) {
            return "No appointment scheduled for " + personId + " (" + person.firstName() + " " + person.lastName()
                    + ").";
        }

        VaccinationRecord record = store.loadRecords().get(personId);
        String status = computeAppointmentStatus(appointment, record);
        int doses = record == null ? 0 : record.vaccinations().size();

        return "Person: " + person.firstName() + " " + person.lastName() + " [" + personId + "]\n"
                + "Appointment: " + appointment.date() + " " + appointment.time() + " @ " + appointment.center()
                + "\n"
                + "Status: " + status + "\n"
                + "Recorded doses: " + doses;
    }

    private String computeAppointmentStatus(Appointment appointment, VaccinationRecord record) {
        LocalDate appointmentDate = parseDateOrNull(appointment.date(), APPOINTMENT_DATE_FORMATTER);
        LocalTime appointmentTime = parseTimeOrNull(appointment.time());

        int doses = record == null ? 0 : record.vaccinations().size();
        if (doses > 0 && hasVaccinationOnOrAfter(record, appointmentDate)) {
            return "Completed (" + doses + " dose(s))";
        }

        if (appointmentDate == null || appointmentTime == null) {
            return "Scheduled (invalid date/time format)";
        }

        LocalDateTime scheduledAt = LocalDateTime.of(appointmentDate, appointmentTime);
        if (LocalDateTime.now().isBefore(scheduledAt)) {
            return "Upcoming";
        }

        return "Pending (scheduled time passed)";
    }

    private boolean hasVaccinationOnOrAfter(VaccinationRecord record, LocalDate appointmentDate) {
        if (record == null || appointmentDate == null) {
            return false;
        }

        for (String vaccination : record.vaccinations()) {
            String[] parts = parseVaccinationParts(vaccination);
            LocalDate vaccinationDate = parseDateOrNull(parts[0], APPOINTMENT_DATE_FORMATTER);
            if (vaccinationDate != null && !vaccinationDate.isBefore(appointmentDate)) {
                return true;
            }
        }

        return false;
    }

    private LocalDate parseDateOrNull(String dateText, DateTimeFormatter formatter) {
        try {
            return LocalDate.parse(dateText, formatter);
        } catch (Exception ex) {
            return null;
        }
    }

    private LocalTime parseTimeOrNull(String timeText) {
        try {
            return LocalTime.parse(timeText, APPOINTMENT_TIME_FORMATTER);
        } catch (Exception ex) {
            return null;
        }
    }

    private String[] parseVaccinationParts(String vaccinationEntry) {
        String[] fallback = new String[] { "", "", "", "" };
        if (vaccinationEntry == null || vaccinationEntry.isBlank()) {
            return fallback;
        }

        String[] tokens = vaccinationEntry.split("\\|");
        if (tokens.length > 0) {
            fallback[0] = tokens[0].trim();
        }
        if (tokens.length > 1) {
            fallback[1] = tokens[1].trim();
        }
        if (tokens.length > 2) {
            String doseToken = tokens[2].trim();
            fallback[2] = doseToken.replaceFirst("(?i)^Dose\\s*", "").trim();
        }
        if (tokens.length > 3) {
            fallback[3] = tokens[3].trim();
        }

        return fallback;
    }
}