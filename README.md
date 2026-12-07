# Campus PrintHub (`24RP03303_Practical_Exam`)

An Android (Java + XML) and PHP/MySQL client-server application for managing campus print requests between **Staff Requesters** and the **Print Operator**.

---

## 1. Hosted API & Test Credentials

- **Hosted API Base URL**: `http://campusprint24rp03303.atwebpages.com`
- **Health Check**: `GET http://campusprint24rp03303.atwebpages.com/health.php`

### Preconfigured MySQL Accounts (`USERS` Table)

| Role | Full Name | Username | Password |
|---|---|---|---|
| `staff_requester` | Alice Mukamana | `staff1` | `Staff@2026` |
| `print_operator` | Jean Bosco Niyonsenga | `operator1` | `PrintOp@2026` |

---

## 2. Project Structure

```text
24RP03303_Practical_Exam/
├── app/                                 # Android Studio project (Java + XML, Material 3)
│   ├── build.gradle.kts                 # BuildConfig.API_BASE_URL & dependencies
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/a24rp03303_practical_exam/
│       │   │   ├── model/               # User, PrintJob, JobSummary
│       │   │   ├── network/             # ApiClient, ApiCallback, SessionManager
│       │   │   ├── ui/activity/         # Login, Dashboard, JobList, JobForm, JobDetail,
│       │   │   │                        # PdfViewer, RegisterRequester, ChangePassword
│       │   │   ├── ui/adapter/          # PrintJobAdapter
│       │   │   └── util/                # JobActionHelper, StatusUiHelper
│       │   └── res/                     # PrintPress Studio Emerald & Copper layouts/drawables
│       └── test/                        # Unit tests (ExampleUnitTest)
├── backend/                             # Hosted PHP 8+ REST API & MySQL export
│   ├── .htaccess                        # Authorization header pass-through rules
│   ├── config.php                       # PDO connection & upload directory settings
│   ├── helpers.php                      # JWT auth, validation, PDF upload, JSON helpers
│   ├── database.sql                     # MySQL schema (USERS, PRINT_REQUESTS) & 2 seed users
│   ├── index.php                        # API endpoint directory
│   ├── health.php                       # Database & API health check
│   ├── login.php                        # Shared authentication endpoint
│   ├── change_password.php              # Password update for signed-in users (both roles)
│   ├── register_requester.php           # Operator-only staff requester registration
│   ├── jobs_list.php                    # Active / cancelled job lists & summary counts
│   ├── job_submit.php                   # Multipart PDF upload + job creation (Pending)
│   ├── job_edit.php                     # Edit pending job details or replace PDF
│   ├── job_cancel.php                   # Soft cancel (sets deleted_at; keeps row & PDF)
│   ├── job_update_status.php            # Operator-only ordered status transitions
│   ├── job_file.php                     # Authorized PDF file streaming
│   └── uploads/                         # Uploaded PDF storage (.htaccess blocks script exec)
├── deliverables/
│   └── CampusPrintHub-24RP03303.apk     # Packaged installable APK
├── README.md                            # Project overview, schema, API & demo guide
└── requirements.txt                     # Assessor credentials, API URL & deliverables
```

---

## 3. Database Design & Cancellation Rules

### Entity Relationship Diagram (One-to-Many: `USERS` submits `PRINT_REQUESTS`)

```mermaid
erDiagram
    USERS {
        INT user_id PK
        VARCHAR_100 full_name
        VARCHAR_50 username UK
        VARCHAR_255 password_hash
        ENUM role "'staff_requester' or 'print_operator'"
    }

    PRINT_REQUESTS {
        INT request_id PK
        INT requester_id FK
        VARCHAR_255 document_title
        INT page_count
        INT copies
        ENUM print_mode "'black_and_white' or 'colour'"
        VARCHAR_255 file_path
        ENUM status "'pending', 'in_progress', 'ready'"
        DATETIME created_at
        DATETIME deleted_at
    }

    USERS ||--o{ PRINT_REQUESTS : "submits"
```

### Integrity & Business Rules
- **Foreign Key**: `PRINT_REQUESTS.requester_id` references `USERS(user_id)` with `ON DELETE RESTRICT ON UPDATE CASCADE` (`NOT NULL`).
- **Soft-Cancellation Rule**: Cancelling a pending job sets `deleted_at = NOW()` in MySQL (`UPDATE PRINT_REQUESTS SET deleted_at = NOW()`). The database row, foreign key relationship, and uploaded PDF remain preserved. Hard deletes and cascading deletes are prohibited.
- **Active vs. Cancelled Views**: Active queries filter `WHERE deleted_at IS NULL`; operator cancelled history filters `WHERE deleted_at IS NOT NULL` and displays the status as `Cancelled`.
- **Ordered Status Lifecycle**: New requests always start as `pending`. Only `print_operator` can advance status, strictly in order: `pending` -> `in_progress` -> `ready`.

