# IT Help Desk Ticketing System

**Presentation and defense guide · CS 2010 · Group 4**  
Space Science and Engineering · Dr. Jemal Bedaso

## 1. Explain the problem in 30 seconds

A student reports a failed lab computer. The system gives that request a unique ID. An administrator assigns a technician, the technician records the repair, and the student confirms it or reopens the request. Every step is traceable. The desktop app keeps records in a local SQLite file and works offline. All roles in this demonstration share one operating system profile. Independent machines do not synchronize.

## 2. Trace one action through the layers

Use the example of assigning ticket HD-12 to technician 7.

1. In the existing JavaFX ticket detail screen, the administrator presses **Assign technician**. The controller obtains eligible choices and passes a selected snapshot and the technician ID to the service.
2. TicketService.assign delegates to assignTo. The private change method obtains the signed-in account, starts a transaction, checks the account again and reads the current ticket using its ID. The stored version must match the version displayed on screen.
3. User.from returns an Admin object. Ticket.from selects the subclass using the category type. Ticket.validateAssignment checks permissions, state and whether the technician is already assigned. TicketRepository.eligible verifies that technician 7 is active.
4. TicketRepository.state writes the new assignee and status together, increments the version and appends an ASSIGNED event. When the status changes it also writes a STATUS event. The previous assignment survives in history.
5. TicketService.transact commits the group of changes. If a history insert fails, rollback cancels the ticket update. The JavaFX success handler reloads the detail view from persisted records.
6. On the technician's next queue load, the repository limits rows by assignee ID. Another technician sees no copy of HD-12. That restriction also applies to individual reads and updates in the service.

The separation makes a useful test possible. OfflineWorkflowTest deliberately forces an event insert to fail and verifies that the earlier ticket change disappears too.

## 3. Read the class map

Production Java files are under src/main/java/ticketingsystem/. Resources are under src/main/resources/ticketingsystem/. Start with these classes in order.

### Startup and presentation

| Class or resource | Responsibility and methods to point out |
|---|---|
| Launcher | Plain Java main method for classpath packaging. Delegates to Main so the bundled launcher can start JavaFX. |
| Main | JavaFX Application. start loads workspace.fxml, installs obsidian.css and sets the window size. stop shuts down the worker. |
| fxml/workspace.fxml | Defines the root BorderPane, its fx:id and controller. The controller constructs most controls in Java. |
| controller/WorkspaceController | initialize starts local setup. login handles administrator setup, registration and sign-in. shell builds the sidebar. queue uses FilteredList and SortedList. showEditor captures input. detail displays history and permitted actions. accounts and categories manage access and type choices. export handles the file picker. |
| WorkspaceController.work | Runs a JavaFX Task on a single background executor. The UI is disabled while work runs. Success and failure handlers run on the JavaFX thread. Exceptions become messages and database logs contain diagnostic codes. |
| controller/DashboardView | render builds the cards, chart panels and analytics. trends counts tickets by local date. priorities and sla use enum totals. addActivities opens tickets by ID. diamond draws the brand mark. |
| css/obsidian.css and art/it-operations-banner.png | Preserve the dark theme, gold accents, diamond and banner. Assigned badges share the existing blue style. |

### Accounts and security

| Class | Responsibility |
|---|---|
| model/Account | Immutable record with long ID, username, name, email, Role and active flag. Password hashes stay out of this presentation object. |
| model/Role | Persisted ADMIN, TECHNICIAN and USER values. USER maps to Customer. |
| model/User | Abstract sealed base with private final account, id, allows, getPermissions and canRead. Its from factory constructs an authorized active role object. |
| model/Customer | Reads owned requests. Supports creation, closing and reopening. The service also permits comments and edits on owned open requests. |
| model/Technician | Reads assigned tickets and has the WORK permission. Visibility follows the current assignee. |
| model/Admin | Reads all tickets. Has management, creation, support and lifecycle permissions. |
| User at package root | Deprecated forwarding entry point. The active inheritance hierarchy lives in model/User. Use that class in the presentation. |
| security/PasswordHasher | hash generates a random 16-byte salt and derives a 256-bit PBKDF2-HMAC-SHA256 key with 600,000 iterations. verify decodes salt and hash, derives a candidate and compares using MessageDigest.isEqual. The stored Base64 fields encode the salt and derived key. |
| service/AuthService | bootstrap and register validate inputs and hash passwords. login verifies the username, password and active flag and delays retries after a failure. requireAccount checks a 30-minute idle timeout and reloads access. logout clears the session. updateProfile validates name and normalized email. accounts and setAccess require administrator access. |

First-run setup is a trust decision. Only the person controlling the new Windows profile should run it first. A single conditional INSERT grants ADMIN only while the users table is empty. Public registration subsequently inserts USER. A second bootstrap fails even if the form was already open. Existing administrator records cannot be changed from the role editor. Anyone with unrestricted database file access is outside the application's security boundary.

### Ticket model and OOP

