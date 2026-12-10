<p align="center">
  <img src="assets/java-project-mark.svg" alt="Java project mark with a stylized coffee cup" width="160" height="164">
</p>
<h1 align="center">Bootcamp Manager</h1>
<p align="center">Schedule bootcamps, enroll developers, and track learning progress and experience points (XP).</p>
<p align="center">
  <img src="https://img.shields.io/badge/Java-21-A24F00?style=for-the-badge&amp;labelColor=30363D" alt="Java 21">
  <img src="https://img.shields.io/badge/Maven-3.9.16-C71A36?style=for-the-badge&amp;labelColor=30363D" alt="Validated with Maven 3.9.16">
  <img src="https://img.shields.io/badge/SQLite-3.54-0F5176?style=for-the-badge&amp;labelColor=30363D" alt="SQLite 3.54">
  <img src="https://img.shields.io/badge/Test_baseline-451_passed-216E39?style=for-the-badge&amp;labelColor=30363D" alt="Test baseline of 451 passing tests">
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-GPLv3-7356A8?style=for-the-badge&amp;labelColor=30363D" alt="Licensed under GPL-3.0-only">
  </a>
</p>

## 📖 Overview

Bootcamp Manager is a Java-based command-line application designed to manage the learning lifecycle of developers participating in bootcamps.

The project focuses on object-oriented programming, separation of concerns, business rule enforcement, relational database persistence, and automated testing.

Its architecture emphasizes maintainability, data integrity, and testability while keeping the application lightweight and independent of application frameworks.

## ✨ Features

- Register developers and look them up by ID or name.
- Schedule bootcamps, list them, and look up their catalogs by ID.
- Add courses to a bootcamp catalog.
- Add dated mentorships to a bootcamp catalog.
- Enroll developers in bootcamps and list or look up enrollments.
- Record content completion for an enrollment.
- Track pending and completed content for each enrollment.
- Calculate earned and available XP.
- Save catalogs, enrollments, and completions in a local SQLite database.

## 🚀 Getting Started

### 📋 Prerequisites

- Git to clone the repository.
- JDK 21 with `java` on your `PATH`.
- Apache Maven, with `mvn` on your `PATH`. The build was verified with Maven 3.9.16.
- A UTF-8 terminal. In a Windows console that uses another code page, run `chcp 65001` before starting the CLI so accented names are read correctly.

### ▶️ Build and Run

These commands use the same syntax in PowerShell and POSIX shells.

1. Clone the repository and enter the project directory.

   ```bash
   git clone https://github.com/yurijserrano/bootcamp-manager.git
   cd bootcamp-manager
   ```

2. Compile the project, run its tests, and package the JAR.

   ```bash
   mvn clean package
   ```

3. Launch the CLI with the runtime dependencies supplied by Maven.

   ```bash
   mvn exec:exec
   ```

   The launch goal provides the runtime classpath to Java. The packaged JAR requires that classpath and has no `Main-Class` manifest entry.

Flyway validates the migration history and applies pending migrations before the menu opens. By default the application creates or opens `bootcamp-manager.db` in the current working directory. To pass a single database file path to the entry point, keep the classpath and main class in the Maven arguments, then append the path. The parent directory must already exist.

```bash
mvn "-Dexec.args=-cp %classpath br.com.yuriserrano.bootcampmanager.BootcampManagerApplication ../bootcamp-demo.db" exec:exec
```

## 💻 Using the CLI

Enter the number of an action at the menu prompt. Use `yyyy-MM-dd` for dates and the IDs shown by the CLI to refer to existing records.

<details>
<summary>CLI menu</summary>

```text
=== Bootcamp Manager ===
1 - Find developer by ID
2 - Find developers by name
3 - Register developer
4 - Schedule bootcamp
5 - List bootcamps
6 - Find bootcamp by ID
7 - Add course to bootcamp
8 - Add mentorship to bootcamp
9 - Enroll developer in bootcamp
10 - Find enrollment by ID
11 - List enrollments
12 - Complete content
0 - Exit
```

</details>

### 🧭 Example Session

1. Register **João Silva** with `joao.silva@example.com` using option `3`. Try `silva` with option `2` and note João's developer ID.
2. Schedule **Java Foundations** using option `4`. Use tomorrow as the start date and a later day as the end date. Note the bootcamp ID.
3. Add a 4-hour **Java Basics** course with option `7`, then add a **Career Q&A** mentorship with option `8`. Pick a mentorship date within the bootcamp period. Use option `6` to see the content IDs and available XP.
4. Enroll João with option `9` using the developer and bootcamp IDs. Enter the resulting enrollment ID and the course ID under option `12` to record completion.
5. Look up the enrollment with option `10`. The course is completed, the mentorship is pending, and João has earned **40 of 70 XP**. Option `11` shows a summary for each enrollment.

