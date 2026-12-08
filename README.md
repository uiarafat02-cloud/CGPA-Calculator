# HSTU Smart CGPA – Student Academic Performance Calculator

Web application for students of **Hajee Mohammad Danesh Science and Technology University (HSTU), Dinajpur, Bangladesh**.

It includes:
- **Vercel Static Web Portal (`index.html` + `vite.config.ts` → `dist/`)**: Zero-backend client-side portal using browser `localStorage`, Chart.js, MyInfo `.html`/`.mht`/`.mhtml` parsing, CSV export, JSON backup/restore, Home student info, Target Planner, and Grade Simulator.
- **Full Spring Boot + SQLite Backend (`pom.xml` + `src/main/...`)**: Java 21, Spring Boot 3.4.3, Thymeleaf, OpenPDF, Apache Mime4j, Jsoup, and SQLite persistence.

> **Academic Policy Notices**
> - Repeat course calculation policy is not yet verified against the official HSTU curriculum. Students can select a policy under **Settings & Academic Policies** (*Count all attempts*, *Replace previous attempt with latest attempt*, *Keep best grade*, or *Manual selection*).
> - The preloaded HSTU grading scale is an initial configuration marked **Pending Verification** and can be edited per grade weight in Settings.

---

## 0. Upload to GitHub & Deploy Live on Vercel

### Important deployment note
The Vercel deployment serves the **static browser-based portal** from `index.html`. Its calculator data is stored in that browser's `localStorage` (on that device/browser). The Spring Boot + SQLite application under `src/main/` is a separate backend and is **not** deployed by this Vercel configuration. Features that require the Java backend, server-side SQLite persistence, or backend endpoints must be hosted separately on a Java-capable service and connected to the frontend before they can work online.

### Upload to GitHub
```bash
git init
git add .
git commit -m "Initial commit: HSTU Smart CGPA"
git branch -M main
git remote add origin https://github.com/<your-username>/hstu-smart-cgpa.git
git push -u origin main
```

