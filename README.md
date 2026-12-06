# Seahorse Chess (LUDO Chess)

A 2-to-4 player pixel-art desktop board game built with **Java Swing**, **MVC + DAO architecture**, and **Oracle Database** persistence. Players can register and sign in with SHA-256 hashed credentials, host local hot-seat matches where friends sign into individual player slots or jump in as guests, and track career statistics, global rankings, and turn-by-turn match histories.

---

## Features

* **Custom Pixel-Art Swing UI:** Hand-crafted pixel typography, animated menu backgrounds, dice animations, and guided illegal-move feedback.
* **Hot-Seat Multi-Account Setup (`2P` / `4P`):** Automatic host session locking in Slot 1, per-slot friend authentication in Slots 2-4, instant guest play, and automatic color swapping.
* **Oracle Database Persistence:** Relational tracking across `PLAYER`, `GAME`, `GAME_PLAYER`, and `GAME_MOVE` tables using parameterized JDBC queries.
* **Player Analytics & History:** Global leaderboard (registered accounts only), personal user profile (win rate, global rank, favorite color, last 5 placements), and full turn-by-turn move logs.
* **Offline Fallback & Headless Testing:** Automatically falls back to offline local play if the database is unreachable, with decoupled game logic verified by JUnit 5 unit tests.

---

## Prerequisites

Ensure the following tools are installed on your machine before setting up the project:

| Tool / Dependency | Version | Notes |
| :--- | :--- | :--- |
| **Java Development Kit (JDK)** | JDK 17 or JDK 21+ | Required to compile and run the Swing desktop app |
| **Apache Maven** | 3.8+ | Bundled with IntelliJ IDEA or installed via system package manager |
| **Oracle Database** | 23ai Free / 21c XE / 19c | Local installation, Docker container, or shared remote server |
| **IDE (Recommended)** | IntelliJ IDEA | Community or Ultimate Edition |
| **SQL Client** | SQL Developer / DBeaver / `sqlplus` | Used once to execute the `.sql` schema and seed script |

---

## 1. Clone the Project

Open a terminal and clone the repository (or extract `SeahorseChess.zip` if running from the submission archive):

```bash
git clone https://github.com/mihihi77/SeahorseChess.git
cd SeahorseChess
```

Verify that `pom.xml` and the `src/` directory are present in the project root.

---

## 2. Set Up the Oracle SQL Database

The application expects four normalized Oracle tables (`PLAYER`, `GAME`, `GAME_PLAYER`, and `GAME_MOVE`) initialized from `seahorse_chess_dataset.sql`.

### Step 1: Connect to Your Oracle Instance
Open **Oracle SQL Developer**, **DBeaver**, **DataGrip**, or `sqlplus` and connect to your target Pluggable Database (PDB):

* **Host:** `100.79.176.24`
* **Port:** `1521`
* **Service Name:** `FREEPDB1` *(Oracle 23ai Free)* or `XEPDB1` *(Oracle 21c XE)*

### Step 2: Execute the Dataset Script
1. Open `seahorse_chess_dataset.sql` in your SQL client.
2. Execute the full script (`F5` in SQL Developer) to:
   * Drop any existing tables cleanly and create `PLAYER`, `GAME`, `GAME_PLAYER`, and `GAME_MOVE` along with constraints and identity/sequence keys.
   * Seed pre-registered player accounts (with SHA-256 password hashes) and sample completed matches.
3. Confirm the transaction is committed (`COMMIT;`) with zero errors.

### Step 3: Verify Tables & Seed Data
Run a quick check in your SQL worksheet:

```sql
SELECT table_name FROM user_tables;
SELECT player_id, username, display_name FROM PLAYER ORDER BY player_id;
```

---

## 3. Configure IntelliJ IDEA & Environment Variables

Database credentials are never hardcoded in source code. Instead, `dao.DatabaseConnection` reads three environment variables at runtime:

| Variable | Required | Example Value | Description |
| :--- | :--- | :--- | :--- |
| `DB_URL` | Yes | `jdbc:oracle:thin:@//100.79.176.24:1521/FREEPDB1` | Oracle JDBC Thin URL (`@//HOST:PORT/SERVICE_NAME` or `@HOST:PORT:SID`) |
| `DB_USER` | Yes | `seahorse_app` | Oracle schema username |
| `DB_PASSWORD` | Yes | `seahorse` | Oracle schema password |

### Step-by-Step Setup in IntelliJ IDEA

1. **Open & Sync Maven:**
   * Launch IntelliJ IDEA and select **File > Open...**, then choose the `SeahorseChess` root folder.
   * Wait for Maven indexing to finish, or open the **Maven** sidebar on the right and click **Reload All Maven Projects** so `ojdbc11` and `junit-jupiter` resolve.
2. **Create a Run Configuration:**
   * From the top menu bar, open **Run > Edit Configurations...** (or click **Add Configuration...** in the top-right toolbar).
   * Click the **+** icon in the top-left corner and select **Application**.
3. **Set Main Class & JDK:**
   * **Name:** `SeahorseChess`
   * **JDK:** Select **Java 17** or **Java 21**
   * **Main class:** `view.MenuView`
4. **Add Environment Variables:**
   * Click **Modify options** (`Alt + M`) in the **Build and run** section and enable **Environment variables**.
   * Click the list icon on the right end of the **Environment variables** field, click **+** to add each variable (`DB_URL`, `DB_USER`, `DB_PASSWORD`), and click **OK** — or paste them directly separated by semicolons:
     ```text
     DB_URL=jdbc:oracle:thin:@//YOUR_IP:1521/FREEPDB1;DB_USER=YOUR_USER;DB_PASSWORD=YOUR_PASSWORD
     ```
