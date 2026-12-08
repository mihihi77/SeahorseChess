# SeahorseChess live demo and Q&A

Start with the short answer under each question. Then open the linked code and point to the branch, call, or assignment that proves it. In IntelliJ, use **Find in Files** with a marker such as `Q&A 05` to jump between the relevant source comments.

## One-hour rehearsal

| Time | What to do |
| --- | --- |
| 0–10 min | Everyone answers questions 01–04. Trace the gameplay write and the history read in the IDE. |
| 10–30 min | Each teammate rehearses their role's questions and one 90-second walkthrough of a feature they implemented. |
| 30–50 min | Run the demo using the sequence below. |
| 50–60 min | Rotate as lecturer. Ask each person one OOP question, one implementation question, and one question that follows a call into another tier. |

1. Launch `view.MenuView` from the project root so the relative `resources/` paths resolve. Use the Java 21 project settings and the Oracle environment variables in the demo run configuration. Verify sign-in and open a seeded completed match before the session.
2. Sign in, start a two-player match, and roll. If all pieces are in base and the roll leaves no legal move, show the turn passing. Continue until a piece is highlighted, then click it and show the board update.
3. Open **History** and select a seeded completed match the signed-in player participated in. Show the final ranks and move log. Explain a completed match using the seed even if the live match is still in progress.
4. Rehearse the fallback with **Play as Guest** and a run configuration without Oracle access. Play a local turn and explain that gameplay can continue in memory. Saved history needs Oracle.