| Class | Responsibility |
|---|---|
| model/SupportTicket | Immutable snapshot of a joined database row. Contains long IDs, nullable Long assignee, labels, content, category, priority, status, UTC Instants, version and TicketType. The nested enums constrain priorities and statuses. |
| model/TicketType | HARDWARE, SOFTWARE and NETWORK determine which subclass the factory constructs. Administrators can add a category such as Printers under HARDWARE. |
| model/Assignable | Contract for canAssign and validateAssignment. It separates assignment rules from the SQL that saves a change. |
| model/Ticket | Abstract sealed class implementing Assignable. Encapsulates a snapshot. from constructs the appropriate subtype. permits evaluates the role and current state. calculatePriorityScore is abstract. |
| model/HardwareTicket | Adds a tie-breaking point for device impact indicators such as no power or unusable. |
| model/SoftwareTicket | Recognizes crash, cannot launch and data loss. |
| model/NetworkTicket | Recognizes outage, entire lab and campus-wide. |
| manager/TicketManager | queue builds an ArrayList of Ticket references. It orders outstanding requests before resolved ones, then uses descending score, oldest creation time and smallest ID. It discards this list after producing the sorted snapshots. |
| model/TicketActivity | Compact feed record containing event ID, ticket ID and title, actor, kind and timestamp. Full comment and resolution text are available in ticket history. |

**Demonstrate polymorphism.** A HIGH priority request starts at 30 points. A NetworkTicket describing an outage scores 31. A SoftwareTicket with the same text scores 30. Both are below CRITICAL at 40 or 41. TicketManager invokes the same method through a Ticket reference. Java chooses the implementation at runtime. The keyword lists are simple English heuristics and do not alter the saved priority. Users can still sort the displayed table.

**Explain encapsulation.** The private final snapshot and immutable records prevent a controller from setting its own status, owner or assignment. Changes pass through business checks and the repository. The service reloads the real row before a change, so a caller cannot supply a fabricated requester ID to gain access.

**Explain abstraction and inheritance.** Each subclass inherits common fields and behavior. User requires a permissions set and a visibility rule. Ticket requires a score. Sealed classes enumerate the supported subtypes. Interfaces express operations independently of a specific implementation. A record cannot extend this abstract base, so each domain object wraps a record.

### Business services and exceptions

| Class | Important behavior |
|---|---|
| service/TicketService | create validates text, priority and active category, then inserts a ticket and CREATED event. edit checks ownership and state. comment rejects closed requests and updates the version. history checks visibility before returning events. assign, autoAssign and transition handle the lifecycle. dashboard uses scoped data. auditLog and exportCsv enforce admin access. |
| service/Reportable | Contract for summarize over a list of visible tickets and eligible accounts. TicketService holds the interface reference. |
| service/ReportService | Produces status and category totals, urgent count, mean resolution hours and workload. It initializes active technicians to zero to include idle team members. |
| model/DashboardSummary | Immutable reporting result. A null mean tells the view there is no recorded resolution. |
| service/SlaPolicy | target returns elapsed-time limits. classify returns WITHIN, AT_RISK or BREACHED using creation time and either resolution time or now. |
| exception/InvalidTicketStateException | Signals an invalid lifecycle action, repeated assignment or comment on a closed ticket. |
| exception/UserNotFoundException | Signals a missing account or an unavailable assignment target. |
| exception/UnauthorizedActionException | Signals a failed authorization or session check. Extends SecurityException so existing JavaFX error handling can respond. |

The other two application exceptions extend IllegalArgumentException. The controller can display their safe messages. Login uses a generic failure message so it does not disclose whether the username exists.

## 4. Defend the lifecycle

| Starting state | Authorized operation | Result |
|---|---|---|
| OPEN | Administrator assigns | ASSIGNED |
| ASSIGNED | Current technician or administrator starts work | IN_PROGRESS |
| ASSIGNED or IN_PROGRESS | Administrator selects a different active technician | ASSIGNED |
| IN_PROGRESS | Current technician or administrator supplies a resolution note | RESOLVED |
| RESOLVED | Requester or administrator confirms closure | CLOSED |
| RESOLVED or CLOSED | Requester or administrator gives a reopening reason | ASSIGNED if the technician is still eligible, otherwise OPEN |

The OPEN command from a completed state means reopen. It rechecks eligibility inside the write transaction. Reopening clears current resolution and closure times, preserves earlier notes and records the reason. Reassignment during work requires the new technician to start again. The application rejects deactivation or demotion of a technician with outstanding work. Reassign those tickets first.

Manual assignment uses an eligible technician chosen by the administrator. Automatic assignment counts ASSIGNED and IN_PROGRESS records per active technician, including zero via LEFT JOIN. The smallest user ID breaks ties. During reassignment the current technician is excluded. There is no calendar or shift model.

## 5. Explain SQLite and JDBC

