# IT Desktop Ticketing System

A desktop application that helps a school or small office record and manage technical support requests.

## Group 4
- Abriham Lemma Moges
- Ashenafi Belayneh Gurmessa
- Kenenisa Temesgen
- Biftu Nuredin Aman
- Admasu Abebe Fanta

## Technologies
- Java and JavaFX
- MySQL with JDBC
- Eclipse or VS Code, and GitHub

## Classes
- Main.java: the application window and navigation
- User.java: user account data
- Ticket.java: ticket data
- TicketManager.java: create, find, update and list tickets
- DatabaseConnection.java: connection to MySQL

## Get the project
Repository: https://github.com/Abriham-lemma-moges/It--Desktop-ticketing-system

**Eclipse**
1. Click File, then Import, then Git, then Projects from Git (with smart import).
2. Choose Clone URI and paste the repository link.
3. Select the master branch and click Finish.

**VS Code**
1. Install the JDK and the "Extension Pack for Java" in VS Code.
2. Press Ctrl + Shift + P and choose Git: Clone.
3. Paste the repository link, choose a folder, and click Open.

## How to run
**Eclipse:** Add the JavaFX libraries to the project, then right-click Main.java and choose Run As, then Java Application.

**VS Code:** Download the JavaFX SDK, add its lib folder to the Java project libraries, then open Main.java and click Run. If VS Code asks for VM arguments, use:
`--module-path "path/to/javafx-sdk/lib" --add-modules javafx.controls`

## Team rules
- Work on your own branch (for example feature-user-model).
- Commit with your own GitHub account and email.
- Send your work with a Pull Request.
- Do not upload passwords or database credentials.

## Status
The classes and the interface prototype are done. The MySQL connection and the full workflow are still in progress.
