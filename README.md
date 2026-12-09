# IT Help Desk Ticketing System

JavaFX desktop application for registering support requests, managing technician work, and reviewing service-desk activity. Maven compiles to Java 17. The application uses JDBC and MySQL.

## Roles

| Role | Access |
| --- | --- |
| User | Register, edit profile, create tickets, view and comment on own tickets, edit own open tickets |
| Technician | View assigned tickets, add comments, start work, and resolve tickets with a resolution note |
| Administrator | See all tickets, assign active technicians, edit tickets, close and reopen tickets, manage requester and technician access, and export the ticket report |

Public registration always creates a User. Administrator accounts are provisioned by the database operator. Status changes, comments, resolution notes, edits, and assignment changes appear in the ticket activity history.

## Windows 11 and VS Code

1. Install a JDK 17 or newer, Apache Maven, MySQL Community Server with its command-line client, and VS Code. Add Java, Maven, and the MySQL client to PATH as needed. Maven targets Java 17.
2. Install Microsoft's [Extension Pack for Java](https://marketplace.visualstudio.com/items/?itemName=vscjava.vscode-java-pack).
3. Open the folder that contains this project's `pom.xml` in VS Code. Open a PowerShell terminal with **Terminal → New Terminal** and check the tools:

   ```powershell
   java -version
   mvn -version
   mysql --version
   ```

4. Complete the MySQL setup below. Set `DB_USER` and `DB_PASSWORD` and run Maven in that same integrated terminal. A separate terminal or an IDE launch can have a different environment. Keep credentials out of source control and shared VS Code settings.

## MySQL setup

Run these commands yourself from the repository root if you are the local database administrator. The JavaFX application never creates schemas or MySQL users. For any existing installation, back up and compare the schema before applying scripts.

```powershell
mysql -u root -p
```

At the MySQL prompt, run the scripts in order. Run CREATE USER only when provisioning the account for the first time. An existing app account can keep its password and receive the listed grants.

```sql
SOURCE database/001_schema.sql;
SOURCE database/002_event_views.sql;
SOURCE database/003_categories.sql;

CREATE USER 'ticketing_app'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT ON ticketing_system.users TO 'ticketing_app'@'localhost';
GRANT UPDATE (full_name, email, role, active) ON ticketing_system.users TO 'ticketing_app'@'localhost';
GRANT SELECT, INSERT ON ticketing_system.tickets TO 'ticketing_app'@'localhost';
GRANT UPDATE (assignee_id, title, description, category, priority, status, updated_at, resolved_at, version)
  ON ticketing_system.tickets TO 'ticketing_app'@'localhost';
GRANT SELECT, INSERT ON ticketing_system.ticket_events TO 'ticketing_app'@'localhost';
GRANT SELECT, INSERT ON ticketing_system.categories TO 'ticketing_app'@'localhost';
GRANT UPDATE (active) ON ticketing_system.categories TO 'ticketing_app'@'localhost';
SHOW GRANTS FOR 'ticketing_app'@'localhost';
EXIT;
```

Store the generated password securely. In PowerShell, set the runtime credentials for the current process and launch from the same terminal:

```powershell
$env:DB_USER = 'ticketing_app'
$credential = Get-Credential -UserName $env:DB_USER -Message 'Enter the generated ticketing_app password'
$env:DB_PASSWORD = $credential.GetNetworkCredential().Password
mvn javafx:run
```

For a database connection check, run this in the same terminal before starting Maven:

```powershell
mysql --host=localhost --user=ticketing_app --password --database=ticketing_system --execute="SHOW TABLES; SHOW GRANTS FOR CURRENT_USER();"
```

Expect the `users`, `tickets`, `ticket_events`, and `categories` tables. Check the reporting views with the migration account. The password prompt accepts the MySQL application account password. JavaFX registration uses that account to connect and creates a separate requester identity with the password entered in the app. If launching from an IDE, launch it from the configured terminal or supply the same variables in its local run configuration.

Register an account with username `desk_admin` and then, as the database operator, promote that specific account:

```powershell
mysql -u root -p
```

```sql
UPDATE ticketing_system.users
SET role = 'ADMIN'
WHERE username = 'desk_admin' AND role = 'USER';
SELECT username, role, active FROM ticketing_system.users WHERE username = 'desk_admin';
EXIT;
```

Sign in again to use administrator controls. To create a technician, register a separate account and use **Accounts** to grant Technician access. Close the application and remove the password variable when finished.

```powershell
Remove-Item Env:DB_PASSWORD
```

The default database endpoint is localhost and the JDBC session uses UTC. For a trusted remote setup, set `DB_URL` to a JDBC endpoint with certificate identity verification, UTC session settings, and explicit timeouts. Keep the database password in `DB_PASSWORD`. This direct JDBC desktop deployment assumes trusted workstations and operators. For untrusted client machines, move authorization and database credentials behind a server API before deployment.

The numbered SQL scripts form the schema baseline and reporting views. Apply them in order with a migration account. The runtime user has no schema administration, grants, or delete privileges. JavaFX never receives stored password hashes in its user views.

Existing installations can apply only `database/003_categories.sql` and its two grants after confirming that the baseline schema exists. This adds the category catalog and imports category names already used by tickets. Enable or deactivate categories from **Categories** as administrator. Until the catalog is populated, ticket forms accept a category name.

Dashboard SLA uses elapsed hours from creation to resolution, or to the current time for unresolved tickets. Resolution targets are 4, 24, 48, and 72 hours for Critical, High, Medium, and Low. Unresolved tickets at 80% of their target are at risk. The notifications panel uses visible ticket activity and marks entries read for the current sign-in session.

## Build and verification

```powershell
mvn clean test
mvn clean package
mvn javafx:run
```

On a Windows desktop with an interactive display, set `$env:TICKETING_GUI_CHECK = 'true'` before running Maven to enable the JavaFX smoke test, then use `Remove-Item Env:TICKETING_GUI_CHECK` to restore the default behavior. The smoke test launches the themed window and switches between sign-in and registration at two window sizes.

The JavaFX Maven goal supplies the application dependencies. The Maven package is a JAR and does not bundle a Java or JavaFX runtime. To run the optional read-only MySQL schema check after setup:

```powershell
$env:TICKETING_MYSQL_CHECK = 'true'
mvn test
Remove-Item Env:TICKETING_MYSQL_CHECK
```

For an end-to-end smoke test, register a requester and create a ticket, assign it to a technician as administrator, resolve it with a note as technician, then close and reopen it as administrator. Restart the app and verify that the ticket, history, and role-scoped dashboards still agree. Search for the ticket using its ID and title, test status and priority filters, and compare the administrator CSV export with the queue for the selected creation month. Dashboard resolution time measures creation to the latest resolution for currently resolved or closed tickets.

## Team collaboration and version control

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

## Project Team Members

The IT Help Desk Ticketing System is developed collaboratively by the following five team members:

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

## Repository Information

**Project Name:** IT Help Desk Ticketing System

**Primary Language:** Java

**Java Version:** 17

**Build Tool:** Maven

**Database:** MySQL

**Version Control:** Git and GitHub

**Development Environments:** Eclipse IDE and Visual Studio Code

**GitHub Repository:** https://github.com/Abriham-lemma-moges/It--Desktop-ticketing-system

**Project Status:** In Development