5. **Run the Game:**
   * Click **Apply**, then **OK**.
   * Click the green **Run** button (`Shift + F10`) in the toolbar to launch **LUDO Chess**.

---

## 4. Build & Run from the Terminal (Maven CLI)

You can also compile and launch the application directly from a terminal without an IDE.

### Linux / macOS (`bash` / `zsh`)
```bash
export DB_URL="jdbc:oracle:thin:@//100.79.176.24:1521/FREEPDB1"
export DB_USER="seahorse_app"
export DB_PASSWORD="seahorse"

mvn clean compile exec:java -Dexec.mainClass="view.MenuView"
```

### Windows (`PowerShell`)
```powershell
$env:DB_URL="jdbc:oracle:thin:@//localhost:1521/FREEPDB1"
$env:DB_USER="seahorse_app"
$env:DB_PASSWORD="seahorse"

mvn clean compile exec:java "-Dexec.mainClass=view.MenuView"
```

---

## 5. Running Unit Tests

Core rules (`GameRulesTest`), turn flow (`GameControllerTest`), per-slot sign-in validation (`SlotAuthValidatorTest`), and profile analytics (`ProfileControllerTest`) run completely headlessly and **do not require an active Oracle database connection**.

* **In IntelliJ IDEA:** Right-click `src/test/java` in the Project Explorer and select **Run 'All Tests'**.
* **Via Maven CLI:**
  ```bash
  mvn test
  ```

---

## 6. Pre-Seeded Test Accounts

After importing `seahorse_chess_dataset.sql`, you can log in as the host on the main menu or sign friends into Player Slots 2-4 using these accounts:

| Username | Password | Description |
| :--- | :--- | :--- |
| `alice` | `seahorse123` | Registered account with sample completed matches & wins |
| `bob` | `seahorse123` | Registered account with shared match history |
| `charlie` | `seahorse123` | Registered account with sample match history |
| `newbie` | `seahorse123` | Fresh registered account with 0 completed matches (`Unranked`) |

> **Input Note:** Because the in-game authentication overlay uses a custom pixel-art bitmap font, usernames must be **3 to 16 characters** using **lowercase letters (`a-z`) and digits (`0-9`)**, and passwords must be **6 to 32 characters**.

---

## 7. Project Structure

```text
SeahorseChess/
├── pom.xml                                  # Maven configuration (Oracle JDBC + JUnit 5)
├── seahorse_chess_dataset.sql               # Oracle DDL schema + pre-seeded accounts & matches
├── resources/                               # Sprites, board assets, pixel font, and menu animations
└── src/
    ├── main/java/
    │   ├── model/                           # Domain entities (Game, Player, Piece, Move, GameRules)
    │   ├── view/                            # Swing UI (MenuView, AuthPanel, GameSetupView, GameView,
    │   │                                    #           UserProfileView, RankingView, MatchHistoryView)
    │   ├── controller/                      # Orchestration (GameController, ProfileController,
    │   │                                    #                SessionManager, SlotAuthValidator, PasswordUtil)
    │   └── dao/                             # Oracle JDBC DAOs (DatabaseConnection, PlayerDAO,
    │                                        #                   GameDAO, GamePlayerDAO, MoveDAO)
    └── test/java/
        ├── model/                           # GameRulesTest
        └── controller/                      # GameControllerTest, SlotAuthValidatorTest, ProfileControllerTest
```

---

## 8. Gameplay Summary

1. **Authenticate or Play as Guest:** Click **Play** on the main menu to log in (or register) as the host, or select **Play as Guest**.
2. **Configure Players (`2P` / `4P`):** Slot 1 locks to the signed-in host. Slots 2-4 can type any guest name or click **Sign In** to link a friend's registered account so both players' profiles and match histories update after the game.
3. **Deploy & Move:** Roll **1** or **6** to deploy a piece from your base onto your start square (rolling **6** grants a bonus roll). Advance clockwise around the 40-square main track.
4. **Captures:** Landing on an opponent's piece on the main track sends that piece back to base. Pieces inside home columns cannot be captured.
5. **Home Column & Victory:** Any roll (`1-6`) can cross from the outer track into your 6-square colored home column, and an **exact roll** is required to land on the final finish square. Completing all 4 pieces ends the match and persists final placements to Oracle.

---

## 9. Troubleshooting

* **`DB init failed (running offline)` in console:**
  Verify that `DB_URL`, `DB_USER`, and `DB_PASSWORD` are set in your active `view.MenuView` Run Configuration and that `seahorse_chess_dataset.sql` has been executed on that schema.
* **`ORA-12514: TNS:listener does not currently know of service requested`:**
  Your database uses a different service name or an older SID format. Check your listener (`lsnrctl status`) and switch `DB_URL` between `jdbc:oracle:thin:@//HOST:1521/XEPDB1` (service name) and `jdbc:oracle:thin:@HOST:1521:XE` (SID).
* **`IO Error: The Network Adapter could not establish the connection`:**
  Confirm the Oracle container/service is running, port `1521` is open on the host firewall, and the IP address in `DB_URL` is reachable.
* **Missing background GIF or sprites when launching:**
  In IntelliJ **Run > Edit Configurations...**, ensure **Working directory** is set to `$PROJECT_DIR$` (the `SeahorseChess` root folder) so relative `resources/...` paths resolve properly.
