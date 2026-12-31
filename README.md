# MizanFlow

A privacy-first personal finance management app for Android.

## Project status

This repository is the clean-start implementation of MizanFlow. It is intentionally separate from the earlier `Joudar-8/Mizan` repository, which is retained as a reference only.

**Current milestone:** Android foundation files and an initial GitHub Actions build workflow have been committed to `develop`. The first CI build is running; a successful build is not claimed until the workflow completes successfully.

## Product principles

- Offline-first: core financial records remain usable without an internet connection.
- Privacy by design: collect and store only what is needed; never store bank passwords, full card numbers, CVV, or PINs.
- Financial correctness before feature breadth: transfers, refunds, currency conversion, and credit-card settlements must not double-count income or expenses.
- Transparent data handling: imports are previewed, duplicates are detected, and destructive or exclusion actions are traceable and reversible where appropriate.
- Accessible internationalisation: Arabic RTL, English LTR, and Slovak LTR at launch.

## Technology baseline

- Native Android with Kotlin
- Jetpack Compose and Material 3
- Room for local persistence
- MVVM with clear domain/data/presentation boundaries
- JDK 17 and Gradle 8.13 in CI
- Automated build and unit-test checks in GitHub Actions

## Initial delivery sequence

1. Establish a reproducible Android build, project structure, localisation foundations, and CI.
2. Implement accounts and tracked cards.
3. Implement transactions, internal transfers, refunds, and adjustments with tested financial rules.
4. Add categories, merchants, budgets, and savings goals.
5. Add multi-currency handling and reports.
6. Add statement import with preview, duplicate detection, and reversible batches.
7. Add app security, encrypted backup, and restore validation.
8. Evaluate family features, subscriptions, and release readiness.

## Financial data rules

- Store monetary values as canonical decimal text and use `BigDecimal` for arithmetic; never use Float or Double for financial calculations.
- Use explicit transaction types, including `INTERNAL_TRANSFER`; a transfer between the user's own accounts is neither income nor expense.
- A cash withdrawal is an internal transfer when the cash wallet is tracked as an account.
- Credit-card purchases are expenses; paying the card balance is a liability settlement, not a second expense.
- Preserve original transaction amounts and currencies. Changing the display currency must not rewrite historical records.
- Exchange rates used for conversions must be stored with their effective date and provenance.

## Security baseline

- Never commit API keys, signing keys, credentials, bank access tokens, or personal financial data.
- Never request or store bank login passwords.
- Store only the last four card digits when card identification is needed.
- Use Android Keystore-backed protection for encryption keys.
- Treat GDPR and OWASP MASVS as design and verification references; do not claim compliance before the relevant controls have been implemented and assessed.

## Branching and contribution

- `main`: stable, reviewed work.
- `develop`: integration branch for completed feature work.
- Feature branches: one focused change per branch, merged through reviewed pull requests.
- Do not merge unverified generated code or changes that fail the required checks.

## Verification policy

Every milestone must report what was actually implemented, which commands/tests were run, and their results. A planned test is not a passed test. A source-code change is not proof that the app builds or works on a device.
