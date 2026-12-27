# IT Help Desk Ticketing System 1.5.0

## Windows x64

Close all copies of the application. Before upgrading, use Settings to create an administrator backup and store it securely outside the installation folder. Keep the previous data directory and SQLite sidecars together.

Run ITHelpDesk-1.5.0.exe under the original Windows account. For the portable edition, extract ITHelpDesk-1.5.0-portable.zip into a new folder and open ITHelpDesk/ITHelpDesk.exe. Both editions include the Java runtime, JavaFX and SQLite. They share the same per-user data. Avoid simultaneous use.

On first launch, create the administrator account. Existing installations should show the sign-in screen. Check the account and ticket list before continuing. If migration fails, keep both database copies and inspect %TEMP%\ITHelpDesk-migration.log.

## Changes

- Centered authentication cards and a scalable geometric background, with the official title above the form.
- Consistent role dashboards, keyboard ticket opening, responsive tables and the NEXUS APEX application icon.
- Deadline summaries, overdue filtering for administrators and technicians, and regression checks for concurrent edits, access control and ticket history.
- Administrator-only filtered CSV export and verified SQLite backup and recovery with a safety copy.

## Verification

Run mvn clean test with Java 17. The Windows installer workflow verifies startup and tests upgrade and removal using disposable hosted runners. Download the ITHelpDesk-Windows-x64 artifact from the completed workflow. Compare each file with its .sha256 checksum before distribution.
