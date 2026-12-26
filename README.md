Ticket Manager Module (adimasu-fanta/ticket-manager)


Overview

This module implements the core ticket management logic, main JavaFX application entry point, and JUnit test suites for the IT Desktop Ticketing System. It enables users and IT staff to create, search, count, and display support tickets.

Key Features Implemented

• Ticket Search: Search and retrieve specific tickets from the system.
• Ticket Counting: Track and calculate total or filtered ticket counts.
• Ticket Display: Format and display ticket details in the application.
• Main JavaFX Application: Provides the primary JavaFX application entry point (src/ticketingsystem) to launch the desktop interface.

Files & Structure

Show Code

Testing

This feature includes automated JUnit tests to verify core functionality before merging into main:
• TicketTest.java – Validates ticket attributes and status updates.
• TicketManagerTest – Verifies ticket creation, search accuracy, counting, and display output.
• UserJUnitTest & WorkflowTest – Ensures proper user handling and workflow state changes.

Contributor

• Adimasu Fanta (adimasu-fanta140)
