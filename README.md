# IT Help Desk Ticketing System

### NEXUS APEX — Version 1.5.0

**Course:** Object-Oriented Programming (CS 2010)  
**Group:** Group 4  
**Department:** Space Science and Engineering

## Overview

The IT Help Desk Ticketing System is a Java-based desktop application designed to simplify the reporting, assignment, tracking and resolution of technical support requests.

The system provides dedicated workspaces for administrators, technicians and requesters, with role-based access control, automated ticket assignment, deadline tracking and database management.

The application operates offline using a local SQLite database without requiring an external database server.

## Download the Application

- [Windows Installer v1.5.0](https://github.com/Abriham-lemma-moges/It--Desktop-ticketing-system/releases/download/v1.5.0/ITHelpDesk-1.5.0.exe)
- [Portable Application v1.5.0](https://github.com/Abriham-lemma-moges/It--Desktop-ticketing-system/releases/download/v1.5.0/ITHelpDesk-1.5.0-portable.zip)
- [GitHub Release Page](https://github.com/Abriham-lemma-moges/It--Desktop-ticketing-system/releases/tag/v1.5.0)

The Windows x64 packages include Java, JavaFX and SQLite. No separate Java installation is required.

## Main Features

- Secure authentication and account registration
- Dedicated role-based dashboards
- User and role management
- Ticket creation, assignment and reassignment
- Automated technician assignment
- Ticket priority and status management
- Service Level Agreement (SLA) deadline tracking
- Overdue ticket identification
- Ticket search and filtering
- Interactive dashboard statistics and charts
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

## Object-Oriented Programming Concepts

The application demonstrates the four fundamental principles of object-oriented programming:

### Encapsulation
Protects object state and controls access to data through methods.

### Inheritance
Enables specialized user and ticket classes to inherit common properties and behavior from parent classes.

### Abstraction
Defines shared responsibilities through abstract classes and interfaces.

### Polymorphism
Allows different user and ticket subclasses to provide specialized implementations of common methods.

Additional Java concepts implemented include:

- Method overloading and overriding
- Abstract classes and interfaces
- Generics and collections
- Exception handling
- Enumerations
- Composition
- Multithreading
- JDBC database transactions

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

This architecture separates interface presentation, business logic and database operations to improve maintainability, testability and code organization.

## Installation

### Windows Installer

1. Download the Windows installer from the release page.
2. Run the downloaded executable.
3. Complete the installation.
4. Launch IT Help Desk Ticketing System.

The installer is unsigned. The portable edition is also available for evaluation.

### Portable Application

1. Download the portable ZIP archive.
2. Extract the entire archive.
3. Open the ITHelpDesk folder.
4. Run ITHelpDesk.exe.

## Getting Started

1. Create the administrator account during the first launch.
2. Register requester accounts.
3. Sign in as administrator.
4. Open Users & Roles to assign technician privileges.
5. Create, assign, track and resolve support tickets.

## Running from Source

### Requirements

- JDK 17
- Maven 3.9 or later

### Clone the Repository

```bash
git clone https://github.com/Abriham-lemma-moges/It--Desktop-ticketing-system.git
cd It--Desktop-ticketing-system
```

### Build and Test

```bash
mvn clean verify
```

### Launch the Application

```bash
mvn javafx:run
```

## Testing and Verification

The final development build reported 116 passing Maven tests.

Testing covers:

- Authentication and password validation
- Role-based access control
- Ticket creation and assignment
- Ticket priority validation
- Ticket lifecycle transitions
- Concurrent database updates
- SLA deadline calculations
- Notification visibility
- Database backup and recovery
- JavaFX interface functionality

The portable application passed startup verification. Complete clean-installation and upgrade verification of the v1.5.0 installer remains pending.

## Database and Security

The application uses SQLite for persistent local data storage.

On Windows, the database is located at:

```text
%LOCALAPPDATA%\ITHelpDeskData\helpdesk.db
```

Security and data management features include:

- Salted PBKDF2-HMAC-SHA256 password hashing
- Role-based authorization
- Input validation
- Prepared SQL statements
- Database transactions
- Administrator-controlled backup and recovery

The application operates offline. Different computers and Windows user profiles maintain independent databases without automatic synchronization.

## Development Team

### Group 4

- Abriham Lemma
- Kenenisa Temesgen
- Biftu Nuredin
- Ashenafi Belayneh
- Admasu Abebe

## Project Status

**Version:** 1.5.0  
**Release:** Academic Project Release  
**Platform:** Windows x64

Developed as part of the Object-Oriented Programming course,
Department of Space Science and Engineering.
