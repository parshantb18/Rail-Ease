# RailEase

RailEase is a railway reservation and management system built with Java and MySQL. Passengers can search for trains, select seats, and manage bookings. Administrators can manage schedules and review booking, payment, and refund activity.

## Features

- **Train search** by origin, destination, and travel date, with route and schedule details.
- **Seat reservations** with passenger details, simulated payments, and printable e-tickets.
- **Booking management** with cancellation, refund records, and restoration when seats are still available.
- **Passenger registration** with six-digit email verification codes.
- **Admin dashboard** for schedule management, assisted booking, and transaction history.

## Tech Stack

| Component | Technology |
| --- | --- |
| Backend | Java, Jakarta Servlets, JDBC |
| Frontend | JSP, JSTL, HTML, CSS, JavaScript |
| Database | MySQL |
| Build | Apache Maven |
| Server | Apache Tomcat 10.1 |

## Getting Started on Windows

### Prerequisites

- JDK 17 or newer
- Apache Maven
- MySQL Community Server 8.4 or newer
- Apache Tomcat 10.1
- PowerShell

Run the following steps from the project root. Ensure `java`, `mvn`, and `mysql` are available on your `PATH`, or use their full executable paths.

### 1. Set up the database

Start MySQL. On a server where `railease_app` does not already exist, import the schema:

```powershell
cmd.exe /c "mysql -u root -p < database\setup.sql"
```

In an interactive MySQL root session, create the application user. Replace `REPLACE_WITH_A_STRONG_PASSWORD` with your own password:

```sql
CREATE USER 'railease_app'@'127.0.0.1'
  IDENTIFIED BY 'REPLACE_WITH_A_STRONG_PASSWORD';

GRANT SELECT, INSERT, UPDATE, DELETE
  ON railease_app.* TO 'railease_app'@'127.0.0.1';
```

### 2. Build and configure RailEase

```powershell
.\scripts\build.ps1

$env:RAILEASE_DB_URL = 'jdbc:mysql://127.0.0.1:3306/railease_app?sslMode=REQUIRED'
$env:RAILEASE_DB_USER = 'railease_app'
$env:RAILEASE_DB_PASSWORD = [Net.NetworkCredential]::new(
    '', (Read-Host 'Database password' -AsSecureString)
).Password
```

The build produces `target/railease.war`. If MySQL uses a custom port, update the JDBC URL. Use the same PowerShell session for the remaining steps so Tomcat inherits the settings.

### 3. Create an administrator

Replace `admin@example.com` with the email you want to use for admin sign-in. The command prompts for a password.

```powershell
java -cp 'target/classes;target/railease/WEB-INF/lib/*' in.railease.SetupAdmin admin@example.com
```

### 4. Configure registration email

Choose one mode before starting Tomcat.

**Demo mode** writes verification codes to a local file. Use fictional email addresses when testing this mode.

```powershell
New-Item -ItemType Directory -Force .local | Out-Null
$env:RAILEASE_OTP_MODE = 'demo'
$env:RAILEASE_OTP_DEMO_FILE = Join-Path (Get-Location).Path '.local\verification-inbox.log'
```

**Gmail mode** sends verification codes to real inboxes. Use a Gmail account with 2-Step Verification and a Google App Password.

```powershell
$env:RAILEASE_OTP_MODE = 'gmail'
$env:RAILEASE_OTP_FROM = Read-Host 'Gmail sender address'
$env:RAILEASE_OTP_APP_PASSWORD = [Net.NetworkCredential]::new(
    '', (Read-Host 'Google App Password' -AsSecureString)
).Password
```

### 5. Start Tomcat

Replace the example path with the folder where you extracted Tomcat 10.1.

```powershell
.\scripts\run-tomcat.ps1 -Tomcat 'C:\tools\apache-tomcat-10.1' -Port 18081
```

- [RailEase home](http://127.0.0.1:18081/railease/)
- [Passenger registration](http://127.0.0.1:18081/railease/app/register)
- [Administrator sign-in](http://127.0.0.1:18081/railease/app/admin/login)

## Architecture

RailEase follows an MVC structure. Servlets handle routing, validation, and sessions. JSP views render the interface, and JDBC data access objects manage database operations. Reservation transactions and a database uniqueness constraint prevent two active bookings from claiming the same seat on one departure.

## Verification

Run the registration verification rules test after building:

```powershell
java -cp target/classes tests/RegistrationVerificationTest.java
```

The test checks code expiry, resend cooldown, replacement codes, and attempt limits. For a manual end-to-end test, sign in as an administrator, create a future departure, then register a passenger and complete a booking and cancellation.

Keep `.local/`, `.env`, `target/`, and credentials out of version control.
