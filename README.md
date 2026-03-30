# 🏥 Community Clinic Queue Manager

> A Java console application that replaces the chaotic paper-token system at small community clinics with a smart, triage-ordered digital queue.

---

## Why I Built This

If you've ever been to a small clinic in India, you know the drill — you walk in, get a hand-written token, and then just... wait. It doesn't matter if you're there for a routine check-up or you're doubled over in pain. You wait in the same line, in the same order.

I built this project to solve that. It's not a hospital management system — it's something much simpler: a tool for the front desk to register patients, automatically sort them by urgency, and assign them to whichever doctor is free. Emergency cases jump to the front. The whole session gets logged, and at the end of the day you can export a CSV report.

It's a course project, but it's solving a real problem I've actually seen.

---

## What It Does

- Registers patients with name, age, phone, symptoms, and triage priority
- Automatically queues EMERGENCY patients ahead of URGENT, and URGENT ahead of NORMAL
- Assigns the next patient to whichever doctor is currently free
- Records consultation notes when a doctor finishes
- Logs every event to a timestamped `.log` file
- Exports a daily `.csv` report of all appointments
- Shows a daily stats summary — avg consultation time, busiest doctor, breakdown by priority

---

## How to Run It

**You need:** IntelliJ IDEA + Java 17 (or any Java 17+ JDK)

**Steps:**
1. Open IntelliJ → **File → New → Project → Java** → click Create
2. Right-click the `src` folder → **New → Java Class** → name it `ClinicApp`
3. Delete the generated code, paste in the contents of `src/ClinicApp.java`
4. Click the green ▶ button next to `public static void main`

That's it. No Maven, no dependencies, no configuration. Everything runs on the Java standard library.

---

## Using the App

When you run it, four doctors are loaded automatically. Then you get this menu:

```
Queue: 0 waiting | 0 in consultation
──────────────────────────────────────
1. Register patient    5. View doctors
2. Call next patient   6. View appointments
3. Complete appt       7. Export CSV report
4. View queue          8. Daily statistics
                       0. Exit
```

**A typical session:**
1. Front desk uses option **1** to register each patient as they walk in
2. When a doctor is free, option **2** pulls the highest-priority patient and assigns them
3. After consultation, option **3** marks it complete with the doctor's notes
4. Option **8** gives a quick summary of the day
5. Option **7** exports everything to a CSV

---

## Files Created at Runtime

| File | What it is |
|---|---|
| `clinic-YYYY-MM-DD.log` | Every action timestamped, written automatically |
| `report-YYYY-MM-DD.csv` | Daily appointment export, generated on demand |

---

## Java Topics Covered

| Topic | Where and why |
|---|---|
| **OOP** | `Patient` implements `Comparable<Patient>` so the priority queue sorts itself. `Appointment` uses composition. Enums replace magic strings. Validation lives in constructors. |
| **Exception Handling** | Custom hierarchy: `ClinicException` → `EmptyQueueException`, `NoDoctorAvailableException`. `try-with-resources` on every file operation. |
| **I/O Fundamentals** | `BufferedWriter` (log), `PrintWriter` (CSV), `Scanner` (console input), NIO `Path` API. |
| **Collections Framework** | `PriorityQueue<Patient>` for triage ordering, `HashMap` for O(1) doctor lookup, `ArrayList` for history, `TreeMap` and `LinkedHashMap` in stats. |
| **Concurrency** | `ReentrantLock` makes queue + doctor updates atomic. `ScheduledExecutorService` for background monitoring. `AtomicInteger` for thread-safe ID generation. |

---

## Project Structure

```
ClinicQueueManager/
├── src/
│   └── ClinicApp.java       ← entire application, no dependencies
├── docs/
│   └── report.docx          ← project report
├── README.md
└── .gitignore
```

---

## Limitations

Data lives in memory only and resets when you close the app. This was intentional — keeping the project dependency-free means anyone can run it with just a JDK and IntelliJ. For production use, a database like SQLite would be the next step.

---

## Author

**Vijay** — Java Programming Course, 2026  
Bhopal, Madhya Pradesh

*Problem observed at local community clinics where paper-token queues treat a chest-pain patient and a routine check-up identically.*
