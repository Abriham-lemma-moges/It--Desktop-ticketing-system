# Verification record

Linux, OpenJDK 17.0.19 and Maven 3.9.9. The final clean verify run passed 18 tests with zero failures, errors or skips.

| Test class | Count | Checks |
|---|---:|---|
| WorkflowTest | 5 | Passwords, validation, assignment requirement, ownership and SLA boundaries |
| DomainTest | 3 | Subclass scoring, role permissions and resolution averages |
| DatabaseConnectionTest | 3 | Repeated initialization, foreign keys and unusable data directory |
| MySqlSchemaTest | 1 | Regression check for absence of MySQL and correct SQLite filename |
| OfflineWorkflowTest | 5 | Bootstrap, login, role changes, isolation, lifecycle, restarted services, assignment, sorting, categories, reports, CSV and rollback |
| JavaFxSmokeTest | 1 | Headless first administrator, two window sizes, registration navigation, login, KPIs, admin screens and logout |

Run mvn -B clean verify and inspect target/surefire-reports. Monocle is test-only. The JavaFX classpath launch emits an unnamed-module warning. The restricted test environment reported cache-write warnings. The suite passed. A separate Linux jpackage image launched twice on a virtual display at 1180 × 760. SQLite integrity checks returned ok each time. This smoke check did not exercise populated accounts across OS restarts.

## Pending Windows acceptance

1. Run the workflow and inspect Maven and application image results. Compare the checksum using Get-FileHash.
2. Use a clean Windows x64 VM without Java, MySQL, Maven or an IDE. Install as a standard user. Test shortcuts and offline startup.
3. Follow the defense demonstration with disposable accounts. Check role restrictions, assignment, reports, CSV file chooser and history.
4. Close normally, reboot and verify saved accounts, IDs, assignments and timestamps. Edit from two instances to test stale changes.
5. Inspect dialogs and layouts at 760 × 540 and 1180 × 760 and at 125% and 150% scaling.
6. Back up the data. Verify upgrades, uninstallation, reinstallation and restore using disposable data.

Remote workflows, Windows native installation, exhaustive visual comparisons, multi-process stress and real MySQL transfer remain unverified.