| Component | What to show |
|---|---|
| database/DatabaseConnection | file selects the per-user data folder. getConnection creates missing directories, enables foreign keys, sets a 5-second busy timeout and selects SQLite IMMEDIATE transaction mode. |
| database/DatabaseInitializer | initialize reads PRAGMA user_version inside a transaction. Version zero runs database/001_initial.sql from resources and marks version 1. A newer version is rejected. Empty users triggers the setup form. Existing records are retained on normal restart. |
| database/DatabaseFailure | Maps SQLite error families to safe messages for locking, file access, integrity and other errors. |
| repository/UserRepository | findCredential returns a Credential only for authentication. register conditionally inserts the first admin or ordinary requester. list and updateProfile provide account data. setAccess prevents stranding active work. verifyActor checks the session role inside ticket write transactions. |
| repository/CategoryRepository | list returns Category records. save uses SQLite ON CONFLICT to update activation while preserving a category's type. requireActiveCategory checks the exact active choice. |
| repository/TicketRepository | list and scope restrict joined ticket rows by role. locked reads a row inside the existing transaction. create uses INSERT RETURNING id. eligible and leastBusy select technicians. state writes changes. event and recordChange append history. history orders by event ID. activity returns the latest 100 notifications and allActivity supplies the complete ticket event feed for administrators. |

The four tables are users, categories, tickets and ticket_events. A ticket references its requester, optional assignee and category. An event references the ticket, actor and optional previous and next technicians. The ticket_assignments, ticket_comments and ticket_status_history views filter events. The resolution text is preserved as a RESOLUTION event. The associated STATUS record stores old and new states.

The schema uses INTEGER PRIMARY KEY with Java long IDs, TEXT with CHECK for enums and UTC epoch milliseconds converted to Instant. An OPEN ticket has no assignee. The other states require an assignee. Only resolved or closed tickets have a current resolution timestamp. JDBC prepared statements bind externally supplied values. Try-with-resources closes connections, statements and result sets.

**Concurrency example.** Two windows show version 4. The first comment advances the version to 5. The second change starts an immediate transaction, reads version 5 and fails the comparison against 4. Refresh before retrying. The name locked refers to the surrounding transaction. SQLite serializes writers at database level. It does not use MySQL row locking. Short transactions keep contention manageable.

## 6. Explain collections and reporting

- ArrayList stores temporary typed rows, events and sorted Ticket objects. A list preserves order and permits the queue comparator to organize items.
- HashMap maps LocalDate to a count for the trend chart. Each visible ticket contributes one increment. Missing dates display zero. The map is created for that chart calculation and discarded.
- EnumMap counts fixed status, priority and SLA values. TreeMap displays category and technician names in sorted order. LinkedHashMap keeps selection labels connected to account records in display order.
- SQLite is authoritative. A successful action reloads the relevant records. An existing screen in another application instance may need a refresh. No permanent Java map must be synchronized across processes.

Mean resolution time is the sum of creation-to-current-resolution durations divided by the number with a recorded resolution. Two and five hours yield 3.5 hours even if a third request remains open. Closing preserves the resolution time. Reopening excludes that ticket until it is resolved again. The interval still begins at original creation. Workload counts active assignments only. Status and category totals include all visible tickets. Admin CSV export optionally filters by local creation month, quotes text, doubles embedded quotes and prefixes formula-like text.

SLA targets are 4 hours for critical, 24 for high, 48 for medium and 72 for low. Unresolved tickets enter the risk band at 80 percent. A breach starts strictly after the target. The queue marks overdue active requests when rendered. The dashboard can also count late completed requests. This policy measures calendar hours and uses no business-day calendar.

## 7. Five-minute demonstration

1. Before presenting, create one administrator, two ordinary requesters and two technician candidates. Promote the candidates in Users & Roles. Use disposable demonstration data.
2. As requester A, create a HIGH Network request titled Lab outage. Add a comment. Write down the HD number. Sign in as requester B and search for the number to demonstrate isolation.
3. As administrator, find the request and choose least busy assignment. Open Analytics and explain why one technician has one active request and the other has zero. Reassign it and show both events.
4. As the selected technician, open Assigned Tickets, start work and resolve with a meaningful note. Show the customer-visible history.
5. As requester A, close the request and then reopen with a reason. Show that the resolution note survives. Explain why it returns to Assigned.
6. As administrator, export CSV. Exit the application, relaunch under the same OS account and find the same ID. End with the automated rollback test and explain why history and current state must agree.

## 8. Scope and trade-offs

The application is a standalone demonstration. It needs a shared service for real-time access across computers. Each OS profile controls its own unencrypted database. The administrator must control first launch. Backup, password recovery and Windows code signing require operational planning. The audit view covers ticket events, not every account login. The JavaFX choice still needs confirmation if Swing remains mandatory. The Windows workflow and installation checklist are in README.md and docs/VERIFICATION.md.

## Optional transfer from MySQL

No personal records or complete MySQL export were provided. The historical scripts define the earlier schema. This project initializes a fresh database. No automatic transfer runs.

If authorized records arrive, work on copies. Export all four tables, create a staging SQLite file and map categories to types. Import users with IDs and compatible hashes, then categories, tickets and events. Convert timestamps to UTC milliseconds. Map assigned OPEN records to ASSIGNED. Resolve incompatible unassigned completed tickets, missing close times and identity collisions with the data owner before import. Preserve original history text and leave unknown history fields null. Compare counts, run foreign_key_check and integrity_check, sample histories and test logins before replacing a backed-up local database. This procedure requires separate implementation and verification against the real export.

