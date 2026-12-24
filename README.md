# Internship Tracker

[![Tests](https://github.com/DajasX/internship_tracker_project/actions/workflows/tests.yml/badge.svg?branch=main)](https://github.com/DajasX/internship_tracker_project/actions/workflows/tests.yml)

An app for keeping track of internship applications: where you applied,
what stage each application is at, how well your skills match, and how your
search is going overall. It works in a browser and in the console.

![List of applications with statuses and skill match](docs/applications.jpg)

<details>
<summary>More screenshots</summary>

Skill match for one application:

![Skill match: 50%, missing REST and Docker](docs/skill-match.jpg)

Statistics:

![Conversion funnel, results by month and missing skills](docs/statistics.jpg)

The companies in the screenshots are made up.

</details>

## Features

- Add an application: company, position, link to the posting, optional note
  and application date (defaults to today)
- List all applications or filter them by status
- Change an application's status with an optional comment
- Edit company, position, link, note and application date
- Full status history for every application (what changed and when)
- Statistics: applications per status, rejections, conversion funnel
  (sent → moved forward → interview → offer), average response time
  and results by the month applications were sent
- Interviews: date and time, type, link to the call and note;
  a list of upcoming interviews, earliest first
- Skill match: enter your skills and the skills each posting requires, and see
  how well they match and what is missing; JS and JavaScript or Postgres and
  PostgreSQL count as the same skill
- Skills from a posting: paste its text when adding an application or later, and the
  known technologies in it are added to the required skills
- Missing skills: which skills you lack are required most often
- Export all applications to a CSV file for Excel, Numbers or Google Sheets
- Delete an application

### Statuses

| Status    | Meaning                            |
|-----------|------------------------------------|
| Wishlist  | Want to apply, haven't yet         |
| Applied   | Application sent                   |
| Test task | Received a test assignment         |
| Interview | Got invited to an interview        |
| Offer     | Received an offer                  |
| Rejected  | Got rejected                       |
| Withdrawn | Withdrew the application myself    |

## Tech stack

- Java 21
- Maven
- SQLite (via [sqlite-jdbc](https://github.com/xerial/sqlite-jdbc)) — plain JDBC, no ORM
- Spring Boot (Spring MVC, Thymeleaf) for the web interface
- JUnit

## Getting started

### Requirements

- JDK 21 or newer
- Maven 3.9+

### Build

```bash
mvn package
```

This creates a runnable jar with all dependencies: `target/internship-tracker.jar`.

### Run

```bash
java -jar target/internship-tracker.jar
```

Data is stored in `tracker.db` in the current directory. To use a different
database file, pass its path as an argument:

```bash
java -jar target/internship-tracker.jar path/to/my.db
```

### Web interface

```bash
java -jar target/internship-tracker.jar --web
```

Then open http://localhost:8080. To stop it, press Ctrl+C in the terminal.
On macOS you can double-click `start.command` instead: it builds the project if
needed, starts the site and opens the browser.
It uses the same `tracker.db`; a different file can be passed after `--web`.

In the browser you can search and filter applications, add and edit them,
change the status, plan interviews, see statistics and skill match, export to CSV
and delete applications.

The web interface has no login, so it only accepts connections from
the same computer.

### Tests

```bash
mvn test
```

Tests use an in-memory SQLite database (`:memory:`), so they never touch
your `tracker.db`. `mvn package` also runs them before building the jar.
GitHub Actions runs them for every pull request and every push to `main`.

## Project structure

```
src/main/java/com/tracker/
├── Main.java                         entry point
├── model/
│   ├── Application.java              an internship application
│   ├── Interview.java                an interview for an application
│   ├── InterviewType.java            HR, technical, final, other
│   ├── Status.java                   application stages
│   └── StatusChange.java             one entry in the status history
├── repository/
│   ├── ApplicationRepository.java    storage interface
│   ├── SqliteApplicationRepository.java  SQLite implementation
│   ├── InterviewRepository.java      interview storage interface
│   ├── SqliteInterviewRepository.java    SQLite implementation
│   ├── SkillRepository.java          storage interface for your skills
│   ├── SqliteSkillRepository.java    SQLite implementation
│   └── Database.java                 connection and schema
├── service/
│   ├── TrackerService.java           adding applications, changing statuses
│   ├── InterviewService.java         interviews and upcoming events
│   ├── StatisticsService.java        statistics
│   ├── SkillService.java             your skills, requirements and match
│   ├── SkillNames.java               list parsing and synonyms
│   ├── SkillFinder.java              finds skills in the text of a posting
│   └── CsvExporter.java              export to CSV
├── ui/
│   └── ConsoleMenu.java              console menu
└── web/
    ├── WebApplication.java           Spring Boot setup
    ├── ApplicationController.java    pages with applications
    ├── ApplicationForm.java          what the user typed in the form
    ├── InterviewController.java      page with upcoming interviews
    ├── InterviewForm.java            what the user typed in the interview form
    ├── StatisticsController.java     page with statistics
    ├── SkillController.java          page with your skills
    └── LocalRequestsFilter.java      rejects requests from other websites

src/main/resources/
├── application.properties            web interface settings
├── templates/                        HTML pages
└── static/                           styles
```

Every status change is saved to a separate `status_history` table, so new
statistics (e.g. time spent at each stage) can be calculated
from existing data without changing how it is stored.

## Roadmap

- [x] Edit application details
- [x] Enter the application date manually
- [x] Search by company name
- [x] Unit tests (JUnit)
- [x] Conversion funnel and average response time
- [x] Monthly statistics
- [x] Interview records and upcoming events
- [x] Export to CSV
- [x] Web interface (Spring Boot)
  - [x] List of applications with search and filter
  - [x] Adding, editing and changing status
  - [x] Statistics, interviews, export and deleting
- [x] Your own tech stack and a "requirements" field for each application
- [x] Stack match score per vacancy, with a synonym dictionary (JS = JavaScript, Postgres = PostgreSQL)
- [x] Statistics on the most frequently missing skills
- [ ] Optional: AI-based match assessment using a language model
