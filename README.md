
Ticket Manager Module 

Overview

This module implements the core ticket management logic, main JavaFX application entry point, and JUnit test suites for the IT Desktop Ticketing System. It enables users and IT staff to create, search, count, and display support tickets.

Key Features Implemented

• Ticket Search: Search and retrieve specific tickets from the system.
• Ticket Counting: Track and calculate total or filtered ticket counts.
• Ticket Display: Format and display ticket details in the application.
• Main JavaFX Application: Provides the primary JavaFX application entry point (src/ticketingsystem) to launch the desktop interface.


Testing

This feature includes automated JUnit tests to verify core functionality before merging into main:
• TicketTest.java – Validates ticket attributes and status updates.
• TicketManagerTest – Verifies ticket creation, search accuracy, counting, and display output.
• UserJUnitTest & WorkflowTest – Ensures proper user handling and workflow state changes.

Contributor

• Adimasu Fanta (adimasu-fanta140)

# IT Help Desk Ticketing System

CS 2010 · Group 4 · Space Science and Engineering

Java 17, JavaFX 21, FXML, CSS, Maven and SQLite JDBC. This application runs offline. No database server is required. JavaFX replaces Swing in the original proposal. Confirm this with the instructor.

## Run from source

Use a full JDK 17 and Maven 3.9+. Run these commands from the directory containing pom.xml. Initial dependency downloads need internet access. The second command requires a desktop.

    mvn -B clean verify
    mvn javafx:run

## First use

1. Have the trusted owner launch first. Create the administrator with a unique password of 8–128 characters. Store it securely. There is no built-in recovery password.
2. Register a requester for each student and prospective technician. Usernames allow 3–64 letters, digits, dots, underscores or hyphens.
3. Sign in as administrator. Open Users & Roles. Choose a technician candidate, select TECHNICIAN, check Active and save.
4. Use the same OS profile for all application roles. Each Windows user has a separate database. Computers do not synchronize.
5. Follow [the demonstration guide](docs/DEFENSE.md).

## Windows installer

The ZIP contains the source and packaging configuration. No EXE is included. After review, place the extracted contents at the repository root. Verify pom.xml, src, packaging and both .github/workflows files are present. Browser uploads may omit hidden directories. Create missing workflows using the web editor with their complete paths. Uploading an unopened ZIP does not run a workflow.

The Windows installer workflow triggers on pushes to feature/abriham-oop-file-storage. Manual Run workflow is available if the workflow also exists on the default branch. Select the correct branch. Open Actions → Windows installer → successful run → Artifacts → ITHelpDesk-Windows-x64. Extract and compare the SHA-256 checksum before running the installer. No release is published.

Alternatively use a Windows x64 build computer with a JDK 17 selected via JAVA_HOME, Maven, PowerShell and WiX 3.14 with candle.exe and light.exe on PATH.

    ./packaging/windows/build-installer.ps1

Output is dist/ITHelpDesk-<version>.exe. The Maven JAR version is independent of the installer version. The NEXUS APEX local release defaults to 1.4.0. For later local builds supply -InstallerVersion with a three-part version higher than every distributed build. Use the same Windows workflow file for releases to preserve its run counter. Actions starts at 1.4.1 and allocates 100 build numbers per run for retries, increasing the minor component every 600 runs. A retry of an older run stays below more recent runs. Distribute the latest run only.

Close all copies and back up the data directory before upgrading. Run the newer installer under the same Windows account. Keep the original per-user scope and upgrade UUID. Do not uninstall or delete the data folder first. A repeated installation of the same version can still return Windows error 1638.

The Windows workflow checks an MSI upgrade from a reconstructed 1.0.0 package using the current payload. It checks one registered installation, an unchanged database checksum and administrator login with ticket history. It runs only on a disposable hosted runner. This does not test the original historical EXE or interactive installer dialogs.

The installer is unsigned. The professor needs only the resulting installer. The NEXUS APEX Windows 1.4.0 installer and bundled application startup were verified locally. Clean installation and the complete installed-product upgrade still need a disposable Windows environment. See [verification](docs/VERIFICATION.md).

## Backup

Windows uses %LOCALAPPDATA%\ITHelpDeskData\helpdesk.db. Before upgrading, close ITHelpDesk and back up the original %LOCALAPPDATA%\ITHelpDesk folder outside the installation directory. The installer copies legacy helpdesk.db and verifies SHA-256 before removing the old application. Conflicting files, locks or SQLite sidecars block migration. Check %TEMP%\ITHelpDesk-migration.log on failure. Keep both copies and any sidecars for recovery. Never remove a journal or WAL manually. The fallback is ~/.ithelpdesk/helpdesk.db. Close all instances before copying the entire data directory including sidecar files. Keep backups secure. Restore only with the app closed and keep a copy of the previous folder. A CSV cannot restore a database. The file is unencrypted. Protect it with OS permissions and avoid shared drives. The JVM property helpdesk.data overrides the directory for tests.

The original database/ scripts are historical MySQL references. Do not run them for SQLite. The live schema is src/main/resources/ticketingsystem/database/001_initial.sql.

