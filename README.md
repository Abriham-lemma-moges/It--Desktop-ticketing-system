# IT Desktop Ticketing System

A Java-based desktop application designed to help organizations manage IT support requests, track technical issues, assign tickets to technicians, and monitor support activities.

**Project Status:** In Development

---

## 1. Project Overview

The IT Desktop Ticketing System aims to provide a centralized platform for managing IT support services. Users will be able to submit support tickets, while administrators and technicians will be able to manage, assign, update, and resolve those tickets.

The application is being developed using Java, JavaFX, MySQL, and JDBC, following a modular and maintainable software architecture.

## 2. Project Objectives

- Simplify IT support request management.
- Allow users to create and track support tickets.
- Enable administrators to manage users and departments.
- Allow technicians to receive and resolve assigned tickets.
- Maintain ticket histories and status updates.
- Provide reporting and monitoring capabilities.
- Store application data in a relational database.

## 3. Technologies and Development Tools

| Technology / Tool | Purpose |
|---|---|
| Java 17 | Core programming language |
| JavaFX | Desktop graphical user interface |
| FXML | Interface layout design |
| MySQL | Relational database |
| JDBC | Database connectivity |
| Maven | Project and dependency management |
| JUnit 5 | Unit testing |
| Eclipse IDE | Java development environment |
| Visual Studio Code | Java development environment |
| Git | Version control |
| GitHub | Source code hosting and team collaboration |

**Development Environment:** Team members can use either Eclipse IDE or Visual Studio Code. Both environments work with the same Maven project and GitHub repository.

## 4. Project Architecture

The project follows a modular, package-based Maven architecture.

```text
IT-Desktop-Ticketing-System/
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── ticketingsystem/
│   │   │       ├── Main.java
│   │   │       ├── controller/
│   │   │       ├── database/
│   │   │       ├── enums/
│   │   │       ├── exception/
│   │   │       ├── manager/
│   │   │       ├── model/
│   │   │       ├── reporting/
│   │   │       ├── repository/
│   │   │       ├── security/
│   │   │       ├── service/
│   │   │       ├── util/
│   │   │       └── validation/
│   │   │
│   │   └── resources/
│   │       └── ticketingsystem/
│   │           ├── config/
│   │           ├── css/
│   │           ├── images/
│   │           └── views/
│   │
│   └── test/
│       └── java/
│           └── ticketingsystem/
│
├── database/
├── docs/
├── pom.xml
├── .gitignore
└── README.md
```

### Package Responsibilities

| Package | Responsibility |
|---|---|
| controller | Handles user interface interactions |
| database | Database connections and initialization |
| enums | Application-wide constant values |
| exception | Custom exception handling |
| manager | Coordinates application operations |
| model | Represents application data |
| reporting | Generates reports |
| repository | Database data-access operations |
| security | Authentication and authorization |
| service | Business logic |
| util | Reusable utility functions |
| validation | Input and data validation |

## 5. Current Development Progress

The following foundational work has been completed or started:

- Created the GitHub repository.
- Cloned the repository into the Eclipse development environment.
- Configured the project using Maven.
- Established the standard Maven directory structure.
- Created the main application packages.
- Created resource directories for configuration, CSS, images, and FXML views.
- Added JavaFX, MySQL Connector/J, and JUnit 5 dependencies to Maven.
- Created the initial Java application classes.
- Organized the `Main`, `DatabaseConnection`, `TicketManager`, `Ticket`, and `User` classes into their appropriate packages.
- Started improving the `User` and `Ticket` models with constructors, fields, validation, and methods.
- Configured Git identity for future commits.

**Note:** The complete graphical interface, database implementation, authentication workflow, and other application features are still under development.

## 6. Planned System Features

### User Management
- User registration and login.
- User profiles and account management.
- Role-based access control.
- Administrator user management.

### Ticket Management
- Create and submit support tickets.
- Set ticket priority and status.
- Assign tickets to technicians.
- Update and track ticket progress.
- Maintain ticket history and comments.

### Database Management
- MySQL database integration.
- JDBC-based data access.
- Database initialization.
- Data persistence and validation.

### Reporting
- Ticket statistics.
- Technician performance reports.
- Monthly ticket reports.
- Report export functionality.

