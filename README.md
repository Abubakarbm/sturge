# Sturge

Study planner and spaced-repetition engine. Java 25 LTS, Swing, no runtime dependencies.

## Run

```
mvn package
java -jar target/sturge-0.1.0.jar           # empty library
java -jar target/sturge-0.1.0.jar --demo    # sample library
mvn test                                    # JUnit 5 tests
```

In IntelliJ: open the folder as a Maven project and run `hu.bme.sturge.App` (add `--demo` as a program argument).

## Layout

```
hu.bme.sturge
├── App                  entry point
├── model                StudyItem, Subject, Topic, Flashcard, Deadline, StudyLibrary …
├── controller           AppController: every user action goes through here
├── view                 Theme, MainFrame, Sidebar, SubjectTree, TodayView …
├── scheduler            (phase 3) SM-2 and Leitner
└── persistence          (phase 7) save, load, import, export
```

## Design rules

All colours, fonts and spacing live in `view/Theme.java`; no other class hard-codes one.

- Warm paper background, near-black ink, one muted green accent used only for data and focus.
- Structure from spacing and 1 px rules: no boxes, shadows, gradients or icons.
- Lora (serif) for page titles only, Inter for everything else.
- At most one filled (primary) button per screen.
- Feedback goes to the status line, not to modal dialogs.

## Fonts

Inter (© The Inter Project Authors) and Lora (© The Lora Project Authors) are bundled
under the SIL Open Font License 1.1, which permits embedding in software.
