import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;
import java.util.stream.*;

/**
 * ╔══════════════════════════════════════════════╗
 * ║     COMMUNITY CLINIC QUEUE MANAGER           ║
 * ║     Single-file Java project                 ║
 * ╚══════════════════════════════════════════════╝
 *
 * JAVA TOPICS COVERED:
 *  1. OOP                - Patient, Doctor, Appointment classes; enums; Comparable
 *  2. Exception Handling - Custom exceptions; try-with-resources; layered catches
 *  3. I/O Fundamentals   - BufferedWriter log file; Scanner console input; CSV export
 *  4. Collections        - PriorityQueue, HashMap, ArrayList, LinkedHashMap
 *  5. Concurrency        - ReentrantLock, ScheduledExecutorService, AtomicInteger
 *
 * HOW TO RUN IN IntelliJ:
 *  File → New → Project → Empty Project
 *  Copy this file into src/
 *  Right-click ClinicApp.java → Run 'ClinicApp.main()'
 */
public class ClinicApp {

    // ═══════════════════════════════════════════════════════════════════
    // SECTION 1 — MODEL CLASSES  (OOP)
    // ═══════════════════════════════════════════════════════════════════

    /**
     * Represents a patient.
     * Implements Comparable so PriorityQueue can order by triage level.
     */
    static class Patient implements Comparable<Patient> {

        enum Priority {
            EMERGENCY(1, "EMERGENCY"),
            URGENT   (2, "URGENT"),
            NORMAL   (3, "NORMAL");

            final int level;
            final String label;
            Priority(int l, String s) { level = l; label = s; }
        }

        private final int    id;
        private final String name;
        private final int    age;
        private final String phone;
        private       Priority priority;
        private final String symptoms;
        private final LocalDateTime registeredAt;
        private       boolean served = false;

        Patient(int id, String name, int age, String phone,
                Priority priority, String symptoms) {

            // — Validation (Exception Handling) —
            if (name == null || name.isBlank())
                throw new IllegalArgumentException("Name cannot be empty.");
            if (age <= 0 || age > 150)
                throw new IllegalArgumentException("Invalid age: " + age);
            if (phone == null || !phone.matches("\\d{10}"))
                throw new IllegalArgumentException("Phone must be 10 digits.");

            this.id           = id;
            this.name         = name.trim();
            this.age          = age;
            this.phone        = phone;
            this.priority     = priority;
            this.symptoms     = symptoms;
            this.registeredAt = LocalDateTime.now();
        }

        // Getters
        int       getId()          { return id; }
        String    getName()        { return name; }
        int       getAge()         { return age; }
        Priority  getPriority()    { return priority; }
        String    getSymptoms()    { return symptoms; }
        LocalDateTime getRegisteredAt() { return registeredAt; }
        boolean   isServed()       { return served; }
        void      markServed()     { served = true; }

        /**
         * Lower priority level = more urgent = comes first in the queue.
         * Ties broken by registration time (FIFO within same tier).
         */
        @Override
        public int compareTo(Patient other) {
            int cmp = Integer.compare(this.priority.level, other.priority.level);
            return cmp != 0 ? cmp : this.registeredAt.compareTo(other.registeredAt);
        }

        @Override
        public String toString() {
            return String.format("[#%04d] %-18s | Age: %3d | %-9s | %s",
                id, name, age, priority.label, symptoms);
        }
    }

    // ─────────────────────────────────────────────────────────────────

    /** Represents a doctor at the clinic. */
    static class Doctor {

        enum Specialty {
            GENERAL_PHYSICIAN("General Physician"),
            PEDIATRICIAN     ("Pediatrician"),
            CARDIOLOGIST     ("Cardiologist"),
            ORTHOPEDIC       ("Orthopedic");

            final String label;
            Specialty(String l) { label = l; }
        }

        private final int       id;
        private final String    name;
        private final Specialty specialty;
        private       boolean   available = true;

        Doctor(int id, String name, Specialty specialty) {
            this.id        = id;
            this.name      = name;
            this.specialty = specialty;
        }

        int       getId()          { return id; }
        String    getName()        { return name; }
        Specialty getSpecialty()   { return specialty; }
        boolean   isAvailable()    { return available; }
        void      setAvailable(boolean a) { available = a; }

        @Override
        public String toString() {
            return String.format("Dr. %-18s | %-20s | %s",
                name, specialty.label,
                available ? "Available" : "Busy");
        }
    }

