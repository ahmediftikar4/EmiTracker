# Contributing to EMI Tracker

Thanks for helping. Bug reports, ideas and pull requests are all welcome.

## Reporting a bug or asking for a feature

Open an [issue](https://github.com/ahmediftikar4/EmiTracker/issues). For a bug, include the app version
(About screen), your Android version, what you did, what you expected and what happened instead.
Screenshots help, but **leave out real loan details**: use made-up numbers.

Security problems should not go in a public issue; see [SECURITY.md](SECURITY.md).

## Making a change

1. Fork the repository and create a branch from `main`.
2. Build and run the tests:

   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```

3. Keep changes focused, and follow the style of the surrounding code (Kotlin official style,
   Jetpack Compose, short KDoc comments that say *why*).
4. Add or update unit tests for anything in `domain/` (calculations, totals, backup import) and for
   form parsing or share captions.
5. Saved data must stay readable: new fields need defaults so older `loans.json`, `people.json` and
   backup files still load.
6. Open a pull request describing what changed and how you tested it.

## License of contributions

EMI Tracker is licensed under the [Apache License 2.0](LICENSE). By submitting a contribution you
agree that it is licensed under the same terms (section 5 of the license).