[Application setup and demo accounts](../README.md) · [Main menu actions](../src/main/java/view/MenuView.java#L161) · [Guest action](../src/main/java/view/AuthPanel.java#L157) · [Offline startup](../src/main/java/controller/GameController.java#L70)

## Shared architecture and OOP

### Q&A 01 · What are the three tiers, and how does a move cross them?

**Say:** Swing views receive input and display results. The controller and model coordinate turns and enforce game rules. The DAOs read and write Oracle through JDBC.

**Show:** `GameView` identifies the clicked piece and passes the `Piece` object to `GameController.movePiece()`. The controller checks the turn phase and current player's color, then asks `GameRules` to validate the move. It changes the piece position, creates a `Move` containing the before and after positions, and appends it to the game's in-memory history. If the DAO and both database IDs are available, it also passes the `Move` to `MoveDAO.addMove()`. When the method returns `true`, the view reads the updated piece positions and animates them.

[View hands off the selected piece](../src/main/java/view/GameView.java#L1190) · [Controller validates the move](../src/main/java/controller/GameController.java#L153) · [Controller records and persists it](../src/main/java/controller/GameController.java#L210)

### Q&A 02 · Does history go through a controller?

**Say:** The history view calls `GameDAO` and `MoveDAO` directly. The DAOs still own the SQL.

**Show:** `loadGames()` calls `GameDAO.getMatchHistory()`. The DAO joins completed games with participants and players and returns a `MatchResult` per participant. For a signed-in player, the view keeps only games that player joined and retains all their participant rows. When someone selects a game, `loadMoves(gameId)` passes its ID to `MoveDAO` to retrieve the move log. For a controller-mediated comparison, use the gameplay path from question 01.

[History view and match results](../src/main/java/view/MatchHistoryView.java#L179) · [Completed-match query and mapping](../src/main/java/dao/GameDAO.java#L285) · [History view sends the selected game ID](../src/main/java/view/MatchHistoryView.java#L211)

### Q&A 03 · Where is encapsulation?

**Say:** `Piece` keeps its position, state, and steps private. Methods on the piece change those fields together.

**Show:** `deploy(startSquare)` changes the state to `ON_BOARD`, sets the start position, and sets the step count to zero. `resetToBase()` sets `IN_BASE`, restores the base position, and clears the step count. This keeps the caller from having to coordinate three independent field updates.

[Private fields](../src/main/java/model/Piece.java#L13) · [Deployment](../src/main/java/model/Piece.java#L26) · [Reset after capture](../src/main/java/model/Piece.java#L45)

### Q&A 04 · Where are abstraction, inheritance, polymorphism, and overloading?

**Say:** `GameEntity` is abstract. It provides shared ID handling and requires a `getEntityType()` method. `Piece` inherits the shared behavior and supplies an override. At runtime, calling that method on a `GameEntity` reference to a `Piece` runs the `Piece` override.

**Show:** Open the abstract declaration and the `Piece` override that returns `"Piece"`. For a visible example of overriding, open `PixelButton.paintComponent()`. Swing calls that override to draw the custom button. For overloading, show the two `Player` constructors. The argument list determines whether Java selects the no-argument constructor or the constructor that initializes a match player with a name, color, turn order, and pieces.

[Abstract class](../src/main/java/model/GameEntity.java#L3) · [Piece override](../src/main/java/model/Piece.java#L59) · [Swing drawing override](../src/main/java/view/PixelButton.java#L41) · [Overloaded constructors](../src/main/java/model/Player.java#L19)

## UI/UX

### Q&A 05 · What happens when the player clicks Roll?

**Say:** Swing calls the button's listener. The listener forwards the request to the controller. The controller returns the roll and eligible pieces to the screen through view methods.

**Show:** `addActionButtons()` registers an `ActionListener` lambda with `addActionListener()`. The lambda calls `rollDice()`, which gets the number from `Game` and asks `GameRules` for a `List<Piece>`. The controller calls `showDice()` and `highlightValidPieces()`. The view stores that list and repaints. When the list is empty, the controller advances the turn and clears the highlights.

[Roll listener](../src/main/java/view/GameView.java#L1105) · [Roll and view callbacks](../src/main/java/controller/GameController.java#L117) · [Highlight list and repaint](../src/main/java/view/GameView.java#L712)

### Q&A 06 · How does a move animate, and where is background work used?

**Say:** The view animates changes it sees in the model. The history screen uses a background worker for its database read and then updates Swing on the Event Dispatch Thread.

**Show:** After a successful click, `syncPlayersFromController()` reads the updated players. The view compares each piece's current and previous positions, starts a walk animation for the moved piece, and schedules any captured piece's return when the moving piece lands. For history, `doInBackground()` reads the selected game's move log. `done()` renders the rows on the Swing thread and skips the update if a different game is now selected. At startup, `MenuView.main()` uses `SwingUtilities.invokeLater()` to create the menu on that thread.

[Read the updated players](../src/main/java/view/GameView.java#L499) · [Detect movement and capture](../src/main/java/view/GameView.java#L556) · [History worker](../src/main/java/view/MatchHistoryView.java#L313) · [Swing startup](../src/main/java/view/MenuView.java#L317)

## Controller

### Q&A 07 · What prevents a move before rolling or an illegal move?

**Say:** `movePiece()` requires a game in progress and the `WAITING_FOR_MOVE` phase. It also checks the piece color and validates the destination with `GameRules`.

**Show:** Point to the early return for the wrong phase, then the current player's color and `isValidMove()` checks. From base, a piece can deploy on one or six if a friendly piece does not occupy its start square. On the board, the rule checks the landing position and rejects overshooting the final home square. If a roll leaves no eligible pieces, `rollDice()` advances to the next player and resets the phase to `WAITING_FOR_ROLL`. This branch also applies to a six.

[Phase and piece checks](../src/main/java/controller/GameController.java#L153) · [Deployment and destination rules](../src/main/java/model/GameRules.java#L37) · [Pass with no legal move](../src/main/java/controller/GameController.java#L134)

### Q&A 08 · Who handles captures, bonus rolls, and the winner?

**Say:** `GameRules` finds a capturable piece, the controller sends it to base and records the capture, and `Game` assigns finishing ranks.

**Show:** After moving the selected piece, the controller asks `GameRules` for an opponent at the destination and calls `resetToBase()` if it finds one. It puts the capture flag in the `Move`. `Game.checkWinner()` assigns a rank after the current player finishes all four pieces. When one unranked player remains, `Game` assigns last place and finishes the match. The controller then attempts to save the outcome and shows the ranked players. If the game continues, a successful move on six gives the same player another roll if they are still playing.

[Capture and move record](../src/main/java/controller/GameController.java#L191) · [Rank assignment and automatic last place](../src/main/java/model/Game.java#L73) · [Completion and bonus-roll branches](../src/main/java/controller/GameController.java#L223)

## Database

### Q&A 09 · Why are there four tables?

**Say:** `PLAYER` stores players, `GAME` stores matches, `GAME_PLAYER` records who took part, and `GAME_MOVE` records individual moves.

**Show:** In `GAME_PLAYER`, `(GAME_ID, PLAYER_ID)` is the primary key. One player can take part in multiple games, and each game can have multiple players. Turn order, color, and final rank belong to that participation. In `GAME_MOVE`, the foreign key uses the same pair, so the database requires a move's player to belong to that exact game.

[Player and game tables](../database/seahorse_chess_dataset.sql#L25) · [Participation key](../database/seahorse_chess_dataset.sql#L69) · [Move-to-participant foreign key](../database/seahorse_chess_dataset.sql#L136)

### Q&A 10 · What does JDBC do from connection to result?

**Say:** A DAO opens a JDBC connection, prepares SQL, binds parameter values, executes it, and translates any returned rows into Java objects.

**Show:** `DatabaseConnection.getConnection()` reads the runtime settings and calls `DriverManager.getConnection()`. In `getMovesByGame()`, the SELECT has a `?` for the game ID. `stmt.setInt(1, gameId)` binds that first parameter, `executeQuery()` returns the `ResultSet`, and each `rs.next()` row becomes a `Move`. In `addMove()`, `executeUpdate()` runs the INSERT, then `getGeneratedKeys()` supplies the new `MOVE_ID`. Try-with-resources closes the JDBC objects.

[Connection settings and driver](../src/main/java/dao/DatabaseConnection.java#L12) · [SELECT, binding, and Move mapping](../src/main/java/dao/MoveDAO.java#L74) · [INSERT and generated key](../src/main/java/dao/MoveDAO.java#L54)

### Q&A 11 · What rolls back if saving fails? Can the match still run?

**Say:** Match creation and match completion each have their own transaction. Local gameplay can continue if initial database setup fails.

**Show:** `createGame()` disables auto-commit, inserts the `GAME` row and all `GAME_PLAYER` rows on one connection, then commits. `completeGame()` uses another transaction to update the status and save every final rank. If a rank update fails, rollback undoes the writes in that completion transaction, including the status update. A move saved earlier through `MoveDAO.addMove()` used a separate connection and is outside that rollback. At startup, `initDatabaseRecords()` catches a database failure and returns to `startGame()`, which still starts the local game.

[Creation transaction](../src/main/java/dao/GameDAO.java#L50) · [Completion transaction](../src/main/java/dao/GameDAO.java#L142) · [Separate move write](../src/main/java/dao/MoveDAO.java#L27) · [Offline start and database initialization](../src/main/java/controller/GameController.java#L58)

## Lecture slide priorities

| Deck | What to review | Practice with |
| --- | --- | --- |
| **1 · Java Overview** | Abstraction, encapsulation, inheritance, polymorphism | Q&A 03–04 |
| **4 · Object, Class, Method** | Objects and classes, constructors, overloading, access control | Q&A 03–04 |
| **5 · Inheritance, Package, Interface** | Packages, abstract classes, interfaces, overriding, dynamic method dispatch | Q&A 01, 04–05 |
| **6 · Exception Handling, Enumerations, IO-Files** | Exception handling and enum values for application state | Q&A 07, 10–11 |
| **7 · Generic, ArrayList, Lamda Expression** | `List<Piece>`, generic collections, and listener lambdas | Q&A 05 |
| **8 · GUI** | Swing components and containers, listener registration, and the Event Dispatch Thread | Q&A 04–06 |
| **9 · JDBC** | Connections, prepared statements, query and update execution, result sets, and cleanup | Q&A 09–11 |
