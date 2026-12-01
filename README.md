# Sturge

**A study planner that knows both what you've forgotten and when your exams are.**

[![Latest release](https://img.shields.io/github/v/release/YOUR-GITHUB-NAME/sturge?label=release&color=3e5c4e)](https://github.com/YOUR-GITHUB-NAME/sturge/releases/latest)
![Java 17+](https://img.shields.io/badge/Java-17%2B-3e5c4e?logo=openjdk&logoColor=white)
![Swing](https://img.shields.io/badge/UI-Swing-6b675f)
![Tests](https://img.shields.io/badge/tests-133%20passing-3e5c4e)
![No dependencies](https://img.shields.io/badge/runtime%20dependencies-none-6b675f)
![Platforms](https://img.shields.io/badge/runs%20on-Windows%20%7C%20macOS%20%7C%20Linux-6b675f)

![Sturge's Today screen: 36 cards due, upcoming deadlines and a workload warning](docs/screenshots/today.png)

Flashcard apps schedule your cards as if your exams didn't exist. Calendars know your
deadlines but have no idea what you still remember. Sturge does both: it schedules flashcards
with spaced repetition, puts the cards for your next exam first, and warns you when a week
needs more hours than you have.

I wrote it as my Java homework at BME. It is a desktop app: it runs offline and keeps your data
in one file on your own computer.

## Download and run

You need **Java 17 or newer**. Check with `java -version`.

1. Download `sturge-1.0.0.jar` from the [latest release](https://github.com/YOUR-GITHUB-NAME/sturge/releases/latest).
2. Open a terminal in the folder where you saved it and run:

```bash
java -jar sturge-1.0.0.jar           # your own library (empty the first time)
java -jar sturge-1.0.0.jar --demo    # a sample library to look around; never saved
```

`--demo` is the quickest way to see what Sturge does: four subjects, a hundred cards with
review history, and a few deadlines that clash on purpose.

## What you can do with it

| | |
|---|---|
| **Organise** | Subjects → topics → flashcards in a tree. Each topic has free-text notes. |
| **Review** | One queue of everything due today. Rate each card *Again*, *Hard*, *Good* or *Easy*, and each button shows when you'd see the card next. |
| **Plan** | Add homework, midterms and exams with an effort estimate and the topics they cover. Sturge flags deadlines that bunch up and days that need more than your daily limit. |
| **Track** | A dashboard with your predicted recall for the next month, a 30-day workload calendar and your hardest cards. Every session goes into a sortable history table. |
| **Share** | Export a subject as a `.sdeck` file, either the cards only (for a classmate) or with your progress (as a backup), and import decks back. |

| Reviewing | Deadlines |
|---|---|
| ![A card with its answer shown and four rating buttons](docs/screenshots/study.png) | ![The deadlines table with two workload warnings](docs/screenshots/deadlines.png) |

![The dashboard: recall curve, 30-day workload heatmap and hardest cards](docs/screenshots/dashboard.png)

## Getting started

1. **Subject → New subject** (Ctrl+N), for example *Analysis 2*.
2. **Subject → New topic** (Ctrl+T) for each chapter, then **New flashcard** (Ctrl+Shift+N).
   The card dialog stays open, so you can type cards one after another.
3. **Subject → New deadline** (Ctrl+D) for your exams. Tick the topics each one covers.
4. **Study → Start review** (Ctrl+Enter). Space shows the answer, and 1–4 rates it.
5. **Study → Settings** sets the session length (10, 20, 50 or all due cards) and how many hours
   a day you can study (2–8, default 4). The workload warnings use that limit.

### Keyboard

| Keys | Action |
|---|---|
| Ctrl+Enter | Start a review |
| Space | Show the answer |
| 1 2 3 4 | Again, Hard, Good, Easy |
| Esc | End the session; answers so far are kept |
| Ctrl+N / Ctrl+T / Ctrl+Shift+N | New subject / topic / flashcard |
| Ctrl+D | New deadline |
| F2 / Delete | Rename / delete the selected item |
| Ctrl+1 … Ctrl+5 | Today, Library, Deadlines, History, Dashboard |
| Ctrl+S | Save now (it also saves by itself) |

On macOS, use Cmd instead of Ctrl.

## How Sturge decides what you study

**Two schedulers.** Switch between them under **Study** at any time; a card keeps its history.

- **SM-2**, the classic SuperMemo algorithm that Anki's scheduler grew out of. A new card comes back after 1 day, then 6 days,
  then after its previous interval multiplied by its *ease*. Ease starts at 2.5, goes up when
  a card is easy and down when it is hard, but never below 1.3. *Again* sends the card back to
  a 1-day interval.
- **Leitner boxes**: five boxes, reviewed after 1, 2, 4, 8 and 16 days. *Good* moves a card up one
  box, *Easy* two, *Hard* keeps it where it is, and *Again* sends it back to box 1.

**Review order.** Today's queue is sorted by *days overdue + deadline boost*. A topic covered by
a deadline gets a boost of 15 on the day itself, falling by one a day to 1 two weeks before. So a
card for tomorrow's exam comes before a card that is a week late for nothing in particular.
A card you answer *Again* comes back three cards later in the same session.

**Workload.** Each deadline's effort is spread over the seven days before it, plus about 30 seconds
per card due that day. Days over your limit, and deadlines within two days of each other, show up
as warnings on Today and Deadlines.

**Predicted recall.** The dashboard assumes 90% recall on the day a card is due, fading
exponentially: R = 0.9^(t / interval), where t is the number of days since the last review.

## Your data

| Where | What |
|---|---|
| `~/.sturge/library.sfg` | Everything: subjects, cards, history, deadlines, settings |
| `~/.sturge/library.sfg.broken-<date>` | A file Sturge couldn't read, kept aside instead of deleted |
| `*.sdeck` | Exported subjects, wherever you saved them |

`~` is your home folder: `/home/you` on Linux, `/Users/you` on macOS, `C:\Users\you` on Windows.

- **Saving is automatic**, a moment after every change and when you close the window.
- **A crash can't corrupt a save.** Sturge writes to a temporary file first and swaps it in
  only when it is complete.
- **If the file is damaged**, Sturge says so, keeps the file under a new name and starts with an
  empty library. Nothing is thrown away.
- **Backups and moving computers:** copy `library.sfg` (with Sturge closed), or export your subjects
  *with progress*.
- **Starting over:** close Sturge and delete the `.sturge` folder.

## Building from source

Requirements: JDK 17 or newer and Maven 3.6 or newer. IntelliJ IDEA includes Maven.

```bash
git clone https://github.com/YOUR-GITHUB-NAME/sturge.git
cd sturge
mvn package                                   # compiles, runs the tests, builds the jar
java -jar target/sturge-1.0.0.jar --demo
```

In IntelliJ: **Open** the folder (it is detected as a Maven project) and run `hu.bme.sturge.App`.
Add `--demo` under *Program arguments* for the sample library.

The build targets Java 17 (`maven.compiler.release` in `pom.xml`), so the jar runs on Java 17
and anything newer, whatever JDK you build it with.

### Project layout

```
src/main/java/hu/bme/sturge
├── App.java       start-up: load the library, open the window
├── model/         Subject, Topic, Flashcard, Deadline, StudyLibrary … (plain Java, no Swing)
├── scheduler/     SM-2, Leitner, the review queue, deadline and recall analysis
├── persistence/   library file, deck files
├── controller/    AppController: every user action goes through it
└── view/          Swing screens, the tree and tables, charts drawn with Graphics2D, Theme
```

The dependencies only point one way: `model` depends on nothing, `scheduler` and `persistence`
only on `model`, and only `view` and `controller` touch Swing. Every colour, font and spacing
value lives in `view/Theme.java`.

### Tests

`mvn test` runs 133 JUnit 5 tests covering the model's rules, both schedulers, the review queue
and session, deadline and workload analysis, the recall model, the calendar grid, the table and
tree models, date parsing, and saving, loading, exporting and importing (in temporary folders,
so your own library is never touched).

## Limitations

- **One computer at a time.** There's no sync; copy the library file to move it.
- **Plain-text cards.** No images or formatting. Unicode symbols such as Σ, ≤ and → work fine.
- **No undo.** Deleting asks for confirmation first, but can't be reversed.
- **Not interchangeable with other apps.** The library uses Java serialization, so other programs
  can't open it, and Anki decks can't be imported.

## Credits

- SM-2 was published by Piotr Woźniak (SuperMemo, 1987). The box system is Sebastian Leitner's.
- Fonts: [Inter](https://rsms.me/inter/) and [Lora](https://github.com/cyrealtype/Lora-Cyrillic),
  bundled under the SIL Open Font License 1.1.
- Built with Java and Swing, nothing else at runtime. Tested with JUnit 5.