    // ─────────────────────────────────────────────────────────────────

    /**
     * An appointment between a Patient and a Doctor.
     * Demonstrates COMPOSITION — has-a Patient, has-a Doctor.
     */
    static class Appointment {

        private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss");

        private final int     id;
        private final Patient patient;
        private final Doctor  doctor;
        private final LocalDateTime startTime;
        private       LocalDateTime endTime;
        private       String  notes     = "";
        private       boolean completed = false;

        Appointment(int id, Patient patient, Doctor doctor) {
            this.id        = id;
            this.patient   = patient;
            this.doctor    = doctor;
            this.startTime = LocalDateTime.now();
        }

        void complete(String notes) {
            this.endTime   = LocalDateTime.now();
            this.notes     = notes;
            this.completed = true;
        }

        int       getId()         { return id; }
        Patient   getPatient()    { return patient; }
        Doctor    getDoctor()     { return doctor; }
        boolean   isCompleted()   { return completed; }
        String    getNotes()      { return notes; }
        LocalDateTime getStartTime() { return startTime; }
        LocalDateTime getEndTime()   { return endTime; }

        long getDurationMinutes() {
            if (endTime == null) return -1;
            return Duration.between(startTime, endTime).toMinutes();
        }

        @Override
        public String toString() {
            String end = completed ? endTime.format(FMT) : "In Progress";
            return String.format("Appt#%04d | %-18s → Dr.%-15s | %s → %s",
                id, patient.getName(), doctor.getName(),
                startTime.format(FMT), end);
        }
    }

    // ═══════════════════════════════════════════════════════════════════
    // SECTION 2 — CUSTOM EXCEPTIONS  (Exception Handling)
    // ═══════════════════════════════════════════════════════════════════

    /** Base exception for all clinic errors. */
    static class ClinicException extends RuntimeException {
        ClinicException(String msg) { super(msg); }
    }

    /** Thrown when the queue is empty. */
    static class EmptyQueueException extends ClinicException {
        EmptyQueueException() { super("Queue is empty — no patients waiting."); }
    }

    /** Thrown when all doctors are busy. */
    static class NoDoctorAvailableException extends ClinicException {
        NoDoctorAvailableException() {
            super("All doctors are busy. Please wait.");
        }
    }

    // ═══════════════════════════════════════════════════════════════════
    // SECTION 3 — LOGGER  (I/O Fundamentals)
    // ═══════════════════════════════════════════════════════════════════

    /**
     * Writes timestamped events to a log file using BufferedWriter.
     * Uses try-with-resources so the file is always closed safely.
     */
    static class Logger {

        private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss");

        private final Path logFile;

        Logger() {
            // I/O — create log file using NIO Path API
            String today = LocalDate.now().toString();
            this.logFile = Path.of("clinic-" + today + ".log");
        }

        synchronized void log(String message) {
            String entry = "[" + LocalTime.now().format(FMT) + "] " + message;
            System.out.println(entry);

            // I/O — BufferedWriter in append mode, try-with-resources
            try (BufferedWriter bw = new BufferedWriter(
                     new FileWriter(logFile.toFile(), true))) {
                bw.write(entry);
                bw.newLine();
            } catch (IOException e) {
                System.err.println("Log write failed: " + e.getMessage());
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════
    // SECTION 4 — QUEUE SERVICE  (Collections + Concurrency)
    // ═══════════════════════════════════════════════════════════════════

    /**
     * Core service that manages patients, doctors, and appointments.
     *
     * Collections used:
     *   PriorityQueue<Patient>    — triage ordering (emergency first)
     *   HashMap<Integer, Doctor>  — O(1) doctor lookup by ID
     *   ArrayList<Appointment>    — ordered appointment history
     *
     * Concurrency:
     *   ReentrantLock             — thread-safe queue + doctor updates
     *   ScheduledExecutorService  — background monitor thread
     *   AtomicInteger             — lock-free ID generation
     */
    static class ClinicQueueService {

        // — Collections —
        private final PriorityQueue<Patient>    queue       = new PriorityQueue<>();
        private final Map<Integer, Doctor>      doctorMap   = new HashMap<>();
        private final List<Appointment>         appointments = new ArrayList<>();

        // — Concurrency —
        private final ReentrantLock             lock        = new ReentrantLock();
        private final ScheduledExecutorService  scheduler   =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "QueueMonitor");
                t.setDaemon(true);
                return t;
            });
        private final AtomicInteger patientIdGen     = new AtomicInteger(1000);
        private final AtomicInteger appointmentIdGen = new AtomicInteger(1);

