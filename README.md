# MizanFlow

A privacy-first personal finance management app for Android.

## Project status

This repository is the clean-start implementation of MizanFlow. It is intentionally separate from the earlier `Joudar-8/Mizan` repository, which is retained as a reference only.

**Current milestone:** Android foundation and the first Accounts feature are implemented on `develop`. The latest CI run for commit `de5cde439d4c95c7343b3d9d1e5aa123453aa28f` completed successfully: Debug APK assembly and unit tests both passed. The generated APK is a development build, not a release-signed production app.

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

1. Establish a reproducible Android build, project structure, localisation foundations, and CI. **Completed.**
2. Implement accounts and tracked cards. **Account create/edit/archive/restore is implemented; card tracking remains to be built.**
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

## Current account feature scope

- Add and edit Bank, Cash, Credit Card, Debit Card, Savings, E-wallet, and Other accounts.
- Select one of the nine supported currencies and enter an exact-decimal opening balance.
- Archive and restore accounts; records are not deleted when archived.
- English, Arabic, and Slovak account labels are included.
- The displayed value is explicitly the **opening balance**. A live calculated balance is not claimed until the transaction ledger is implemented.
- Full bank-card details are not part of this account form.


## Bank card tracking (development)

- Multiple cards can be linked to one existing MizanFlow account; cards do not create duplicate financial balances.
- Stores card display name, optional bank, physical/virtual form, debit/credit/prepaid usage, network, currency, optional expiry, status, and last four digits only.
- Never stores full card number (PAN), CVV, PIN, or online banking credentials.
- Room schema v2 adds `bank_cards` through a non-destructive migration from v1; existing accounts and transactions are retained.
- Card metadata is for tracking only. NFC payments, card issuing, live bank feeds, and credit-liability accounting are not implemented yet.
- This feature has been added to the development branch; CI validation is pending.


## Transactions and internal transfers (development)

- Added income and expense entry against an existing account, with decimal validation using `BigDecimal`.
- Added a dedicated internal-transfer record linking source and destination accounts. Transfers are stored separately from income/expense transactions and therefore are not themselves included as income or expense.
- Supports cross-currency transfers by recording sent amount, received amount, both currencies, and the applied exchange rate.
- Transfer and its fee expense are committed atomically in one Room transaction. The current UI requires fees to use the source account currency. Voiding a transfer also excludes its associated fee expense atomically; hiding a transfer removes it from the default list without deleting its record.
- The entered exchange rate is checked against sent and received amounts using currency-specific destination precision (IQD 3 decimals, HUF 0, others 2).
- Room schema v3 adds `internal_transfers` through a non-destructive migration from v2.
- Important limitation: this is the initial transaction-entry layer. Running account balances, refunds, adjustments, transaction edit/archive/exclude/delete workflows, and automated transfer matching are not yet implemented.
- CI validation is pending for this milestone; no device test has been performed.