### Deploy on Vercel
1. Go to [vercel.com](https://vercel.com/) → **Add New → Project** and import your GitHub repository.
2. The repository already includes `vercel.json` with the following settings:
   - **Framework Preset:** `Vite`
   - **Build Command:** `npm run build`
   - **Output Directory:** `dist`
3. No environment variables are required for the static portal. Click **Deploy**. Do not set the project Root Directory to a subfolder; use the repository root.

---

## 1. Technology Stack & Verified Maven Dependencies (Local / JAR Backend)

Configured in `pom.xml` (`spring-boot-starter-parent` **3.4.3**, `java.version` **21**):

- **Spring Boot Starters:** `spring-boot-starter-web`, `spring-boot-starter-thymeleaf`, `spring-boot-starter-validation`, `spring-boot-starter-data-jpa`
- **Database:** `org.xerial:sqlite-jdbc:3.47.1.0` + `org.hibernate.orm:hibernate-community-dialects`
- **MyInfo Parsing:** `org.jsoup:jsoup:1.18.3` (HTML), `org.apache.james:apache-mime4j-core:0.8.11` & `apache-mime4j-dom:0.8.11` (MHT/MHTML)
- **PDF Export:** `com.github.librepdf:openpdf:2.0.3`
- **Testing:** `spring-boot-starter-test` (JUnit 5, AssertJ, Mockito, Spring Mock)
- **Packaging:** `spring-boot-maven-plugin` (`com.hstu:smart-cgpa:1.0.0`)

---

## 2. Java 21 & Maven Setup Instructions (Windows)

### Step 1: Install Java 21 (JDK 21)
1. Download **Eclipse Temurin JDK 21 (LTS)** Windows x64 `.msi` installer from Adoptium (`https://adoptium.net/`).
2. During installation, enable **Set JAVA_HOME variable** and **Add to PATH**.
3. Open **Command Prompt (`cmd`)** or **PowerShell** and verify:
   ```cmd
   java -version
   javac -version
   ```
   Confirm the version starts with `21`.

### Step 2: Install Apache Maven 3.9+
1. Download the Maven Binary zip (`apache-maven-3.9.x-bin.zip`) from `https://maven.apache.org/download.cgi`.
2. Extract it to `C:\Tools\apache-maven-3.9.9` (avoid spaces in folder names if preferred).
3. Add `C:\Tools\apache-maven-3.9.9\bin` to Windows **System Environment Variables → `Path`**.
4. Open a **new** terminal window and verify:
   ```cmd
   mvn -version
   ```
   Confirm Maven reports **Java version: 21.x**.

---

## 3. Running All 25 JUnit 5 Tests

Navigate to the project root folder (where `pom.xml` is located) and run:

```cmd
mvn clean test
```

All **25 JUnit 5 `@Test` methods** across 9 test classes execute against an in-memory SQLite test database (`src/test/resources/application-test.properties`):

| Test Class | Tests | Coverage |
|---|---:|---|
| `HstuSmartCgpaApplicationTests` | 3 | Seeded grading scale, unverified repeat policy, multi-year semester support |
| `CgpaCalculatorEngineTest` | 8 | Weighted SGPA/CGPA, failed `F`, unpublished/missing grades, all 4 repeat policies, target projection, simulation |
| `MyInfoHtmlParserTest` | 3 | Real MyInfo fixture parsing, `Publish` normalization, hidden internal record ID isolation |
| `MhtmlExtractorTest` | 3 | Multi-part MHT/MHTML MIME extraction via Apache Mime4j |
| `ImportServiceTest` | 2 | End-to-end fixture import + SHA-256 duplicate block + extension validation |
| `MultiStudentProfileIsolationTest` | 1 | Multi-student profile creation, switching, and strict data isolation |
| `TargetPlannerServiceTest` | 2 | Unequal future semester credits + profile target CGPA persistence |
| `SimulatorServiceTest` | 1 | Non-destructive simulation vs. explicit permanent save |
| `ExportBackupServiceTest` | 2 | Formula-safe CSV, OpenPDF `%PDF` output, JSON backup round-trip |

To run a single test class:
```cmd
mvn test -Dtest=CgpaCalculatorEngineTest
```

---

## 4. Running Locally & Verifying SQLite Persistence

### Start the Application
```cmd
mvn spring-boot:run
```
Open **`http://localhost:8080`** in your browser.

### Verify SQLite Database Creation & Restart Persistence
1. On startup, the application automatically creates `./data` and initializes **`./data/hstu_smart_cgpa.db`** (`spring.datasource.url=jdbc:sqlite:./data/hstu_smart_cgpa.db` with `PRAGMA foreign_keys=ON;`).
2. Create or update a student profile under **Settings**, import a MyInfo file or add a semester/course, and note the Overall CGPA and Completed Credits.
3. Stop the server (**`Ctrl + C`** in terminal).
4. Verify `./data/hstu_smart_cgpa.db` exists and is non-empty.
5. Start the server again with `mvn spring-boot:run` and refresh `http://localhost:8080`.
6. Confirm the active student profile, semesters, courses, repeat policy, and CGPA values remain intact.

---

## 5. Testing HTML & MHT/MHTML MyInfo Imports

1. Log in to **`https://myinfo.hstu.ac.bd/home/past_examinations`** in Chrome, Edge, or Brave.
2. Save two local copies using **`Ctrl + S`**:
   - **HTML:** Save as *Webpage, HTML Only* or *Webpage, Complete* (`.html`).
   - **MHT/MHTML:** Save as *Webpage, Single File* (`.mht` or `.mhtml`).
3. In HSTU Smart CGPA, open **Import Results** (`/import`).
4. Upload the `.html` file → click **Parse & Preview** → inspect detected student name, semesters (`Publish` normalized to `Published`), credits, course types, repeat statuses, and letter grades → click **Confirm & Store Imported Results**.
5. Re-upload the exact same `.html` file to verify the **SHA-256 duplicate warning** blocks accidental double import unless overwrite confirmation is checked.
6. Switch to a second student profile under **Settings → Add / Switch Student Profile** and upload your `.mht`/`.mhtml` file to verify Apache Mime4j extraction + Jsoup parsing cleanly isolates the second student's records.

---

## 6. JSON Backup & Restore Testing

1. Open **Settings → Export & Backup** (`/settings#backupSection`) or use the Dashboard header buttons.
2. Click **Download JSON Backup** (`hstu-smart-cgpa-backup.json`) and confirm the file contains `profile`, `repeatPolicy`, and `semesters`.
3. Under **Restore from JSON Backup**, select the downloaded `.json` file:
   - Keep **Create as new student profile** checked → click **Restore JSON Backup** → verify a new profile is created with identical semesters, courses, grades, and CGPA.
4. Also download **Export CSV** (verify formula-safe quoting and course rows) and **Export PDF Summary** (verify `%PDF` academic summary opens cleanly).

---

## 7. Desktop & Android Mobile Testing Checklist

### Desktop (`1366px` and above)
- [ ] Header shows HSTU crest logo cleanly alongside English & Bengali serif titles (`#1b3668`).
- [ ] Sky-blue navbar displays all links in one row without wrapping/clipping; dropdown under **CGPA Calculator** opens cleanly.
- [ ] Left sidebar menu + Student Profile box aligns beside the right content column; all 8 KPI cards and 8 semester result rows render cleanly.
- [ ] All 4 Chart.js graphs render with readable axes in both Light Mode and Off-White Dark Mode.
- [ ] Bengali (`বাংলা`) / English (`English`) toggle updates interface labels cleanly.

### Tablet (`768px`) & Android Mobile (`360px` / `390px`)
*(Inspect using Chrome DevTools Device Toolbar or on an Android phone on the same Wi-Fi via `http://<PC-LAN-IP>:8080`)*
- [ ] Zero horizontal page overflow (`scrollWidth <= innerWidth`) across Dashboard, Semesters, Semester Details, Import, Planner, Simulator, Settings, and Help.
- [ ] Navbar collapses cleanly into the mobile hamburger menu and expands/navigates reliably on touch.
- [ ] Header logo and university name wrap neatly without overlapping the language/theme controls.
- [ ] All data tables scroll horizontally inside their `.table-responsive` containers without breaking page width.
- [ ] All forms (Manual Entry, Target Planner rows, Profile Manager, JSON Restore) and buttons (`View Result`, `Save`, `Print`) remain comfortably tappable.

---

## 8. Building & Deploying the Executable JAR

Build the production fat JAR (automatically runs all 25 unit/integration tests first):
```cmd
mvn clean package
```
Output artifact:
```text
target/smart-cgpa-1.0.0.jar
```

Run the packaged application directly on any Java 21 host:
```cmd
java -jar target/smart-cgpa-1.0.0.jar
```
To run on a custom port (e.g., cloud hosting or port `9090`):
```cmd
set PORT=9090
java -jar target/smart-cgpa-1.0.0.jar
```
The SQLite database file will be created and persisted at `./data/hstu_smart_cgpa.db` relative to the working directory.