        private final Logger logger;

        ClinicQueueService(Logger logger) {
            this.logger = logger;
            seedDoctors();
            startMonitor();
        }

        // ── Doctors ─────────────────────────────────────────────────

        private void seedDoctors() {
            List.of(
                new Doctor(1, "Sharma", Doctor.Specialty.GENERAL_PHYSICIAN),
                new Doctor(2, "Verma",  Doctor.Specialty.PEDIATRICIAN),
                new Doctor(3, "Mehta",  Doctor.Specialty.CARDIOLOGIST),
                new Doctor(4, "Patel",  Doctor.Specialty.ORTHOPEDIC)
            ).forEach(d -> doctorMap.put(d.getId(), d));
        }

        Collection<Doctor> getDoctors() {
            return Collections.unmodifiableCollection(doctorMap.values());
        }

        // ── Patients ─────────────────────────────────────────────────

        Patient registerPatient(String name, int age, String phone,
                                Patient.Priority priority, String symptoms) {
            // Patient constructor validates — exception propagates up if invalid
            Patient p = new Patient(
                patientIdGen.getAndIncrement(),
                name, age, phone, priority, symptoms
            );
            lock.lock();
            try {
                queue.offer(p);   // PriorityQueue orders by compareTo
                logger.log("Registered: " + p);
            } finally {
                lock.unlock();
            }
            return p;
        }

        // ── Call next patient ────────────────────────────────────────

        /**
         * Assigns the highest-priority patient to an available doctor.
         * Lock ensures atomic read-modify across queue AND doctorMap.
         */
        Appointment callNext() {
            lock.lock();
            try {
                if (queue.isEmpty()) throw new EmptyQueueException();

                Doctor doctor = doctorMap.values().stream()
                    .filter(Doctor::isAvailable)
                    .findFirst()
                    .orElseThrow(NoDoctorAvailableException::new);

                Patient patient = queue.poll();   // highest priority out
                doctor.setAvailable(false);

                Appointment appt = new Appointment(
                    appointmentIdGen.getAndIncrement(), patient, doctor);
                appointments.add(appt);
                logger.log("Called: " + patient.getName() +
                           " → Dr." + doctor.getName());
                return appt;

            } finally {
                lock.unlock();
            }
        }

        // ── Complete appointment ──────────────────────────────────────

        void completeAppointment(int apptId, String notes) {
            lock.lock();
            try {
                Appointment appt = appointments.stream()
                    .filter(a -> a.getId() == apptId && !a.isCompleted())
                    .findFirst()
                    .orElseThrow(() -> new ClinicException(
                        "No active appointment with ID: " + apptId));

                appt.complete(notes);
                appt.getPatient().markServed();
                appt.getDoctor().setAvailable(true);   // free the doctor
                logger.log("Completed appt#" + apptId +
                           " | Duration: " + appt.getDurationMinutes() + " min");
            } finally {
                lock.unlock();
            }
        }

        // ── Queue info ────────────────────────────────────────────────

        int getQueueSize() {
            lock.lock();
            try { return queue.size(); }
            finally { lock.unlock(); }
        }

        List<Patient> getQueueSnapshot() {
            lock.lock();
            try {
                return queue.stream().sorted().collect(Collectors.toList());
            } finally { lock.unlock(); }
        }

        List<Appointment> getAppointments() {
            return Collections.unmodifiableList(appointments);
        }

        int activeCount() {
            return (int) appointments.stream()
                .filter(a -> !a.isCompleted()).count();
        }

        // ── Background monitor (Concurrency) ─────────────────────────

        /**
         * ScheduledExecutorService runs this every 60 seconds on a
         * daemon thread — logs queue depth without blocking the main thread.
         */
        private void startMonitor() {
            scheduler.scheduleAtFixedRate(() -> {
                lock.lock();
                try {
                    long free = doctorMap.values().stream()
                        .filter(Doctor::isAvailable).count();
                    logger.log("[MONITOR] Waiting: " + queue.size() +
                               " | Active: " + activeCount() +
                               " | Doctors free: " + free);
                } finally { lock.unlock(); }
            }, 1, 1, TimeUnit.MINUTES);
        }

        void shutdown() { scheduler.shutdown(); }
    }