<a href="assets/cli-example.svg">
  <picture>
    <source media="(max-width: 600px)" srcset="assets/cli-example.svg#compact" width="430">
    <img src="assets/cli-example.svg" alt="CLI menu and enrollment lookup for João Silva in Java Foundations. Java Basics is completed, Career Q&amp;A is pending, and João has earned 40 of 70 XP. Select the image to open the full terminal." width="900">
  </picture>
</a>

*Vector illustration of a real CLI session.*

## 📐 Business Rules

### 👤 Developers

- Registration requires a nonblank name and email address and assigns a developer ID. Developers can share a name when their email addresses are distinct. Email uniqueness ignores surrounding whitespace and letter case under the application's Java comparison policy.
- Lookup by ID returns a single developer when found. Name search accepts full or partial names, ignores case and accents, and returns all literal substring matches. For example, `joao` matches `João Silva`.

### 🗓️ Bootcamps and Catalogs

- A new bootcamp requires a name and description. Its start date must be today or later, and its end date must be on or after its start date. The running application uses the system's local date.
- Each content item has a title and description. Course duration must be a whole number from 1 to 214,748,364 hours so that the XP fits in a Java `int`. A mentorship date must fall within the bootcamp period, including the first and last day.
- The first successful enrollment permanently locks the catalog. SQLite triggers block changes to catalog items and prevent the catalog from being unlocked.

### 🎓 Enrollment, Completion, and XP

- Enrollment requires an existing developer and a bootcamp with at least one content item. Each developer can enroll once per bootcamp.
- Developers can enroll before the bootcamp starts and through its end date, inclusive. Existing enrollments can still record completions after the end date.
- Each enrollment can complete any item in its own catalog once. Duplicate completion requests are rejected and award no additional XP.

| Measure | Calculation |
| --- | --- |
| Course XP | `duration in hours × 10` |
| Mentorship XP | `30` per mentorship |
| Available XP | Sum of the XP for every item in a bootcamp's catalog |
| Earned XP | Sum of the XP for items completed in the individual enrollment |

## 🛠️ Technology Stack

- **Java 21** — application, domain model, and command-line interface.
- **Apache Maven 3.9.16** — verified build tool for compiling, testing, packaging, and launching the application.
- **SQLite 3.54** — embedded relational database stored in a local file.
- **JDBC and Xerial SQLite JDBC 3.54.1.0** — the Java database access API and its SQLite driver, respectively.
- **Flyway Core 13.12.2** — versioned database migrations applied at startup.
- **JUnit Jupiter 6.1.3** — automated tests executed by Maven Surefire.

Build and dependency versions are declared in the [Maven POM](pom.xml).

## 🏗️ Architecture

[`BootcampManagerApplication`](src/main/java/br/com/yuriserrano/bootcampmanager/BootcampManagerApplication.java) initializes SQLite, wires the services, and starts `BootcampCli`. The CLI collects and validates input at the prompts. Services and domain objects enforce business rules. The bootcamp service uses a repository, developer services use the developer DAO, and the enrollment service coordinates the developer, bootcamp, and enrollment DAOs.

```mermaid
flowchart TD
    App[Application entry point] --> Migrator[Flyway migrator]
    App --> CLI[BootcampCli]
    CLI --> Services[Application services]
    Services -->|Bootcamps| Repository[Bootcamp repository]
    Services -->|Developers and enrollments| DAOs[SQLite DAOs]
    Repository --> DAOs
    Migrator --> Connections[SQLite connection factory]
    DAOs --> Connections
    Connections --> Database[(SQLite file)]
```

The CLI handles invalid input and business-rule violations with menu feedback. The persistence adapters translate SQL failures into application exceptions, including a specific duplicate-email error. Initialization failures are reported to standard error and stop startup with a nonzero exit status.

### 📂 Project Structure

```text
bootcamp-manager/
├── LICENSE
├── README.md
├── pom.xml
├── assets/
│   ├── java-project-mark.svg
│   └── cli-example.svg
└── src/
    ├── main/
    │   ├── java/
    │   │   ├── br/com/yuriserrano/bootcampmanager/
    │   │   │   ├── BootcampManagerApplication.java
    │   │   │   ├── cli/
    │   │   │   ├── model/
    │   │   │   ├── service/
    │   │   │   ├── repository/
    │   │   │   ├── persistence/
    │   │   │   │   └── dao/
    │   │   │   └── search/
    │   │   └── db/migration/        # V2 and V3 Java migrations
    │   └── resources/db/migration/  # V1 SQL migration
    └── test/
        ├── java/                    # JUnit tests organized by package
        └── resources/               # JUnit configuration
```

