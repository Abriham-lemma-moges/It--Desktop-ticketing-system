# IT Help Desk Ticketing System

### NEXUS APEX — Version 1.5.0

**Course:** Object-Oriented Programming (CS 2010)  
**Group:** Group 4  
**Department:** Space Science and Engineering

## Overview

The IT Help Desk Ticketing System is a Java-based desktop application designed to simplify the reporting, assignment, tracking and resolution of technical support requests.

The system provides dedicated workspaces for administrators, technicians and requesters, with role-based access control, automated ticket assignment, deadline tracking and database management.

The application operates offline using a local SQLite database.

## Download the Application

- [Windows Installer v1.5.0](https://github.com/Abriham-lemma-moges/It--Desktop-ticketing-system/releases/download/v1.5.0/ITHelpDesk-1.5.0.exe)
- [Portable Application v1.5.0](https://github.com/Abriham-lemma-moges/It--Desktop-ticketing-system/releases/download/v1.5.0/ITHelpDesk-1.5.0-portable.zip)
- [Release Page](https://github.com/Abriham-lemma-moges/It--Desktop-ticketing-system/releases/tag/v1.5.0)

The Windows packages include the required Java runtime, JavaFX and SQLite components. A separate Java installation is not required.

## Main Features

- Secure authentication and account registration
- Administrator, technician and requester dashboards
- Ticket creation, assignment and reassignment
- Automated technician assignment
- Ticket priority and status management
- Service Level Agreement (SLA) deadline tracking
- Overdue ticket identification
- Ticket search and filtering
- Dashboard statistics and charts
- Notifications and ticket activity history
- Category management
- CSV report export
- Database backup and recovery
- Responsive desktop interface

## User Roles

| Role | Responsibilities |
|---|---|
| Administrator | Manage accounts, assign tickets, monitor operations, generate reports and manage database backups |
| Technician | View assigned tickets, update progress, add comments and resolve technical issues |
| Requester | Submit tickets, monitor progress and close or reopen eligible tickets |

## Technologies Used

| Technology | Purpose |
|---|---|
| Java 17 | Core application programming |
| JavaFX 21 | Desktop graphical user interface |
| FXML | Interface structure |
| CSS | Interface styling |
| SQLite | Local database storage |
| JDBC | Java database connectivity |
| Maven | Dependency and build management |
| JUnit 5 | Automated testing |
| Git and GitHub | Version control and collaboration |
| WiX and JPackage | Windows application packaging |

## Object-Oriented Programming

The application demonstrates the four fundamental principles of OOP:

- **Encapsulation:** Protects object state and controls access through methods.
- **Inheritance:** Supports specialized user and ticket classes.
- **Abstraction:** Defines shared responsibilities through abstract classes and interfaces.
- **Polymorphism:** Enables different implementations of user permissions and ticket behavior.

Additional Java concepts include:

- Method overloading and overriding
- Generics and collections
- Exception handling
- Enumerations
- Interfaces and abstract classes
- Composition
- Multithreading
- JDBC transactions

## System Architecture

The application follows a layered, MVC-inspired architecture.

```text
JavaFX User Interface
          |
     Controllers
          |
       Services
          |
     Repositories
          |
       SQLite
```

This separation improves maintainability, testability and organization of the source code.

## Installation

### Windows Installer

1. Download the Windows installer from the release page.
2. Run the downloaded executable.
3. Complete the installation.
4. Launch IT Help Desk Ticketing System.

The installer is unsigned. The portable edition is also available for evaluation.

### Portable Edition

1. Download the portable ZIP archive.
2. Extract the entire archive.
3. Open the ITHelpDesk folder.
4. Run ITHelpDesk.exe.

## Getting Started

1. Create the administrator account during first launch.
2. Register requester accounts.
3. Sign in as administrator.
4. Open Users & Roles to designate technicians.
5. Create, assign and manage support tickets.

Passwords must contain between 8 and 128 characters.

## Running from Source

Requirements:

- JDK 17
- Maven 3.9 or later

Clone the repository:

```bash
git clone https://github.com/Abriham-lemma-moges/It--Desktop-ticketing-system.git
cd It--Desktop-ticketing-system
```

Build and test:

```bash
mvn clean verify
```

Launch the application:

```bash
mvn javafx:run
```

## Testing and Verification

The final development build reported 116 passing Maven tests.

Testing covers:

- Authentication and password validation
- Role-based access control
- Ticket creation and assignment
- Ticket lifecycle transitions
- Concurrent database updates
- SLA deadline calculations
- Database backup and recovery
- JavaFX interface behavior

The portable application passed startup verification. Full clean-installation and upgrade verification of the v1.5.0 installer remains pending.

## Database and Security

Windows application data is stored at:

```text
%LOCALAPPDATA%\ITHelpDeskData\helpdesk.db
```

Passwords are protected using salted PBKDF2-HMAC-SHA256 hashing.

Administrators can create and restore compatible SQLite backups from Settings.

The system operates offline. Different computers and Windows user profiles maintain separate databases and do not automatically synchronize.

Close the application and back up existing data before upgrading.

## Project Documentation

- [Project Defense Guide](docs/DEFENSE.md)
- [Release Notes](docs/RELEASE-1.5.0.md)
- [Verification](docs/VERIFICATION.md)

## Development Team

**Group 4**

- Abriham Lemma
- Kenenisa Temesgen
- Biftu Nuredin
- Ashenafi Belayneh
- Admasu Abebe

## Project Status

Version 1.5.0 — Academic project release.

Developed as part of the Object-Oriented Programming course,
Department of Space Science and Engineering.