    // ═══════════════════════════════════════════════════════════════════
    // SECTION 5 — CSV REPORT  (I/O Fundamentals)
    // ═══════════════════════════════════════════════════════════════════

    /**
     * Exports today's appointments to a CSV file.
     * Uses PrintWriter + try-with-resources.
     */
    static void exportCSV(List<Appointment> appointments) {
        String filename = "report-" + LocalDate.now() + ".csv";
        try (PrintWriter pw = new PrintWriter(new FileWriter(filename))) {
            pw.println("ID,Patient,Age,Priority,Doctor,Start,End,Minutes,Notes");
            for (Appointment a : appointments) {
                pw.printf("%d,%s,%d,%s,%s,%s,%s,%s,%s%n",
                    a.getId(),
                    a.getPatient().getName(),
                    a.getPatient().getAge(),
                    a.getPatient().getPriority().label,
                    a.getDoctor().getName(),
                    a.getStartTime().format(DateTimeFormatter.ofPattern("HH:mm")),
                    a.isCompleted()
                        ? a.getEndTime().format(DateTimeFormatter.ofPattern("HH:mm"))
                        : "IN_PROGRESS",
                    a.getDurationMinutes() >= 0
                        ? String.valueOf(a.getDurationMinutes()) : "-",
                    a.getNotes().replace(",", ";")
                );
            }
            System.out.println("Report saved: " + filename);
        } catch (IOException e) {
            System.out.println("Could not save report: " + e.getMessage());
        }
    }

    // ═══════════════════════════════════════════════════════════════════
    // SECTION 6 — DAILY STATS  (Collections — groupingBy, stream ops)
    // ═══════════════════════════════════════════════════════════════════

    static void showStats(List<Appointment> appointments) {
        long completed = appointments.stream().filter(Appointment::isCompleted).count();
        long inProg    = appointments.size() - completed;

        OptionalDouble avg = appointments.stream()
            .filter(Appointment::isCompleted)
            .mapToLong(Appointment::getDurationMinutes)
            .filter(d -> d >= 0)
            .average();

        // LinkedHashMap preserves insertion order for display
        Map<String, Long> byPriority = new LinkedHashMap<>();
        for (Patient.Priority p : Patient.Priority.values()) {
            long cnt = appointments.stream()
                .filter(a -> a.getPatient().getPriority() == p).count();
            if (cnt > 0) byPriority.put(p.label, cnt);
        }

        // TreeMap sorts doctor names alphabetically
        Map<String, Long> byDoctor = new TreeMap<>(
            appointments.stream()
                .filter(Appointment::isCompleted)
                .collect(Collectors.groupingBy(
                    a -> a.getDoctor().getName(), Collectors.counting()))
        );

        System.out.println("\n══════════ Daily Summary ══════════");
        System.out.printf("  Total registered : %d%n", appointments.size());
        System.out.printf("  Completed        : %d%n", completed);
        System.out.printf("  In progress      : %d%n", inProg);
        System.out.printf("  Avg consult time : %.1f min%n",
            avg.isPresent() ? avg.getAsDouble() : 0.0);
        if (!byPriority.isEmpty()) {
            System.out.println("  By priority:");
            byPriority.forEach((k, v) ->
                System.out.printf("    %-12s %d%n", k, v));
        }
        if (!byDoctor.isEmpty()) {
            System.out.println("  By doctor:");
            byDoctor.forEach((k, v) ->
                System.out.printf("    Dr.%-14s %d patient(s)%n", k, v));
        }
        System.out.println("════════════════════════════════════\n");
    }

    // ═══════════════════════════════════════════════════════════════════
    // SECTION 7 — MAIN / MENU  (I/O — Scanner)
    // ═══════════════════════════════════════════════════════════════════

    private static final Scanner scanner = new Scanner(System.in);
    private static ClinicQueueService service;

    public static void main(String[] args) {
        Logger logger = new Logger();
        service = new ClinicQueueService(logger);

        Runtime.getRuntime().addShutdownHook(
            new Thread(() -> service.shutdown()));

        System.out.println("""
            ╔══════════════════════════════════════════╗
            ║   COMMUNITY CLINIC QUEUE MANAGER         ║
            ╚══════════════════════════════════════════╝
            Doctors loaded. Type a number and press Enter.
            """);

        boolean running = true;
        while (running) {
            printMenu();
            String choice = scanner.nextLine().trim();
            switch (choice) {
                case "1" -> registerPatient();
                case "2" -> callNext();
                case "3" -> completeAppointment();
                case "4" -> viewQueue();
                case "5" -> viewDoctors();
                case "6" -> viewAppointments();
                case "7" -> exportCSV(service.getAppointments());
                case "8" -> showStats(service.getAppointments());
                case "0" -> running = false;
                default  -> System.out.println("  Invalid option, try again.");
            }
        }
        System.out.println("Goodbye!");
    }