### 🧩 Domain Model

An `Enrollment` links one `Developer` to one `Bootcamp` and tracks completed content IDs. The `Bootcamp` holds the ordered catalog. `Course` and `Mentorship` extend `Content` and provide their own XP calculations.

```mermaid
classDiagram
    class Content {
        <<abstract>>
        +calculateXp()
    }
    Content <|-- Course
    Content <|-- Mentorship
    Enrollment "0..*" --> "1" Developer
    Enrollment "0..*" --> "1" Bootcamp
    Bootcamp "1" --> "0..*" Content : catalog
```

## 💾 Persistence

SQLite connections enable foreign-key enforcement. Catalog changes, enrollment, and content completion use write transactions. Database constraints enforce unique enrollment pairs and tie each completion to a content item in the enrollment's bootcamp.

### 🗃️ Schema and Migrations

| Version | Change |
| --- | --- |
| [V1](src/main/resources/db/migration/V1__create_initial_schema.sql) | Creates developers, bootcamps, contents, enrollments, and completions with relational constraints and catalog-lock triggers. |
| [V2](src/main/java/db/migration/V2__add_developer_name_search.java) | Adds and backfills `developers.name_search` with normalized developer names. |
| [V3](src/main/java/db/migration/V3__enforce_unique_developer_emails.java) | Checks legacy email addresses for conflicts, then creates the unique `developers_email_unique` expression index. |

```mermaid
erDiagram
    developers ||..o{ enrollments : registers
    bootcamps ||..o{ enrollments : receives
    bootcamps ||--o{ contents : contains
    enrollments ||--o{ completed_contents : records
    contents ||..o{ completed_contents : tracks
```

Both content types are stored in `contents` and identified by `kind`. Content IDs are scoped to a bootcamp. `completed_contents` uses composite foreign keys to connect the enrollment and the content item within that same bootcamp.

> [!IMPORTANT]
> If legacy developer emails compare as equal under the V3 policy, the migration stops before creating the unique index and reports conflicting developer IDs. Startup stops and preserves the existing data for manual review.

### ⚠️ SQLite Tool Compatibility

The [connection factory](src/main/java/br/com/yuriserrano/bootcampmanager/persistence/SqliteConnectionFactory.java) registers `BOOTCAMP_EMAIL_V1` programmatically on every application and Flyway connection. The V3 index depends on this collation, which applies Java's `String.strip()` to both values and then compares them with `String.compareToIgnoreCase()`.

External SQLite tools need the same named collation and equivalent comparison behavior for operations that depend on the index. Examples include writes to `developers` that maintain the index, queries that explicitly use the collation, rebuilding the index, and running `PRAGMA integrity_check` when it checks the index. Future schema changes must preserve the same email equivalence and index ordering or deliberately migrate to a newly versioned comparison policy.

## 🧪 Testing

Run the complete suite from the project directory.

```bash
mvn test
```

The validated baseline is **451 passing tests** with zero failures, errors, or skips. The [test suite](src/test/java/br/com/yuriserrano/bootcampmanager) includes the following categories.

- **Unit tests** cover domain validation, XP, and name normalization.
- **CLI tests** exercise prompts, input validation, and displayed results.
- **Integration tests** exercise application startup and data restored after a restart.
- **Persistence tests** use temporary SQLite files to verify DAOs, constraints, and transaction behavior.
- **Migration tests** cover schema upgrades, name backfill, and rejection of conflicting legacy emails with existing records preserved.
- **Concurrency tests** cover competing registrations, enrollment and catalog writes, and transaction consistency.

## 🔮 Future Improvements

Potential improvements include the following work.

- Split the CLI by workflow and reorganize integration tests as they grow.
- Give specific reasons when an enrollment is rejected and check that the developer exists before asking for the bootcamp ID.
- Evaluate a normalized email key as an alternative to the custom collation while preserving email equivalence and stored data.
- Profile enrollment queries if larger datasets show a measurable slowdown, then optimize the paths that account for it.

## 👨‍💻 Author

**Yuri Serrano**

Original author and maintainer of Bootcamp Manager.

- GitHub: [@yurijserrano](https://github.com/yurijserrano)

## ⚖️ License

Copyright © 2026 Yuri Serrano.

This project is licensed under the GNU General Public License v3.0 only (GPL-3.0-only).

See the [LICENSE](LICENSE) file for the full license text.

Third-party dependencies remain under their respective licenses. The redistribution terms for `extension-functions.c`, which is embedded in SQLite JDBC, remain to be verified for any future distribution that bundles third-party libraries or distributes the combined application.
