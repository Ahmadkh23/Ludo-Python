# Everything in the game: rules, requirements and bonuses

One simple list, checked on 24/12/2026 against the course file (Ludo Project.pdf), Exercise 6 and our SRS.

- ✅ in the game and checked
- ⚠️ in the game, but a little different from the text (the reason is written)
- ❌ not done

"Referee" is `RulebookRefereeTest`: it knows the rules by itself and watches 360 complete games.
Details and all test names: [REQUIREMENTS.md](REQUIREMENTS.md) and [SRS_ITERATION_CHECK.md](SRS_ITERATION_CHECK.md).

## 1. Rules

### Board and squares

| | Rule | Checked by |
|---|---|---|
| ✅ | Easy: 52 squares around the board and 6 home squares per colour | `BoardFactoryTest` |
| ✅ | Medium: one more ring of 64 squares. Hard: also a ring of 72 squares | `BoardFactoryTest` |
| ✅ | Easy has 4 stars, 4 arrows, 4 start squares | `BoardFactoryTest`, referee |
| ✅ | Medium has 8 stars, 8 arrows, 6 questions, 2 surprises, 4 start squares | `BoardFactoryTest`, referee |
| ✅ | Hard has 12 stars, 12 arrows, 9 questions, 3 surprises, 4 start squares | `BoardFactoryTest`, referee |
| ✅ | Stars, questions and surprises are in new random places every game; start squares and arrows are fixed | `BoardFactoryTest` |
| ✅ | Star, start (#), home and surprise squares protect; normal, arrow and question squares do not | `BoardFactoryTest`, referee |
| ✅ | Pieces move clockwise and follow only the arrows of their own colour to the inner track | referee |

### Dice

| | Rule | Checked by |
|---|---|---|
| ✅ | Easy: normal die, 1 to 6 | `GameRulesTest` |
| ✅ | Medium: normal die and Boost die (1 to 3). Steps = normal × (Boost − 1) | referee |
| ✅ | Hard: normal die and UltraBoost die (1 to 6). Steps = normal × (UltraBoost − 1) | referee |
| ✅ | Leaving the castle uses only the normal die, also when the other die gives × 0 | referee |
| ✅ | On the home path only the normal die counts (answer of the course to a question) | `GameRulesTest` |

### Turns

| | Rule | Checked by |
|---|---|---|
| ✅ | 2 to 4 players with 4 pieces each; every player has a different name and colour | `GameRulesTest` |
| ✅ | A piece leaves the castle only with a 6 | referee |
| ✅ | No piece on the board and no 6: the turn passes | referee |
| ✅ | The player chooses which piece to move; only legal moves are possible | referee |
| ✅ | A 6 gives another roll. The third 6 in a row is cancelled and the turn passes | referee |
| ✅ | The finish needs an exact roll; if it is too big, another piece must move, or the turn passes | referee |
| ✅ | The game ends when all players but one have finished. The order of the winners is saved | referee |

### Capture and block

| | Rule | Checked by |
|---|---|---|
| ✅ | Landing on one opponent piece on an unprotected square sends it back to its castle | referee |
| ✅ | Two pieces of one colour on a square are a Double Block: opponents cannot land on it or pass it | referee |
| ✅ | A piece whose way is blocked stops just before the block | referee |
| ✅ | A Double Block is possible on every square and is broken when one piece moves | `GameRulesTest` |

### Questions

| | Rule | Checked by |
|---|---|---|
| ✅ | Green = easy, yellow = medium, red = hard. A random question of that level is asked | referee |
| ✅ | Right answer: 1 / 2 / 3 squares forward. Wrong answer: 1 / 2 / 3 squares back | referee |
| ✅ | 4 answers, one is right. At least 30 questions are needed; a new installation has 76 | `PersistenceTest`, `QuestionServiceTest` |

### Surprises

| | Chance | What happens | Checked by |
|---|---|---|---|
| ✅ | 10 % | The piece goes straight to the finish | referee |
| ✅ | 10 % | You choose an opponent's piece; it moves back half a normal roll | referee |
| ✅ | 10 % | The piece goes back to its castle | referee |
| ✅ | 30 % | The piece goes 3 squares back | referee |
| ✅ | 30 % | The player loses the next turn | referee |
| ✅ | 10 % | Extra roll with the normal and the UltraBoost die | referee |

## 2. Requirements

| | Requirement | Where in the game |
|---|---|---|
| ✅ | Start screen: new game, game history, protected question manager | start page |
| ✅ | Choose the number of players, level, names and colours | setup screen |
| ✅ | The board shows the time, whose turn it is, the dice and all squares | game screen |
| ✅ | The game can be played from start to finish | game screen |
| ✅ | The result is saved with the winners, time and level in the course's fixed format | `history.csv` |
| ✅ | Game history screen | start page |
| ✅ | Question manager: view, add, edit, delete | start page |
| ✅ | The manager needs a password; 5 wrong tries lock it for 60 seconds; 5 quiet minutes close it | question manager |
| ✅ | The right answers are encrypted, also in the file | `eduludo.db` |
| ✅ | The questions are in a database (Exercise 6) | SQLite, `eduludo.db` |
| ✅ | 40 more questions (Exercise 6) | 76 questions in total |
| ✅ | JUnit tests in the code (Exercise 6) | 395 tests |
| ✅ | Java, MVC and design patterns | [ARCHITECTURE.md](ARCHITECTURE.md) |
| ✅ | A file that runs | `EduLudo.jar` and `EduLudo.exe` |
| ✅ | Save a game and continue it later; player profiles; statistics | start page |
| ✅ | Pieces move at 4 to 8 squares per second (now 6.6) | `SnakeWorldTest` |
| ⚠️ | A piece that an opponent's surprise pushes back can capture, but does not start a question on its new square | team decision: nobody answers in another player's turn |
| ⚠️ | A new `history.csv` starts with the sample game of the course file | team decision; statistics leave it out |
| ❌ | 5 new students each start a game in 2 minutes without help (NFR-07) | needs 5 real people |
| ❌ | The final version is run on a second computer with Windows 10 (NFR-11) | needs a second computer |
| ❌ | User manual, release notes and a GitHub release (our plan) | due with the final release, 10/01/2027 |

### Speed and memory

Measured on 24/12/2026 with the new design on one computer (Windows 11, i7-13620H, window 1536 × 793).

| | Limit in our SRS | Measured |
|---|---|---|
| ✅ | The main menu opens within 5 seconds (NFR-01) | 2.0 to 3.9 seconds, 10 of 10 |
| ✅ | At most 512 MB of memory (NFR-02) | 364 MB while playing, the whole program |
| ✅ | A new board within 2 seconds, an answer to a click within 0.2 seconds (NFR-03) | 0.15 and 0.06 seconds at most (rules only, without drawing) |
| ✅ | History and statistics with 10,000 games within 2 seconds (NFR-04) | 1.8 and 0.7 seconds at most |
| ✅ | 50 complete games without an error (NFR-05) | `ReliabilityTest` |
| | Processor use (no limit in the SRS) | 4 % on the start page, 4 % waiting, 5 % playing |

The memory was measured for half a minute of play, not for a complete game with the screens open.

## 3. Bonuses

### Learning

| | Bonus |
|---|---|
| ✅ | **Why?** After an answer the game explains the right answer |
| ✅ | **Learning report:** right answers per person and course topic, and what to practise |
| ✅ | **50:50:** once per game each person can remove two wrong answers |
| ✅ | **Question timer:** 30, 60 or 90 seconds, or off |
| ✅ | A question is not repeated until all questions of its level were asked, also after a saved game |

### Playing

| | Bonus |
|---|---|
| ✅ | **Computer players** on three levels (easy, medium, hard) |
| ✅ | Pause, save and quit, and several saved games |
| ✅ | Statistics with a chart, filters and sorting |
| ✅ | "Play again" with the same players |
| ✅ | Undo and redo in the question manager; search and filters |

### Design and sound

| | Bonus |
|---|---|
| ✅ | **3D world** for the start page, board, dice, setup, questions and winners |
| ✅ | **Little snakes** are the pieces and glide over the squares |
| ✅ | **The big python** of our team moves beside the board and comments on the game |
| ✅ | **Voices:** one for each team and one for the python, without internet |
| ✅ | **Sounds** for dice, captures, questions, answers and the win; Ctrl+M switches them off |
| ✅ | **Day and night mode**; Ctrl+D changes it |
| ✅ | **Podium and confetti** for the winners |
| ✅ | **Windows EXE:** no Java is needed on the computer |