### User Interface
- Login and registration screens.
- Administrator dashboard.
- Technician dashboard.
- Customer dashboard.
- Ticket management screens.

## 7. Development Environment Setup

### Requirements

- JDK 17.
- Apache Maven.
- Eclipse IDE or Visual Studio Code.
- Git.
- MySQL Server (for database functionality).

### Clone the Repository

```bash
git clone https://github.com/Abriham-lemma-moges/It--Desktop-ticketing-system.git
```

### Open the Project

**Eclipse IDE:**
1. Open Eclipse.
2. Select File → Import.
3. Choose Existing Maven Projects.
4. Select the cloned project folder.
5. Finish the import.

**Visual Studio Code:**
1. Install the Extension Pack for Java.
2. Open VS Code.
3. Select File → Open Folder.
4. Choose the cloned project folder.
5. Allow the Java and Maven extensions to import the project.

### Build the Project

From the project directory, run:

```bash
mvn clean compile
```

### Run the Application

After the JavaFX application entry point and interface are ready:

```bash
mvn javafx:run
```

## 8. Database

The planned database management system is MySQL.

The database will store:

- User accounts and roles.
- Support tickets.
- Departments and categories.
- Ticket comments and history.
- Notifications.
- Other application records.

The database schema and JDBC integration are part of ongoing development.

## 9. Team Collaboration and Version Control

The project uses Git and GitHub for version control and team collaboration.

Team members can use either Eclipse IDE or Visual Studio Code. All members work with the same repository while maintaining their own development branches.

### Collaboration Guidelines

- Each member works on assigned components.
- Each member uses their own GitHub account.
- Each member creates a separate feature branch.
- Members commit and push their own contributions.
- Changes are reviewed through GitHub Pull Requests.
- Approved changes are integrated into the main branch.
- Members communicate before modifying shared classes.

### Suggested Branch Names

| Team Member | Branch |
|---|---|
| Abriham | main |
| Kenenisa | feature-kenenisa |
| Biftu | feature-biftu |
| Admasu | feature-admasu |
| Ashenafi | feature-ashenafi |

### Basic Git Workflow

```bash
git checkout main
git pull origin main
git checkout -b feature-your-name
```

After completing assigned work:

```bash
git add .
git commit -m "Describe your changes"
git push -u origin feature-your-name
```

Then create a Pull Request on GitHub to merge the changes into `main`.

## 10. Future Improvements

- Complete the JavaFX graphical interface.
- Implement secure authentication and authorization.
- Complete MySQL database integration.
- Implement ticket assignment and workflow management.
- Add automated testing.
- Implement reporting and notification features.
- Improve application security and exception handling.

---
## 11. Project Team Members

The IT Desktop Ticketing System is developed collaboratively by the following five team members:

| No. | Full Name | Position / Responsibilities |
|---|---|---|
| 1 | **Abriham Lemma Moges** | Team Leader and Project Coordinator – Project architecture, GitHub repository management, JavaFX main application, Maven setup, integration, and overall development. |
| 2 | **Kenenisa Temesgen** | User Management – User accounts, validation, roles, authentication, registration, and profile management. |
| 3 | **Biftu Nuredin Aman** | Ticket Model and Management – Ticket creation, descriptions, priority, status validation, and ticket updates. |
| 4 | **Admasu Abebe Fanta** | Ticket Management Operations – Ticket assignment, searching, filtering, status tracking, statistics, and reporting. |
| 5 | **Ashenafi Belayneh Gurmessa** | Database Management – MySQL connectivity, JDBC operations, SQL scripts, database testing, and connection management. |

### Collaboration

All team members contribute to the design, development, testing, and improvement of the system. The team uses Git and GitHub for version control and collaboration, with members working through Eclipse IDE or Visual Studio Code.

Each member is responsible for their assigned tasks and for contributing code through their own GitHub account.

## 12. Repository Information

**Project Name:** IT Desktop Ticketing System

**Primary Language:** Java

**Java Version:** 17

**Build Tool:** Maven

**Database:** MySQL

**Version Control:** Git and GitHub

**Development Environments:** Eclipse IDE and Visual Studio Code

**GitHub Repository:** https://github.com/Abriham-lemma-moges/It--Desktop-ticketing-system

**Project Status:** In Development