    static void printMenu() {
        System.out.printf("""
            ──────────────────────────────────────
            Queue: %d waiting | %d in consultation
            ──────────────────────────────────────
            1. Register patient    5. View doctors
            2. Call next patient   6. View appointments
            3. Complete appt       7. Export CSV report
            4. View queue          8. Daily statistics
                                   0. Exit
            → """,
            service.getQueueSize(), service.activeCount());
    }

    // ── Action methods ────────────────────────────────────────────────

    static void registerPatient() {
        System.out.println("\n-- Register Patient --");
        try {
            System.out.print("Name: ");
            String name = scanner.nextLine().trim();

            System.out.print("Age: ");
            int age = Integer.parseInt(scanner.nextLine().trim());

            System.out.print("Phone (10 digits): ");
            String phone = scanner.nextLine().trim();

            System.out.println("Priority: 1=EMERGENCY  2=URGENT  3=NORMAL");
            System.out.print("Choice: ");
            int p = Integer.parseInt(scanner.nextLine().trim());
            Patient.Priority priority = switch (p) {
                case 1 -> Patient.Priority.EMERGENCY;
                case 2 -> Patient.Priority.URGENT;
                default -> Patient.Priority.NORMAL;
            };

            System.out.print("Symptoms: ");
            String symptoms = scanner.nextLine().trim();

            Patient patient = service.registerPatient(
                name, age, phone, priority, symptoms);
            System.out.printf("Registered! ID: #%04d | Queue position: %d%n",
                patient.getId(), service.getQueueSize());

        } catch (NumberFormatException e) {
            System.out.println("Invalid number — please try again.");
        } catch (IllegalArgumentException | ClinicException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    static void callNext() {
        System.out.println("\n-- Calling Next Patient --");
        try {
            Appointment a = service.callNext();
            System.out.printf("""
                Patient : %s (#%04d) | %s
                Doctor  : Dr. %s (%s)
                Appt ID : #%04d
                Symptoms: %s
                %n""",
                a.getPatient().getName(), a.getPatient().getId(),
                a.getPatient().getPriority().label,
                a.getDoctor().getName(), a.getDoctor().getSpecialty().label,
                a.getId(),
                a.getPatient().getSymptoms());

        } catch (EmptyQueueException | NoDoctorAvailableException e) {
            System.out.println(e.getMessage());
        }
    }

    static void completeAppointment() {
        System.out.println("\n-- Complete Appointment --");
        List<Appointment> active = service.getAppointments().stream()
            .filter(a -> !a.isCompleted()).toList();

        if (active.isEmpty()) {
            System.out.println("No active appointments.");
            return;
        }
        active.forEach(a -> System.out.printf(
            "  #%04d → %s | Dr.%s%n",
            a.getId(), a.getPatient().getName(), a.getDoctor().getName()));

        try {
            System.out.print("Appointment ID: ");
            int id = Integer.parseInt(scanner.nextLine().trim());
            System.out.print("Doctor's notes: ");
            String notes = scanner.nextLine().trim();
            service.completeAppointment(id, notes);
            System.out.println("Done. Doctor is now free.");
        } catch (NumberFormatException e) {
            System.out.println("Invalid ID.");
        } catch (ClinicException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    static void viewQueue() {
        System.out.println("\n-- Current Queue --");
        List<Patient> q = service.getQueueSnapshot();
        if (q.isEmpty()) { System.out.println("  Queue is empty."); return; }
        int pos = 1;
        for (Patient p : q)
            System.out.printf("  %2d. %s%n", pos++, p);
    }

    static void viewDoctors() {
        System.out.println("\n-- Doctors --");
        service.getDoctors().forEach(d -> System.out.println("  " + d));
    }

    static void viewAppointments() {
        System.out.println("\n-- Today's Appointments --");
        List<Appointment> list = service.getAppointments();
        if (list.isEmpty()) { System.out.println("  None yet."); return; }
        list.forEach(a -> System.out.println("  " + a));
    }
}