---

## 4. PHP & MySQL API Endpoints

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| `GET` | `/health.php` | Public | Verify API and MySQL database connectivity |
| `POST` | `/login.php` | Public | Authenticate `staff_requester` or `print_operator`, return JWT |
| `POST` | `/change_password.php` | Both roles | Verify current password and update `password_hash` |
| `POST` | `/register_requester.php` | `print_operator` | Register a new `staff_requester` account |
| `GET` | `/jobs_list.php?view=active\|cancelled` | Both (`cancelled` operator only) | List active jobs (own for staff, all for operator) or cancelled history |
| `POST` | `/job_submit.php` | `staff_requester` | Multipart form upload (`pdf_file`) + job metadata (`Pending`) |
| `POST` | `/job_edit.php` | `staff_requester` (owner, `Pending`) | Edit title, pages, copies, print mode, or replace PDF |
| `POST` | `/job_cancel.php` | `staff_requester` (owner, `Pending`) | Soft-cancel job by setting `deleted_at = NOW()` |
| `POST` | `/job_update_status.php` | `print_operator` | Advance status `pending` -> `in_progress` -> `ready` |
| `GET` | `/job_file.php?request_id={id}` | `print_operator` or owning requester | Stream stored PDF document |

---

## 5. Android App Features

- **Single Login & Role-Based Dashboard**: Both roles sign in on `LoginActivity` and enter `DashboardActivity`, which renders role-appropriate actions and live status counts (`Pending`, `In Progress`, `Ready`).
- **Staff Requester Actions**:
  - Submit a print request with title, page count, copies, print mode (`Black & White` or `Colour`), and PDF document via Android's document picker (`JobFormActivity`).
  - View active job status (`JobListActivity` / `JobDetailActivity`).
  - Edit or cancel their own `Pending` jobs (with confirmation dialog).
  - Change account password (`ChangePasswordActivity`).
- **Print Operator Actions**:
  - View active print queue with requester names and open uploaded PDFs (`PdfViewerActivity`).
  - Advance jobs in order (`Pending` -> `In Progress` -> `Ready`).
  - View soft-cancelled jobs and preserved PDFs in **Cancelled Jobs History**.
  - Register a new staff requester (`RegisterRequesterActivity`).
  - Change account password (`ChangePasswordActivity`).
- **Mode-Aware, Fast PDF Viewer**:
  - Preview renders in **Black & White** when `print_mode` is `black_and_white`, and in full **Colour** when `print_mode` is `colour`.
  - Shows a loading indicator until the first page finishes rendering off the UI thread, and caches downloaded PDFs locally by filename.

---

## 6. Hosted Deployment & Two-Job Exam Demonstration

### Hosting Setup (AwardSpace)
1. Import `backend/database.sql` into your MySQL database (`4805708_campus`) via phpMyAdmin.
2. Verify database credentials and `API_TOKEN_SECRET` in `backend/config.php`.
3. Upload all contents of `backend/` (including `.htaccess` and `uploads/.htaccess`) to the domain root (`http://campusprint24rp03303.atwebpages.com/`) and ensure `uploads/` has `755` write permissions.
4. Confirm `http://campusprint24rp03303.atwebpages.com/health.php` returns `{"success":true,...}`.

### Two-Job Demonstration Steps
1. **Staff Requester (`staff1` / `Staff@2026`)**:
   - Sign in -> confirm `DashboardActivity` shows requester actions.
   - Submit Job #1 with a PDF -> verify status is `Pending`.
   - Submit Job #2 with a PDF -> verify status is `Pending`.
   - Edit Job #1 while `Pending` (e.g., title or copies) -> verify saved update.
   - Cancel Job #2 while `Pending` -> confirm dialog -> verify Job #2 leaves the active list.
2. **Print Operator (`operator1` / `PrintOp@2026`)**:
   - Sign out and sign in as `operator1` -> confirm `DashboardActivity` shows operator actions.
   - Open **Cancelled Jobs History** -> confirm Job #2 appears as `Cancelled` with requester name and its PDF opens.
   - Open **Active Print Queue** -> confirm Job #1 displays requester name (`Alice Mukamana`), open its PDF, and advance `Pending` -> `In Progress` -> `Ready`.
   - Optionally test **Register Staff Requester** and **Change Password**.
3. **Final Requester Verification (`staff1`)**:
   - Sign in again as `staff1` and confirm Job #1 displays `Ready`.

---

## 7. Build & Test Commands

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

- Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`
- Packaged deliverable APK: `deliverables/CampusPrintHub-24RP03303.apk`
